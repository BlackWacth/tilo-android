package vip.sowhat.tilo.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.data.session.SessionState
import javax.inject.Inject

/** App 根状态：启动时恢复会话，观察登录守卫状态。 */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val sessionManager: SessionManager,
) : ViewModel() {

    val state: StateFlow<SessionState> = sessionManager.state

    init {
        viewModelScope.launch { sessionManager.restoreSession() }
    }
}
