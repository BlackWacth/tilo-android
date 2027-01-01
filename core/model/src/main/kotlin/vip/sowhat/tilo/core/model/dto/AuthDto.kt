package vip.sowhat.tilo.core.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** POST /auth/register 请求体（username + password，无 email）。 */
@Serializable
data class RegisterRequest(
    val username: String,
    val password: String,
)

/** POST /auth/login 请求体。 */
@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

/** POST /auth/refresh 请求体。 */
@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

/** POST /auth/logout 请求体。 */
@Serializable
data class LogoutRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class UserDto(
    val id: Long,
    val username: String,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class TokenPairDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long = 900,
    @SerialName("refresh_token") val refreshToken: String,
)

/** register / login 的 data。 */
@Serializable
data class AuthData(
    val user: UserDto,
    val tokens: TokenPairDto,
)

/** refresh 的 data（不含 user）。 */
@Serializable
data class RefreshData(
    val tokens: TokenPairDto,
)

@Serializable
data class LogoutData(
    val revoked: Boolean = true,
)
