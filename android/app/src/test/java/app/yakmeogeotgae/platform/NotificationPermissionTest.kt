package app.yakmeogeotgae.platform

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.feature.alerts.DataStoreAlertStore
import app.yakmeogeotgae.feature.alerts.InMemoryAlertStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class NotificationPermissionTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = InMemoryAlertStore()
    private val permission = SystemNotificationPermission(context, store)

    @After
    fun tearDown() = scope.cancel()

    private fun enableNotifications(enabled: Boolean) =
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(enabled)

    @Test
    @Config(sdk = [33])
    fun `13부터는 권한 창을 띄우기 전이면 묻기 전이다 (AC-7)`() =
        runTest {
            enableNotifications(false)
            assertEquals(NotificationStatus.NOT_DETERMINED, permission.status())

            store.saveRequestedPermission()
            assertEquals(NotificationStatus.DENIED, permission.status())
        }

    @Test
    @Config(sdk = [33])
    fun `켠 적이 있는 알림을 끄면 꺼짐이다 (AC-8)`() =
        runTest {
            enableNotifications(true)
            assertEquals(NotificationStatus.AUTHORIZED, permission.status())

            enableNotifications(false)
            assertEquals(NotificationStatus.DENIED, permission.status())
        }

    @Test
    @Config(sdk = [32])
    fun `12 이하는 묻기 전이 없다 (AC-7a)`() =
        runTest {
            enableNotifications(false)

            assertEquals(NotificationStatus.DENIED, permission.status())
        }

    @Test
    fun `보여 준 안내는 기기에 남는다 (AC-6, AC-7, AC-8)`() =
        runTest {
            val file = File(folder.root, "yak_settings.preferences_pb")
            val saved = DataStoreAlertStore(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))
            val day = LocalDate.of(2026, 12, 4)

            saved.saveSeenTermsDate(day)
            saved.saveAskedPermission()
            saved.saveOffDialogDay(day.plusDays(1))
            saved.saveRequestedPermission()

            assertEquals(day, saved.seenTermsDate())
            assertEquals(day.plusDays(1), saved.offDialogDay())
            assertTrue(saved.askedPermission() && saved.requestedPermission())
        }
}
