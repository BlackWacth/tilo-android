package vip.sowhat.tilo.core.model.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 统一响应信封（tilo-server/docs/API.md §1.2）。
 *
 * 服务端对所有接口（含错误）都返回 { ok, data?, error? } 结构；
 * 客户端业务分支只看 ok / error.code，不依赖 HTTP 状态码。
 */
@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: ApiErrorBody? = null,
)

@Serializable
data class ApiErrorBody(
    val code: Int,
    val message: String = "",
    val details: JsonElement? = null,
)

/** 字段级校验错误（10003 details 的元素，形如 {"field":"password","message":"must be 8-16 characters"}）。 */
data class FieldError(
    val field: String,
    val message: String = "",
)

/** 业务错误（error.code）。不携带 HTTP 状态码语义。 */
class ApiException(
    val code: Int,
    message: String = "",
    val details: List<FieldError> = emptyList(),
) : Exception(message.ifBlank { "api error $code" })

fun ApiErrorBody.toApiException(): ApiException = ApiException(code, message, parseFieldErrors(details))

fun parseFieldErrors(details: JsonElement?): List<FieldError> {
    val array = details as? JsonArray ?: return emptyList()
    return array.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val field = (obj["field"] as? JsonPrimitive)?.content ?: return@mapNotNull null
        val message = (obj["message"] as? JsonPrimitive)?.content ?: ""
        FieldError(field, message)
    }
}
