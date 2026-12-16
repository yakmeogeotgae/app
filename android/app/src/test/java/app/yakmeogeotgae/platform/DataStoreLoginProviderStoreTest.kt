package app.yakmeogeotgae.platform

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreLoginProviderStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `로그인 수단을 저장하고 지운다 (#36 AC-2·AC-3)`() =
        runTest {
            val file = File(folder.root, "yak_settings.preferences_pb")
            val store = DataStoreLoginProviderStore(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))
            assertNull(store.load())

            store.save(SocialProvider.APPLE)
            assertEquals(SocialProvider.APPLE, store.load())

            store.clear()
            assertNull(store.load())
        }
}
