package vip.sowhat.tilo.core.data.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vip.sowhat.tilo.core.data.net.AuthApi
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest
import java.io.IOException

/**
 * 登录会话管理（无游客，必须登录）：
 * - 登录 / 注册 / 刷新 / 登出；
 * - access 过期判定与刷新单飞（Mutex + 对比「我使用的旧 access」避免重复刷新）；
 * - 离线会话规则：网络异常不登出，只有 10004/10005/10006 才清 token 回登录页。
 *
 * token 不打印日志。
 */
class SessionManager(
    private val api: AuthApi,
    private val tokenStore: TokenStore,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow<SessionState>(SessionState.Checking)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val refreshMutex = Mutex()

    /** 启动时检查会话（App 进入 Splash 时调用）。 */
    suspend fun restoreSession() {
        val stored = tokenStore.read()
        if (stored == null || stored.accessToken.isBlank() || stored.refreshToken.isBlank()) {
            _state.value = SessionState.LoggedOut
            return
        }
        if (stored.expiresAtEpochMs > nowMs() + ACCESS_EXPIRY_SKEW_MS) {
            _state.value = SessionState.LoggedIn(stored.userId, stored.username)
            return
        }
        // access 已过期：在线静默刷新；离线保持会话；token 失效才登出
        try {
            val updated = refreshLocked(stored.accessToken)
            _state.value = SessionState.LoggedIn(updated.userId, updated.username)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            if (ErrorCode.isSessionInvalid(e.code)) {
                // refreshLocked 已清 token 并置 LoggedOut
                _state.value = SessionState.LoggedOut
            } else {
                _state.value = SessionState.LoggedIn(stored.userId, stored.username)
            }
        } catch (e: IOException) {
            // 离线：保持已登录会话进入主界面
            _state.value = SessionState.LoggedIn(stored.userId, stored.username)
        }
    }

    /** 登录成功即持久化 token 并切换到主界面。错误（ApiException/IOException）抛给调用方映射。 */
    suspend fun login(username: String, password: String) {
        saveAuthData(api.login(LoginRequest(username, password)))
    }

    /** 注册即带 token（无需再调登录）。 */
    suspend fun register(username: String, password: String) {
        saveAuthData(api.register(RegisterRequest(username, password)))
    }

    /** 登出：调 /auth/logout（失败也继续）→ 清 token → LoggedOut。 */
    suspend fun logout() {
        val stored = tokenStore.read()
        if (stored != null && stored.refreshToken.isNotBlank()) {
            try {
                api.logout(LogoutRequest(stored.refreshToken))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 忽略失败：本地会话仍然要清掉
            }
        }
        clearSessionLocked()
    }

    /**
     * 需要认证的接口调用入口（M2 起大量使用）：
     * - 调用前若 access 已过期 → 单飞刷新；
     * - 调用返回 10004/10005 → 单飞刷新并重放原请求一次；
     * - 刷新失败（10004/10005/10006）→ 清 token、SessionState = LoggedOut，并抛出原异常。
     */
    suspend fun <T> withAccessToken(block: suspend (accessToken: String) -> T): T {
        val stored = tokenStore.read() ?: throw ApiException(ErrorCode.TOKEN_INVALID, "not logged in")
        val token = if (stored.expiresAtEpochMs <= nowMs() + ACCESS_EXPIRY_SKEW_MS) {
            refreshLocked(stored.accessToken).accessToken
        } else {
            stored.accessToken
        }
        return try {
            block(token)
        } catch (e: ApiException) {
            if (!ErrorCode.isAccessTokenError(e.code)) throw e
            val refreshed = refreshLocked(token)
            try {
                block(refreshed.accessToken)
            } catch (e2: ApiException) {
                if (ErrorCode.isAccessTokenError(e2.code)) clearSessionLocked()
                throw e2
            }
        }
    }

    private suspend fun saveAuthData(data: AuthData) {
        val tokens = data.tokens
        val session = StoredSession(
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            expiresAtEpochMs = nowMs() + tokens.expiresIn * 1000L,
            userId = data.user.id,
            username = data.user.username,
        )
        tokenStore.save(session)
        _state.value = SessionState.LoggedIn(session.userId, session.username)
    }

    /**
     * 刷新单飞：并发调用者拿同一个「旧 access」时只真正调用一次 /auth/refresh；
     * 后到的调用者读到已是新的 access 则直接复用结果。
     */
    private suspend fun refreshLocked(staleAccessToken: String): StoredSession = refreshMutex.withLock {
        val current = tokenStore.read() ?: throw ApiException(ErrorCode.TOKEN_INVALID, "not logged in")
        if (current.accessToken != staleAccessToken) return@withLock current
        try {
            val data = api.refresh(RefreshRequest(current.refreshToken))
            val updated = current.copy(
                accessToken = data.tokens.accessToken,
                refreshToken = data.tokens.refreshToken,
                expiresAtEpochMs = nowMs() + data.tokens.expiresIn * 1000L,
            )
            tokenStore.save(updated)
            _state.value = SessionState.LoggedIn(updated.userId, updated.username)
            updated
        } catch (e: ApiException) {
            if (ErrorCode.isSessionInvalid(e.code)) clearSessionLocked()
            throw e
        }
    }

    private suspend fun clearSessionLocked() {
        tokenStore.clear()
        _state.value = SessionState.LoggedOut
    }

    private companion object {
        /** 提前 30 秒视为过期，避免临界点请求打到服务端才 10005。 */
        const val ACCESS_EXPIRY_SKEW_MS = 30_000L
    }
}
