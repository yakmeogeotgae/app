package app.yakmeogeotgae.platform

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * 토큰 저장소 [#19 AC-26]. Robolectric은 Android Keystore를 흉내 내지 못해 같은 AES-GCM을 소프트웨어 키로 돌린다.
 * Keystore 키를 만드는 일(`KeystoreKeys`)은 기기에서만 확인한다.
 */
class KeystoreTokenStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(dispatcher + SupervisorJob())
    private val tokens = AuthTokens(accessToken = "secret-access", refreshToken = "secret-refresh")

    private fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private lateinit var file: File

    private fun store(key: SecretKey): KeystoreTokenStore {
        file = File(folder.root, "yak_tokens.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        return KeystoreTokenStore(dataStore, AesGcmTokenCipher { key }, dispatcher)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `저장한 적이 없으면 토큰이 없다`() =
        runTest(dispatcher) {
            assertNull(store(newKey()).load())
        }

    @Test
    fun `저장한 토큰을 다시 읽는다`() =
        runTest(dispatcher) {
            val store = store(newKey())

            store.save(tokens)

            assertEquals(tokens, store.load())
        }

    @Test
    fun `파일에는 토큰의 원문이 없다`() =
        runTest(dispatcher) {
            store(newKey()).save(tokens)

            val content = String(file.readBytes(), Charsets.ISO_8859_1)
            assertFalse(content.contains("secret-access"))
            assertFalse(content.contains("secret-refresh"))
        }

    @Test
    fun `지우면 토큰이 없다`() =
        runTest(dispatcher) {
            val store = store(newKey())
            store.save(tokens)

            store.clear()

            assertNull(store.load())
        }

    @Test
    fun `키가 바뀌어 풀지 못하면 값을 지우고 토큰이 없는 것으로 본다`() =
        runTest(dispatcher) {
            var key = newKey()
            val dataStore = dataStoreFor("broken")
            val store = KeystoreTokenStore(dataStore, AesGcmTokenCipher { key }, dispatcher)
            store.save(tokens)

            key = newKey()

            assertNull(store.load())
            assertTrue(
                dataStore.data
                    .first()
                    .asMap()
                    .isEmpty(),
            )
        }

    private fun dataStoreFor(name: String) =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { File(folder.root, "$name.preferences_pb") })
}
