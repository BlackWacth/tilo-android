package vip.sowhat.tilo.core.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * DataStore Preferences + Keystore 加密的 TokenStore。
 * access_token / refresh_token 加密保存；expires_at / user_id / username 为普通值。
 * DataStore 文件：filesDir/datastore/tilo_tokens.preferences_pb（无明文 token）。
 */
class DataStoreTokenStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: KeystoreCipher,
) : TokenStore {

    override suspend fun read(): StoredSession? = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        val accessEncoded = prefs[Keys.ACCESS_TOKEN] ?: return@withContext null
        val refreshEncoded = prefs[Keys.REFRESH_TOKEN] ?: return@withContext null
        try {
            val access = cipher.decrypt(accessEncoded)
            val refresh = cipher.decrypt(refreshEncoded)
            if (access.isBlank() || refresh.isBlank()) return@withContext null
            StoredSession(
                accessToken = access,
                refreshToken = refresh,
                expiresAtEpochMs = prefs[Keys.EXPIRES_AT] ?: 0L,
                userId = prefs[Keys.USER_ID] ?: 0L,
                username = prefs[Keys.USERNAME] ?: "",
            )
        } catch (_: Exception) {
            // 密钥失效或数据损坏：视为未登录
            null
        }
    }

    override suspend fun save(session: StoredSession) {
        withContext(Dispatchers.IO) {
            dataStore.edit { prefs ->
                prefs[Keys.ACCESS_TOKEN] = cipher.encrypt(session.accessToken)
                prefs[Keys.REFRESH_TOKEN] = cipher.encrypt(session.refreshToken)
                prefs[Keys.EXPIRES_AT] = session.expiresAtEpochMs
                prefs[Keys.USER_ID] = session.userId
                prefs[Keys.USERNAME] = session.username
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            dataStore.edit { prefs -> prefs.clear() }
        }
    }

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER_ID = longPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
    }
}
