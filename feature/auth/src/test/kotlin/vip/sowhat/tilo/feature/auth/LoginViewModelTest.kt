package vip.sowhat.tilo.feature.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeAuthApi()
    private val store = FakeTokenStore()
    private val sessionManager = SessionManager(api, store)
    private val viewModel = LoginViewModel(sessionManager)

    @Test
    fun submit_emptyForm_showsLocalRequiredErrorsWithoutCallingApi() {
        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(AuthRules.MSG_USERNAME_EMPTY, state.usernameError)
        assertEquals(AuthRules.MSG_PASSWORD_EMPTY, state.passwordError)
        assertFalse(state.isLoading)
        assertEquals(0, api.loginCalls)
    }

    @Test
    fun submit_invalidFormat_showsLocalErrorsWithoutCallingApi() {
        viewModel.onUsernameChange("ab")
        viewModel.onPasswordChange("1234")
        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(AuthRules.MSG_USERNAME_INVALID, state.usernameError)
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, state.passwordError)
        assertEquals(0, api.loginCalls)
    }

    @Test
    fun submit_success_trimsUsernameAndLogsIn() = runTest {
        api.onLogin = { testAuthData(userId = 11L, username = "hunter") }

        viewModel.onUsernameChange("  hunter  ")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.generalError)
        assertNull(state.usernameError)
        assertEquals(1, api.loginCalls)
        assertEquals("hunter", api.lastLoginRequest?.username)
        assertEquals("passw0rd", api.lastLoginRequest?.password)
        assertEquals(SessionState.LoggedIn(11L, "hunter"), sessionManager.state.value)
        assertEquals("access-1", store.session?.accessToken)
    }

    @Test
    fun submit_wrongCredentials_showsGeneralError() = runTest {
        api.onLogin = { throw ApiException(ErrorCode.INVALID_CREDENTIALS, "invalid username or password") }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("wrongpass")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("用户名或密码错误", state.generalError)
        assertNull(state.usernameError)
        assertNull(state.passwordError)
        assertEquals(SessionState.Checking, sessionManager.state.value)
    }

    @Test
    fun submit_networkError_showsNetworkMessage() = runTest {
        api.onLogin = { throw IOException("offline") }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("网络不可用，请检查连接", state.generalError)
    }

    @Test
    fun submit_validationFailed10003_mapsPasswordFieldError() = runTest {
        api.onLogin = {
            throw ApiException(
                ErrorCode.VALIDATION_FAILED,
                "validation failed",
                listOf(FieldError("password", "must be 8-16 characters")),
            )
        }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, state.passwordError)
        assertNull(state.generalError)
    }

    @Test
    fun blur_invalidUsername_setsError_editClearsIt() {
        viewModel.onUsernameChange("ab")
        viewModel.onUsernameBlur()
        assertEquals(AuthRules.MSG_USERNAME_INVALID, viewModel.uiState.value.usernameError)

        viewModel.onUsernameChange("abc")
        assertNull(viewModel.uiState.value.usernameError)

        viewModel.onUsernameBlur()
        assertNull(viewModel.uiState.value.usernameError)
    }

    @Test
    fun blur_emptyUsername_doesNotShowError() {
        viewModel.onUsernameBlur()
        assertNull(viewModel.uiState.value.usernameError)
    }

    @Test
    fun submit_whileLoading_ignoresSecondCall() = runTest {
        val gate = CompletableDeferred<Unit>()
        api.onLogin = {
            gate.await()
            testAuthData()
        }

        viewModel.onUsernameChange("hunter")
        viewModel.onPasswordChange("passw0rd")
        viewModel.submit()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.submit()
        assertEquals(1, api.loginCalls)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(SessionState.LoggedIn(7L, "hunter"), sessionManager.state.value)
    }
}
