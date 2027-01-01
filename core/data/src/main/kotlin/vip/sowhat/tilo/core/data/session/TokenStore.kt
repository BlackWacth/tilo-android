package vip.sowhat.tilo.core.data.session

/** 本地保存的登录会话（token 在落盘前由 Keystore AES-GCM 加密）。 */
data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
    val userId: Long,
    val username: String,
)

/** Token 持久化抽象：Android 用 DataStore + Keystore（见 DataStoreTokenStore）。 */
interface TokenStore {
    suspend fun read(): StoredSession?
    suspend fun save(session: StoredSession)
    suspend fun clear()
}
