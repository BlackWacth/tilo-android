package vip.sowhat.tilo.feature.auth

import vip.sowhat.tilo.core.data.net.AuthApi
import vip.sowhat.tilo.core.data.session.StoredSession
import vip.sowhat.tilo.core.data.session.TokenStore
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutData
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshData
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest
import vip.sowhat.tilo.core.model.dto.TokenPairDto
import vip.sowhat.tilo.core.model.dto.UserDto

class FakeTokenStore(initial: StoredSession? = null) : TokenStore {
    var session: StoredSession? = initial
    override suspend fun read(): StoredSession? = session
    override suspend fun save(session: StoredSession) {
        this.session = session
    }

    override suspend fun clear() {
        session = null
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
    var lastLoginRequest: LoginRequest? = null
    var lastRegisterRequest: RegisterRequest? = null

    override suspend fun register(request: RegisterRequest): AuthData {
        registerCalls++
        lastRegisterRequest = request
        return onRegister(request)
    }

    override suspend fun login(request: LoginRequest): AuthData {
        loginCalls++
        lastLoginRequest = request
        return onLogin(request)
    }

    override suspend fun refresh(request: RefreshRequest): RefreshData = onRefresh(request)

    override suspend fun logout(request: LogoutRequest): LogoutData = onLogout(request)
}

fun testAuthData(
    userId: Long = 7L,
    username: String = "hunter",
    access: String = "access-1",
    refresh: String = "refresh-1",
): AuthData = AuthData(
    user = UserDto(id = userId, username = username, createdAt = "2026-01-01T00:00:00Z"),
    tokens = TokenPairDto(
        accessToken = access,
        tokenType = "Bearer",
        expiresIn = 900,
        refreshToken = refresh,
    ),
)
