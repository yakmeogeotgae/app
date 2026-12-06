package app.yakmeogeotgae.platform

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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

/** 마지막으로 본 가족의 저장 [#20 AC-37] */
@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreLastFamilyStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    private fun store(file: File): DataStoreLastFamilyStore {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob()).also(scopes::add)
        return DataStoreLastFamilyStore(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))
    }

    @Test
    fun `저장한 가족을 다시 만든 저장소에서도 읽는다 (#20 AC-37)`() =
        runTest {
            val file = File(folder.root, "yak_settings.preferences_pb")
            val first = store(file)
            assertNull(first.load())

            first.save("family-studio")
            scopes.forEach { it.cancel() }

            assertEquals("family-studio", store(file).load())
        }

    @Test
    fun `파일이 망가졌으면 값이 없는 것으로 본다 (#20 AC-37)`() =
        runTest {
            val file = File(folder.root, "broken.preferences_pb").apply { writeBytes(byteArrayOf(0x7f, 0x01, 0x02, 0x03)) }

            assertNull(store(file).load())
        }
}
