package vip.sowhat.tilo.core.model.validation

/** 账号规则，对齐服务端 API.md §2.1。 */
object AuthRules {
    val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{3,32}$")
    const val USERNAME_MIN = 3
    const val USERNAME_MAX = 32
    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 16

    const val MSG_USERNAME_EMPTY = "请输入用户名"
    const val MSG_USERNAME_INVALID = "用户名需为 3–32 位字母、数字或下划线"
    const val MSG_PASSWORD_EMPTY = "请输入密码"
    const val MSG_PASSWORD_INVALID = "密码需为 8–16 位"

    /** 返回 null 表示通过。 */
    fun usernameError(username: String): String? = when {
        username.isEmpty() -> MSG_USERNAME_EMPTY
        !USERNAME_REGEX.matches(username) -> MSG_USERNAME_INVALID
        else -> null
    }

    /** 返回 null 表示通过。 */
    fun passwordError(password: String): String? = when {
        password.isEmpty() -> MSG_PASSWORD_EMPTY
        password.length !in PASSWORD_MIN..PASSWORD_MAX -> MSG_PASSWORD_INVALID
        else -> null
    }
}
