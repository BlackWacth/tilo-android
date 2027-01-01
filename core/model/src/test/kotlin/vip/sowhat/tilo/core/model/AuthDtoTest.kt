package vip.sowhat.tilo.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutData
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshData
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest

class AuthDtoTest {

    private val json = Json { explicitNulls = false; encodeDefaults = true }

    @Test
    fun registerAndLoginRequests_useUsernameAndPasswordOnly() {
        val r = json.encodeToString(RegisterRequest.serializer(), RegisterRequest("hunter", "passw0rd"))
        assertEquals("""{"username":"hunter","password":"passw0rd"}""", r)
        val l = json.encodeToString(LoginRequest.serializer(), LoginRequest("hunter", "passw0rd"))
        assertEquals("""{"username":"hunter","password":"passw0rd"}""", l)
    }

    @Test
    fun refreshRequest_usesSnakeCaseRefreshToken() {
        val s = json.encodeToString(RefreshRequest.serializer(), RefreshRequest("rt-1"))
        assertEquals("""{"refresh_token":"rt-1"}""", s)
    }

    @Test
    fun logoutRequest_usesSnakeCaseRefreshToken() {
        val s = json.encodeToString(LogoutRequest.serializer(), LogoutRequest("rt-2"))
        assertEquals("""{"refresh_token":"rt-2"}""", s)
    }

    @Test
    fun decodeRefreshData() {
        val data = json.decodeFromString(
            RefreshData.serializer(),
            """{"tokens":{"access_token":"new-a","token_type":"Bearer","expires_in":900,"refresh_token":"new-r"}}""",
        )
        assertEquals("new-a", data.tokens.accessToken)
        assertEquals("new-r", data.tokens.refreshToken)
    }

    @Test
    fun decodeLogoutData() {
        val data = json.decodeFromString(LogoutData.serializer(), """{"revoked":true}""")
        assertTrue(data.revoked)
        val defaulted = json.decodeFromString(LogoutData.serializer(), """{}""")
        assertTrue(defaulted.revoked)
    }

    @Test
    fun authData_tokenFieldsMatchContract() {
        val data = json.decodeFromString(
            AuthData.serializer(),
            """{"user":{"id":9,"username":"u","created_at":"x"},"tokens":{"access_token":"a","token_type":"Bearer","expires_in":900,"refresh_token":"r"}}""",
        )
        assertEquals("a", data.tokens.accessToken)
        assertEquals("r", data.tokens.refreshToken)
        assertEquals(9L, data.user.id)
    }
}
