package vip.sowhat.tilo.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.model.validation.AuthRules
import javax.inject.Inject

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val usernameError: String? = null,
    val passwordError: String? = null,
    val generalError: String? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, usernameError = null, generalError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, generalError = null) }
    }

    /** 失焦校验（仅非空时提示，避免刚点进输入框就报错）。 */
    fun onUsernameBlur() {
        val value = _uiState.value.username.trim()
        if (value.isNotEmpty()) {
            _uiState.update { it.copy(usernameError = AuthRules.usernameError(value)) }
        }
    }

    fun onPasswordBlur() {
        val value = _uiState.value.password
        if (value.isNotEmpty()) {
            _uiState.update { it.copy(passwordError = AuthRules.passwordError(value)) }
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return
        val username = state.username.trim()
        val usernameError = AuthRules.usernameError(username)
        val passwordError = AuthRules.passwordError(state.password)
        if (usernameError != null || passwordError != null) {
            _uiState.update { it.copy(usernameError = usernameError, passwordError = passwordError) }
            return
        }
        _uiState.update {
            it.copy(
                isLoading = true,
                usernameError = null,
                passwordError = null,
                generalError = null,
            )
        }
        viewModelScope.launch {
            try {
                sessionManager.login(username, state.password)
                _uiState.update { it.copy(isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errors = mapAuthError(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        usernameError = errors.usernameError,
                        passwordError = errors.passwordError,
                        generalError = errors.generalError,
                    )
                }
            }
        }
    }
}
