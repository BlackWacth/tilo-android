package vip.sowhat.tilo.core.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import vip.sowhat.tilo.core.data.net.TiloApi
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest
import java.io.IOException

class TiloApiTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private fun api(engine: MockEngine): TiloApi {
        val client = HttpClient(engine) {
            install(ContentNegotiation) { json(json) }
        }
        return TiloApi(client = client, json = json, baseUrl = "https://example.test/api/v1")
    }

    private fun jsonResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())) }

    private val loginOk = """
        {"ok":true,"data":{
          "user":{"id":1,"username":"hunter","created_at":"2026-12-29T08:00:00Z"},
          "tokens":{"access_token":"jwt-1","token_type":"Bearer","expires_in":900,"refresh_token":"rt-1"}
        }}
    """.trimIndent()

    @Test
    fun login_success_parsesAuthDataAndPostsToRightPath() = runTest {
        var path = ""
        var body = ""
        val engine = MockEngine { request ->
            path = request.url.encodedPath
            body = (request.body as TextContent).text
            respond(loginOk, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val result = api(engine).login(LoginRequest("hunter", "passw0rd"))

        assertEquals("/api/v1/auth/login", path)
        assertTrue(body.contains(""""username":"hunter""""))
        assertTrue(body.contains(""""password":"passw0rd""""))
        assertEquals(1L, result.user.id)
        assertEquals("jwt-1", result.tokens.accessToken)
        assertEquals("rt-1", result.tokens.refreshToken)
        assertEquals(900L, result.tokens.expiresIn)
        assertEquals("Bearer", result.tokens.tokenType)
    }

    @Test
    fun register_postsToRegisterEndpoint() = runTest {
        var path = ""
        val engine = MockEngine { request ->
            path = request.url.encodedPath
            respond(loginOk, HttpStatusCode.Created, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val result = api(engine).register(RegisterRequest("hunter", "passw0rd"))
        assertEquals("/api/v1/auth/register", path)
        assertEquals("hunter", result.user.username)
    }

    @Test
    fun error10002_usesBodyCodeNotHttpStatus() = runTest {
        val body = """{"ok":false,"error":{"code":10002,"message":"invalid username or password"}}"""
        val engine = jsonResponse(body, HttpStatusCode.Unauthorized)
        try {
            api(engine).login(LoginRequest("hunter", "wrongpass"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(ErrorCode.INVALID_CREDENTIALS, e.code)
            assertEquals("invalid username or password", e.message)
        }
    }

    @Test
    fun error10003_parsesFieldErrors() = runTest {
        val body = """
            {"ok":false,"error":{"code":10003,"message":"validation failed",
              "details":[{"field":"password","message":"must be 8-16 characters"}]}}
        """.trimIndent()
        val engine = jsonResponse(body, HttpStatusCode.UnprocessableEntity)
        try {
            api(engine).register(RegisterRequest("hunter", "short"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(10003, e.code)
            assertEquals(1, e.details.size)
            assertEquals("password", e.details[0].field)
            assertEquals("must be 8-16 characters", e.details[0].message)
        }
    }

    @Test
    fun error10001_onRegister_isMappedFrom409() = runTest {
        val body = """{"ok":false,"error":{"code":10001,"message":"username taken"}}"""
        val engine = jsonResponse(body, HttpStatusCode.Conflict)
        try {
            api(engine).register(RegisterRequest("hunter", "passw0rd"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(ErrorCode.USERNAME_TAKEN, e.code)
        }
    }

    @Test
    fun errorEnvelopeWith200Status_stillTreatedAsError() = runTest {
        val body = """{"ok":false,"error":{"code":40000,"message":"bad request"}}"""
        val engine = jsonResponse(body, HttpStatusCode.OK)
        try {
            api(engine).login(LoginRequest("hunter", "passw0rd"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(ErrorCode.INVALID_REQUEST, e.code)
        }
    }

    @Test
    fun nonJsonBody_throwsIOException() = runTest {
        val engine = jsonResponse("<html>502 Bad Gateway</html>", HttpStatusCode.BadGateway)
        try {
            api(engine).login(LoginRequest("hunter", "passw0rd"))
            fail("expected IOException")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun successEnvelopeWithoutData_throwsIOException() = runTest {
        val engine = jsonResponse("""{"ok":true}""")
        try {
            api(engine).login(LoginRequest("hunter", "passw0rd"))
            fail("expected IOException")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun errorEnvelopeWithoutErrorBody_throwsApiException40000() = runTest {
        val engine = jsonResponse("""{"ok":false}""")
        try {
            api(engine).login(LoginRequest("hunter", "passw0rd"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(ErrorCode.INVALID_REQUEST, e.code)
        }
    }

    @Test
    fun refresh_postsSnakeCaseBodyAndParsesTokens() = runTest {
        var path = ""
        var body = ""
        val engine = MockEngine { request ->
            path = request.url.encodedPath
            body = (request.body as TextContent).text
            respond(
                """{"ok":true,"data":{"tokens":{"access_token":"new-a","token_type":"Bearer","expires_in":900,"refresh_token":"new-r"}}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val data = api(engine).refresh(RefreshRequest("old-r"))
        assertEquals("/api/v1/auth/refresh", path)
        assertTrue(body.contains(""""refresh_token":"old-r""""))
        assertEquals("new-a", data.tokens.accessToken)
        assertEquals("new-r", data.tokens.refreshToken)
    }

    @Test
    fun logout_postsSnakeCaseBodyAndParsesRevoked() = runTest {
        var path = ""
        var body = ""
        val engine = MockEngine { request ->
            path = request.url.encodedPath
            body = (request.body as TextContent).text
            respond(
                """{"ok":true,"data":{"revoked":true}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val data = api(engine).logout(LogoutRequest("rt-1"))
        assertEquals("/api/v1/auth/logout", path)
        assertTrue(body.contains(""""refresh_token":"rt-1""""))
        assertTrue(data.revoked)
    }

    @Test
    fun refresh10005_throwsApiException() = runTest {
        val engine = jsonResponse("""{"ok":false,"error":{"code":10005,"message":"token expired"}}""")
        try {
            api(engine).refresh(RefreshRequest("old-r"))
            fail("expected ApiException")
        } catch (e: ApiException) {
            assertEquals(ErrorCode.TOKEN_EXPIRED, e.code)
        }
    }
}
