package vip.sowhat.tilo.core.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.data.session.SessionState
import vip.sowhat.tilo.core.data.session.StoredSession
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {

    private var now = 1_000_000L
    private val clock: () -> Long = { now }

    private fun stored(
        access: String = "old-access",
        refresh: String = "old-refresh",
        expiresAt: Long = now + 600_000L,
        userId: Long = 7L,
        username: String = "hunter",
    ) = StoredSession(access, refresh, expiresAt, userId, username)

    private fun manager(
        api: FakeAuthApi,
        store: FakeTokenStore,
    ) = SessionManager(api = api, tokenStore = store, nowMs = clock)

    @Test
    fun restoreSession_validAccessToken_logsInWithoutRefresh() = runTest {
        val api = FakeAuthApi()
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        manager.restoreSession()

        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun restoreSession_noStoredToken_isLoggedOut() = runTest {
        val api = FakeAuthApi()
        val store = FakeTokenStore(null)
        val manager = manager(api, store)

        manager.restoreSession()

        assertEquals(SessionState.LoggedOut, manager.state.value)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun restoreSession_expiredAccessToken_refreshesSilently() = runTest {
        val api = FakeAuthApi(onRefresh = { RefreshDataHolder.response })
        val store = FakeTokenStore(stored(expiresAt = now - 1))
        val manager = manager(api, store)

        manager.restoreSession()

        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)
        assertEquals(1, api.refreshCalls)
        val updated = store.session!!
        assertEquals("access-2", updated.accessToken)
        assertEquals("refresh-2", updated.refreshToken)
        assertEquals(now + 900_000L, updated.expiresAtEpochMs)
        assertEquals(7L, updated.userId)
        assertEquals("hunter", updated.username)
    }

    @Test
    fun restoreSession_refreshTokenRevoked_clearsAndLogsOut() = runTest {
        for (code in listOf(ErrorCode.TOKEN_INVALID, ErrorCode.TOKEN_EXPIRED, ErrorCode.REFRESH_TOKEN_REVOKED)) {
            val api = FakeAuthApi(onRefresh = { throw apiException(code) })
            val store = FakeTokenStore(stored(expiresAt = now - 1))
            val manager = manager(api, store)

            manager.restoreSession()

            assertEquals("code=$code", SessionState.LoggedOut, manager.state.value)
            assertNull("code=$code should have cleared token", store.session)
            assertEquals("code=$code", 1, store.clearCount)
        }
    }

    @Test
    fun restoreSession_offline_keepsSession() = runTest {
        val api = FakeAuthApi(onRefresh = { throw IOException("offline") })
        val store = FakeTokenStore(stored(expiresAt = now - 1))
        val manager = manager(api, store)

        manager.restoreSession()

        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)
        assertNotNull(store.session)
        assertEquals(0, store.clearCount)
    }

    @Test
    fun restoreSession_serverErrorOtherThanToken_keepsSession() = runTest {
        val api = FakeAuthApi(onRefresh = { throw apiException(ErrorCode.INTERNAL_ERROR) })
        val store = FakeTokenStore(stored(expiresAt = now - 1))
        val manager = manager(api, store)

        manager.restoreSession()

        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)
        assertNotNull(store.session)
    }

    @Test
    fun login_success_savesTokensAndLogsIn() = runTest {
        var captured: LoginRequest? = null
        val api = FakeAuthApi(
            onLogin = { req ->
                captured = req
                authData(userId = 42L, username = "alice", access = "a1", refresh = "r1", expiresIn = 900)
            },
        )
        val store = FakeTokenStore(null)
        val manager = manager(api, store)

        manager.login("alice", "passw0rd")

        assertEquals("alice", captured?.username)
        assertEquals("passw0rd", captured?.password)
        assertEquals(SessionState.LoggedIn(42L, "alice"), manager.state.value)
        val saved = store.session!!
        assertEquals("a1", saved.accessToken)
        assertEquals("r1", saved.refreshToken)
        assertEquals(42L, saved.userId)
        assertEquals("alice", saved.username)
        assertEquals(now + 900_000L, saved.expiresAtEpochMs)
    }

    @Test
    fun register_success_savesTokensAndLogsIn() = runTest {
        val api = FakeAuthApi(
            onRegister = { authData(userId = 5L, username = "bob", access = "ra", refresh = "rr") },
        )
        val store = FakeTokenStore(null)
        val manager = manager(api, store)

        manager.register("bob", "passw0rd")

        assertEquals(SessionState.LoggedIn(5L, "bob"), manager.state.value)
        assertEquals("ra", store.session!!.accessToken)
        assertEquals(1, api.registerCalls)
        assertEquals(0, api.loginCalls)
    }

    @Test
    fun login_error_propagatesApiExceptionAndDoesNotChangeState() = runTest {
        val api = FakeAuthApi(onLogin = { throw ApiException(ErrorCode.INVALID_CREDENTIALS, "bad") })
        val store = FakeTokenStore(null)
        val manager = manager(api, store)

        val error = runCatching { manager.login("alice", "passw0rd") }.exceptionOrNull()

        assertTrue(error is ApiException)
        assertEquals(ErrorCode.INVALID_CREDENTIALS, (error as ApiException).code)
        assertNull(store.session)
        assertEquals(SessionState.Checking, manager.state.value)
    }

    @Test
    fun logout_callsApiAndClearsToken() = runTest {
        var capturedRefresh: String? = null
        val api = FakeAuthApi(
            onLogout = { req ->
                capturedRefresh = req.refreshToken
                vip.sowhat.tilo.core.model.dto.LogoutData(true)
            },
        )
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        manager.logout()

        assertEquals("old-refresh", capturedRefresh)
        assertEquals(1, api.logoutCalls)
        assertNull(store.session)
        assertEquals(SessionState.LoggedOut, manager.state.value)
    }

    @Test
    fun logout_apiFailure_stillClearsLocalToken() = runTest {
        val api = FakeAuthApi(onLogout = { throw IOException("offline") })
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        manager.logout()

        assertNull(store.session)
        assertEquals(SessionState.LoggedOut, manager.state.value)
    }

    @Test
    fun withAccessToken_validToken_passesAccessToken() = runTest {
        val api = FakeAuthApi()
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        val result = manager.withAccessToken { token ->
            assertEquals("old-access", token)
            "ok"
        }

        assertEquals("ok", result)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun withAccessToken_expiredToken_refreshesBeforeCall() = runTest {
        val api = FakeAuthApi(onRefresh = { RefreshDataHolder.response })
        val store = FakeTokenStore(stored(expiresAt = now - 1))
        val manager = manager(api, store)

        val result = manager.withAccessToken { token -> token }

        assertEquals("access-2", result)
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun withAccessToken_10005_refreshesAndReplaysOnce() = runTest {
        val tokensSeen = mutableListOf<String>()
        val api = FakeAuthApi(onRefresh = { RefreshDataHolder.response })
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        val result = manager.withAccessToken { token ->
            tokensSeen += token
            if (token == "old-access") throw apiException(ErrorCode.TOKEN_EXPIRED)
            "data:$token"
        }

        assertEquals(listOf("old-access", "access-2"), tokensSeen)
        assertEquals("data:access-2", result)
        assertEquals(1, api.refreshCalls)
        assertEquals("access-2", store.session!!.accessToken)
        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)
    }

    @Test
    fun withAccessToken_10004_refreshesAndReplaysOnce() = runTest {
        val api = FakeAuthApi(onRefresh = { RefreshDataHolder.response })
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        var calls = 0
        val result = manager.withAccessToken { token ->
            calls++
            if (token == "old-access") throw apiException(ErrorCode.TOKEN_INVALID)
            "ok"
        }

        assertEquals("ok", result)
        assertEquals(2, calls)
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun withAccessToken_refreshRevoked_clearsTokenLogsOutAndThrows() = runTest {
        val api = FakeAuthApi(onRefresh = { throw apiException(ErrorCode.REFRESH_TOKEN_REVOKED) })
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        var calls = 0
        val error = runCatching {
            manager.withAccessToken { token ->
                calls++
                if (token == "old-access") throw apiException(ErrorCode.TOKEN_EXPIRED)
                "never"
            }
        }.exceptionOrNull()

        assertEquals(1, calls)
        assertTrue(error is ApiException)
        assertEquals(ErrorCode.REFRESH_TOKEN_REVOKED, (error as ApiException).code)
        assertNull(store.session)
        assertEquals(SessionState.LoggedOut, manager.state.value)
    }

    @Test
    fun withAccessToken_replayStillTokenError_clearsSession() = runTest {
        val api = FakeAuthApi(onRefresh = { RefreshDataHolder.response })
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        val error = runCatching {
            manager.withAccessToken { _ -> throw apiException(ErrorCode.TOKEN_EXPIRED) }
        }.exceptionOrNull()

        assertTrue(error is ApiException)
        assertEquals(1, api.refreshCalls)
        assertNull(store.session)
        assertEquals(SessionState.LoggedOut, manager.state.value)
    }

    @Test
    fun withAccessToken_nonTokenError_doesNotRefresh() = runTest {
        val api = FakeAuthApi()
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        val error = runCatching {
            manager.withAccessToken { throw apiException(ErrorCode.WORD_NOT_FOUND) }
        }.exceptionOrNull()

        assertEquals(ErrorCode.WORD_NOT_FOUND, (error as ApiException).code)
        assertEquals(0, api.refreshCalls)
        assertNotNull(store.session)
    }

    @Test
    fun withAccessToken_concurrentRefresh_isSingleFlight() = runTest {
        val gate = CompletableDeferred<Unit>()
        var refreshCalls = 0
        val api = FakeAuthApi(
            onRefresh = {
                refreshCalls++
                gate.await()
                RefreshDataHolder.response
            },
        )
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)

        val first = async {
            manager.withAccessToken { token ->
                if (token == "old-access") throw apiException(ErrorCode.TOKEN_EXPIRED)
                token
            }
        }
        val second = async {
            manager.withAccessToken { token ->
                if (token == "old-access") throw apiException(ErrorCode.TOKEN_EXPIRED)
                token
            }
        }
        // 两个协程都已拿到 10005 并在单飞锁上等待
        runCurrent()
        gate.complete(Unit)
        runCurrent()

        assertEquals("access-2", first.await())
        assertEquals("access-2", second.await())
        assertEquals(1, refreshCalls)
    }

    @Test
    fun logoutThenRestore_isLoggedOut() = runTest {
        val api = FakeAuthApi()
        val store = FakeTokenStore(stored())
        val manager = manager(api, store)
        manager.restoreSession()
        assertEquals(SessionState.LoggedIn(7L, "hunter"), manager.state.value)

        manager.logout()
        manager.restoreSession()

        assertEquals(SessionState.LoggedOut, manager.state.value)
    }

    private object RefreshDataHolder {
        val response = refreshData(access = "access-2", refresh = "refresh-2")
    }
}
