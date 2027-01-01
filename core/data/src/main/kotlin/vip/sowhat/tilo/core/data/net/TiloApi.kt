package vip.sowhat.tilo.core.data.net

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import vip.sowhat.tilo.core.model.api.ApiEnvelope
import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.api.toApiException
import vip.sowhat.tilo.core.model.dto.AuthData
import vip.sowhat.tilo.core.model.dto.LoginRequest
import vip.sowhat.tilo.core.model.dto.LogoutData
import vip.sowhat.tilo.core.model.dto.LogoutRequest
import vip.sowhat.tilo.core.model.dto.RefreshData
import vip.sowhat.tilo.core.model.dto.RefreshRequest
import vip.sowhat.tilo.core.model.dto.RegisterRequest
import java.io.IOException

object ApiConfig {
    /** 默认服务端地址（API.md §1）。设置页可覆盖（后续阶段）。 */
    const val DEFAULT_BASE_URL = "https://tilo.sowhat.vip/api/v1"
}

/** 认证接口（M1 只有 auth 4 个接口）。 */
interface AuthApi {
    suspend fun register(request: RegisterRequest): AuthData
    suspend fun login(request: LoginRequest): AuthData
    suspend fun refresh(request: RefreshRequest): RefreshData
    suspend fun logout(request: LogoutRequest): LogoutData
}

/**
 * Ktor 实现：HTTP 状态码不参与业务分支，先读 body 解 ApiEnvelope；
 * ok=false → 抛 ApiException(code, message, details)；网络/解析异常 → IOException。
 */
class TiloApi(
    private val client: HttpClient,
    private val json: Json,
    private val baseUrl: String = ApiConfig.DEFAULT_BASE_URL,
) : AuthApi {

    override suspend fun register(request: RegisterRequest): AuthData =
        post("/auth/register", request, AuthData.serializer())

    override suspend fun login(request: LoginRequest): AuthData =
        post("/auth/login", request, AuthData.serializer())

    override suspend fun refresh(request: RefreshRequest): RefreshData =
        post("/auth/refresh", request, RefreshData.serializer())

    override suspend fun logout(request: LogoutRequest): LogoutData =
        post("/auth/logout", request, LogoutData.serializer())

    private suspend fun <T> post(
        path: String,
        body: Any,
        dataSerializer: KSerializer<T>,
    ): T {
        val response: HttpResponse = client.post(baseUrl.trimEnd('/') + path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return safeCall(response, dataSerializer)
    }

    private suspend fun <T> safeCall(
        response: HttpResponse,
        dataSerializer: KSerializer<T>,
    ): T {
        val text = response.bodyAsText()
        val envelope: ApiEnvelope<T> = try {
            json.decodeFromString(ApiEnvelope.serializer(dataSerializer), text)
        } catch (e: Exception) {
            throw IOException("Invalid response body (HTTP ${response.status.value})", e)
        }
        if (!envelope.ok) {
            throw envelope.error?.toApiException()
                ?: ApiException(ErrorCode.INVALID_REQUEST, "missing error body")
        }
        return envelope.data ?: throw IOException("missing data in response")
    }
}
