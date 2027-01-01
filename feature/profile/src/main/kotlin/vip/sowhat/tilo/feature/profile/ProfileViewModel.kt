package vip.sowhat.tilo.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.data.session.SessionState
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val sessionManager: SessionManager,
) : ViewModel() {

    val sessionState: StateFlow<SessionState> = sessionManager.state

    fun logout() {
        viewModelScope.launch { sessionManager.logout() }
    }
}
