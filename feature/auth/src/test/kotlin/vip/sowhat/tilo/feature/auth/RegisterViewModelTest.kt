package vip.sowhat.tilo.feature.auth

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.data.session.SessionState
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.api.FieldError
import vip.sowhat.tilo.core.model.validation.AuthRules
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeAuthApi()
    private val store = FakeTokenStore()
    private val sessionManager = SessionManager(api, store)
    private val viewModel = RegisterViewModel(sessionManager)

    @Test
    fun submit_success_registersAndLogsIn() = runTest {
        api.onRegister = { testAuthData(userId = 21L, username = "hunter") }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.generalError)
        assertEquals(1, api.registerCalls)
        assertEquals(0, api.loginCalls)
        assertEquals(SessionState.LoggedIn(21L, "hunter"), sessionManager.state.value)
        assertEquals("refresh-1", store.session?.refreshToken)
    }

    @Test
    fun submit_usernameTaken10001_showsUsernameFieldError() = runTest {
        api.onRegister = { throw ApiException(ErrorCode.USERNAME_TAKEN, "username already exists") }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("用户名已被占用", state.usernameError)
        assertNull(state.generalError)
        assertFalse(state.isLoading)
    }

    @Test
    fun submit_validationFailed10003_mapsBothFieldErrors() = runTest {
        api.onRegister = {
            throw ApiException(
                ErrorCode.VALIDATION_FAILED,
                "validation failed",
                listOf(
                    FieldError("username", "must be 3-32 alnum/underscore"),
                    FieldError("password", "must be 8-16 characters"),
                ),
            )
        }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AuthRules.MSG_USERNAME_INVALID, state.usernameError)
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, state.passwordError)
        assertNull(state.generalError)
    }

    @Test
    fun submit_localValidation_blocksRequest() {
        viewModel.onUsernameChange("a")
        viewModel.onPasswordChange("1")
        viewModel.submit()

        assertEquals(AuthRules.MSG_USERNAME_INVALID, viewModel.uiState.value.usernameError)
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, viewModel.uiState.value.passwordError)
        assertEquals(0, api.registerCalls)
    }

    @Test
    fun submit_networkError_showsNetworkMessage() = runTest {
        api.onRegister = { throw IOException("offline") }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals("网络不可用，请检查连接", viewModel.uiState.value.generalError)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}
