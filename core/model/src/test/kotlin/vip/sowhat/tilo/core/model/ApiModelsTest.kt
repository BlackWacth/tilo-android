package vip.sowhat.tilo.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vip.sowhat.tilo.core.model.api.ApiEnvelope
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.api.toApiException
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.TokenPairDto
import vip.sowhat.tilo.core.model.dto.UserDto

class ApiModelsTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun decodeSuccessEnvelope_withAuthData() {
        val text = """
            {"ok":true,"data":{
              "user":{"id":1,"username":"hunter","created_at":"2026-12-29T08:00:00Z"},
              "tokens":{"access_token":"jwt-token","token_type":"Bearer","expires_in":900,"refresh_token":"abc123"}
            }}
        """.trimIndent()

        val env = json.decodeFromString(ApiEnvelope.serializer(AuthData.serializer()), text)

        assertTrue(env.ok)
        assertNull(env.error)
        val data = env.data!!
        assertEquals(1L, data.user.id)
        assertEquals("hunter", data.user.username)
        assertEquals("2026-12-29T08:00:00Z", data.user.createdAt)
        assertEquals("jwt-token", data.tokens.accessToken)
        assertEquals("Bearer", data.tokens.tokenType)
        assertEquals(900L, data.tokens.expiresIn)
        assertEquals("abc123", data.tokens.refreshToken)
    }

    @Test
    fun decodeErrorEnvelope_withValidationDetails() {
        val text = """
            {"ok":false,"error":{"code":10003,"message":"validation failed",
              "details":[{"field":"password","message":"must be 8-16 characters"}]}}
        """.trimIndent()

        val env = json.decodeFromString(ApiEnvelope.serializer(AuthData.serializer()), text)

        assertFalse(env.ok)
        assertNull(env.data)
        val error = env.error!!
        assertEquals(10003, error.code)
        val ex: ApiException = error.toApiException()
        assertEquals(10003, ex.code)
        assertEquals("validation failed", ex.message)
        assertEquals(1, ex.details.size)
        assertEquals("password", ex.details[0].field)
        assertEquals("must be 8-16 characters", ex.details[0].message)
    }

    @Test
    fun decodeErrorEnvelope_withoutDetails() {
        val text = """{"ok":false,"error":{"code":10002,"message":"invalid username or password"}}"""
        val env = json.decodeFromString(ApiEnvelope.serializer(AuthData.serializer()), text)
        val ex = env.error!!.toApiException()
        assertEquals(10002, ex.code)
        assertTrue(ex.details.isEmpty())
    }

    @Test
    fun tokenPair_defaultsApplyWhenTokenTypeAndExpiresMissing() {
        val tokens = json.decodeFromString(
            TokenPairDto.serializer(),
            """{"access_token":"a","refresh_token":"r"}""",
        )
        assertEquals("Bearer", tokens.tokenType)
        assertEquals(900L, tokens.expiresIn)
    }

    @Test
    fun errorCode_flags() {
        assertTrue(ErrorCode.isAccessTokenError(ErrorCode.TOKEN_INVALID))
        assertTrue(ErrorCode.isAccessTokenError(ErrorCode.TOKEN_EXPIRED))
        assertFalse(ErrorCode.isAccessTokenError(ErrorCode.REFRESH_TOKEN_REVOKED))
        assertTrue(ErrorCode.isSessionInvalid(ErrorCode.REFRESH_TOKEN_REVOKED))
        assertFalse(ErrorCode.isSessionInvalid(ErrorCode.INVALID_CREDENTIALS))
    }

    @Test
    fun allErrorCodeSegmentsMatchServerContract() {
        assertEquals(10001, ErrorCode.USERNAME_TAKEN)
        assertEquals(10002, ErrorCode.INVALID_CREDENTIALS)
        assertEquals(10003, ErrorCode.VALIDATION_FAILED)
        assertEquals(10004, ErrorCode.TOKEN_INVALID)
        assertEquals(10005, ErrorCode.TOKEN_EXPIRED)
        assertEquals(10006, ErrorCode.REFRESH_TOKEN_REVOKED)
        assertEquals(20001, ErrorCode.WORD_NOT_FOUND)
        assertEquals(20002, ErrorCode.NOT_IN_DICTIONARY)
        assertEquals(20003, ErrorCode.INVALID_QUERY)
        assertEquals(20004, ErrorCode.CONTENT_NOT_READY)
        assertEquals(20005, ErrorCode.CONTENT_RESOURCE_NOT_FOUND)
        assertEquals(30001, ErrorCode.INVALID_SYNC_ITEM)
        assertEquals(30002, ErrorCode.INVALID_CURSOR)
        assertEquals(30003, ErrorCode.SYNC_BATCH_TOO_LARGE)
        assertEquals(40000, ErrorCode.INVALID_REQUEST)
        assertEquals(40001, ErrorCode.RESOURCE_NOT_FOUND)
        assertEquals(40002, ErrorCode.METHOD_NOT_ALLOWED)
        assertEquals(50000, ErrorCode.INTERNAL_ERROR)
    }

    @Test
    fun userDto_contractFields() {
        val u = UserDto(id = 7, username = "abc", createdAt = "t")
        assertEquals(7L, u.id)
        assertEquals("abc", u.username)
    }
}
