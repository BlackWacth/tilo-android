package vip.sowhat.tilo.core.data.session

/** 登录会话状态（全局唯一，由 SessionManager 持有 StateFlow）。 */
sealed interface SessionState {
    /** 启动检查中（Splash）：尚未知道是否已登录。 */
    data object Checking : SessionState

    /** 未登录：只显示登录/注册图。 */
    data object LoggedOut : SessionState

    /** 已登录。 */
    data class LoggedIn(val userId: Long, val username: String) : SessionState
}
