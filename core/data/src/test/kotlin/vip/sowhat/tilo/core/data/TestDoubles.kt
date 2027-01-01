package vip.sowhat.tilo.core.data

import vip.sowhat.tilo.core.data.net.AuthApi
import vip.sowhat.tilo.core.data.session.StoredSession
import vip.sowhat.tilo.core.data.session.TokenStore
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutData
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshData
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest

class FakeTokenStore(initial: StoredSession? = null) : TokenStore {
    var session: StoredSession? = initial
    var clearCount = 0
    var saveCount = 0

    override suspend fun read(): StoredSession? = session

    override suspend fun save(session: StoredSession) {
        this.session = session
        saveCount++
    }

    override suspend fun clear() {
        session = null
        clearCount++
    }
}

class FakeAuthApi(
    var onRegister: suspend (RegisterRequest) -> AuthData = { throw UnsupportedOperationException("register") },
    var onLogin: suspend (LoginRequest) -> AuthData = { throw UnsupportedOperationException("login") },
    var onRefresh: suspend (RefreshRequest) -> RefreshData = { throw UnsupportedOperationException("refresh") },
    var onLogout: suspend (LogoutRequest) -> LogoutData = { LogoutData(revoked = true) },
) : AuthApi {
    var loginCalls = 0
    var registerCalls = 0
    var refreshCalls = 0
    var logoutCalls = 0

    override suspend fun register(request: RegisterRequest): AuthData {
        registerCalls++
        return onRegister(request)
    }

    override suspend fun login(request: LoginRequest): AuthData {
        loginCalls++
        return onLogin(request)
    }

    override suspend fun refresh(request: RefreshRequest): RefreshData {
        refreshCalls++
        return onRefresh(request)
    }

    override suspend fun logout(request: LogoutRequest): LogoutData {
        logoutCalls++
        return onLogout(request)
    }
}

fun authData(
    userId: Long = 7L,
    username: String = "hunter",
    access: String = "access-1",
    refresh: String = "refresh-1",
    expiresIn: Long = 900L,
): AuthData = AuthData(
    user = vip.sowhat.tilo.core.model.dto.UserDto(id = userId, username = username, createdAt = "2026-01-01T00:00:00Z"),
    tokens = vip.sowhat.tilo.core.model.dto.TokenPairDto(
        accessToken = access,
        tokenType = "Bearer",
        expiresIn = expiresIn,
        refreshToken = refresh,
    ),
)

fun refreshData(
    access: String = "access-2",
    refresh: String = "refresh-2",
    expiresIn: Long = 900L,
): RefreshData = RefreshData(
    tokens = vip.sowhat.tilo.core.model.dto.TokenPairDto(
        accessToken = access,
        tokenType = "Bearer",
        expiresIn = expiresIn,
        refreshToken = refresh,
    ),
)

fun apiException(code: Int): ApiException = ApiException(code, "error $code")
