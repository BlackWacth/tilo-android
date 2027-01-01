package vip.sowhat.tilo.feature.auth

import vip.sowhat.tilo.core.model.api.ApiException
import vip.sowhat.tilo.core.model.api.ErrorCode
import vip.sowhat.tilo.core.model.validation.AuthRules
import java.io.IOException

internal data class AuthFormErrors(
    val usernameError: String? = null,
    val passwordError: String? = null,
    val generalError: String? = null,
)

/**
 * 登录/注册错误映射（对应 Penpot「状态示例 · 错误与加载」及 ERROR_CODES.md）：
 * 10001 用户名已被占用 · 10002 用户名或密码错误 · 10003 字段级错误 · 网络异常 → 通用错误。
 */
internal fun mapAuthError(error: Throwable): AuthFormErrors = when (error) {
    is ApiException -> when (error.code) {
        ErrorCode.USERNAME_TAKEN -> AuthFormErrors(usernameError = "用户名已被占用")
        ErrorCode.INVALID_CREDENTIALS -> AuthFormErrors(generalError = "用户名或密码错误")
        ErrorCode.VALIDATION_FAILED -> {
            val fields = error.details.map { it.field }.toSet()
            val usernameError = if ("username" in fields) AuthRules.MSG_USERNAME_INVALID else null
            val passwordError = if ("password" in fields) AuthRules.MSG_PASSWORD_INVALID else null
            if (usernameError != null || passwordError != null) {
                AuthFormErrors(usernameError = usernameError, passwordError = passwordError)
            } else {
                AuthFormErrors(generalError = "输入内容不符合要求，请检查后重试")
            }
        }
        ErrorCode.INVALID_REQUEST -> AuthFormErrors(generalError = "请求有误，请稍后重试")
        else -> AuthFormErrors(generalError = "操作失败，请稍后重试（${error.code}）")
    }
    is IOException -> AuthFormErrors(generalError = "网络不可用，请检查连接")
    else -> AuthFormErrors(generalError = "操作失败，请稍后重试")
}
