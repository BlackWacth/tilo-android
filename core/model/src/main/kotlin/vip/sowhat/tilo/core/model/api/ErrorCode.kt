package vip.sowhat.tilo.core.model.api

/** 服务端错误码（tilo-server/docs/ERROR_CODES.md）。业务分支只看 code。 */
object ErrorCode {
    // auth 10xxx
    const val USERNAME_TAKEN = 10001
    const val INVALID_CREDENTIALS = 10002
    const val VALIDATION_FAILED = 10003
    const val TOKEN_INVALID = 10004
    const val TOKEN_EXPIRED = 10005
    const val REFRESH_TOKEN_REVOKED = 10006

    // content 20xxx
    const val WORD_NOT_FOUND = 20001
    const val NOT_IN_DICTIONARY = 20002
    const val INVALID_QUERY = 20003
    const val CONTENT_NOT_READY = 20004
    const val CONTENT_RESOURCE_NOT_FOUND = 20005

    // sync 30xxx
    const val INVALID_SYNC_ITEM = 30001
    const val INVALID_CURSOR = 30002
    const val SYNC_BATCH_TOO_LARGE = 30003

    // 通用 40xxx / 50000
    const val INVALID_REQUEST = 40000
    const val RESOURCE_NOT_FOUND = 40001
    const val METHOD_NOT_ALLOWED = 40002
    const val INTERNAL_ERROR = 50000

    /** access token 缺失/无效/过期（可尝试刷新后重放）。 */
    fun isAccessTokenError(code: Int): Boolean = code == TOKEN_INVALID || code == TOKEN_EXPIRED

    /** token 链路失效，必须回登录页（10004/10005/10006）。 */
    fun isSessionInvalid(code: Int): Boolean =
        code == TOKEN_INVALID || code == TOKEN_EXPIRED || code == REFRESH_TOKEN_REVOKED
}
