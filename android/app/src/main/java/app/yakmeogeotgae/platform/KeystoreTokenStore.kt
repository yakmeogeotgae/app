package app.yakmeogeotgae.platform

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.json.YakJSON
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.util.Base64

/**
 * 서버 토큰을 Keystore 키로 암호화해 DataStore에 둔다(ADR-0010, spec #19 AC-26).
 * 파일 `datastore/yak_tokens.preferences_pb`는 백업과 기기 이전에서 빠진다(`data_extraction_rules.xml`).
 */
class KeystoreTokenStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    private val cryptoDispatcher: CoroutineDispatcher,
) : TokenStore {
    /** 풀지 못하면(키가 사라짐, 값이 망가짐) 값을 지우고 토큰이 없는 것으로 본다. */
    override suspend fun load(): AuthTokens? {
        val preferences = dataStore.data.first()
        val iv = preferences[IV] ?: return null
        val cipherText = preferences[CIPHER_TEXT] ?: return null
        return try {
            withContext(cryptoDispatcher) {
                val plain = cipher.open(Sealed(decode(iv), decode(cipherText)))
                YakJSON.json.decodeFromString(AuthTokens.serializer(), plain.decodeToString())
            }
        } catch (e: GeneralSecurityException) {
            clear()
            null
        } catch (e: IllegalArgumentException) {
            // Base64나 JSON이 망가짐(SerializationException 포함)
            clear()
            null
        }
    }

    override suspend fun save(tokens: AuthTokens) {
        val sealed =
            withContext(cryptoDispatcher) {
                cipher.seal(YakJSON.json.encodeToString(AuthTokens.serializer(), tokens).encodeToByteArray())
            }
        dataStore.edit {
            it[IV] = encode(sealed.iv)
            it[CIPHER_TEXT] = encode(sealed.cipherText)
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val IV = stringPreferencesKey("iv")
        val CIPHER_TEXT = stringPreferencesKey("cipherText")

        fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

        fun decode(text: String): ByteArray = Base64.getDecoder().decode(text)
    }
}
