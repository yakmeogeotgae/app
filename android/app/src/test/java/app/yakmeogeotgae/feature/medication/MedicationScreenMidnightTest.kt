package app.yakmeogeotgae.feature.medication

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.FamilyRequestGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneOffset

/** 약 화면이 0시의 다시 읽기를 켜고 끄는 연결(#161). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MedicationScreenMidnightTest {
    @get:Rule
    val compose = createComposeRule()

    private val dispatcher = StandardTestDispatcher()
    private var reads = 0
    private val mock = MockApiClient(Clock.fixed(MockData.designTime, ZoneOffset.UTC))
    private val api =
        object : ApiClient by mock {
            override suspend fun medications(familyId: String): List<Medication> {
                reads++
                return mock.medications(familyId)
            }
        }
    private val untilMidnight =
        Duration
            .between(
                MockData.designTime,
                FamilyCalendar.instant(FamilyCalendar.date(MockData.designTime).plusDays(1), LocalTime.MIDNIGHT),
            ).toMillis()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun list() =
        MedicationListViewModel(
            Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList()),
            MedicationRepository(api),
            Clock.fixed(MockData.designTime, ZoneOffset.UTC),
            MedicationText(ApplicationProvider.getApplicationContext()),
        )

    private fun settle(millis: Long = 0) {
        compose.waitForIdle()
        dispatcher.scheduler.advanceTimeBy(millis)
        dispatcher.scheduler.runCurrent()
    }

    /** 화면이 떠 있으면 0시에 다시 읽고, 벗어나면 읽지 않는다 */
    private fun assertMidnightReload(shows: (Boolean) -> Unit) {
        settle()
        val first = reads

        settle(untilMidnight)
        assertEquals(first + 1, reads)

        compose.runOnIdle { shows(false) }
        settle(Duration.ofDays(2).toMillis())
        assertEquals(first + 1, reads)
    }

    @Test
    fun `약 목록 화면은 떠 있는 동안 0시에 다시 읽는다 (#161)`() {
        val list = list()
        var shown by mutableStateOf(true)
        compose.setContent {
            YakTheme(darkTheme = false) {
                if (shown) MedicationListScreen(list, "콩이네", onFamilyTap = {}, onAdd = {}, onOpen = {})
            }
        }

        assertMidnightReload { shown = it }
    }

    @Test
    fun `약 상세 화면은 떠 있는 동안 0시에 다시 읽는다 (#161)`() {
        val list = list()
        val detail = MedicationDetailViewModel(list, MockData.ID.HEART, FamilyRequestGate(CoroutineScope(dispatcher)))
        var shown by mutableStateOf(true)
        compose.setContent {
            YakTheme(darkTheme = false) {
                if (shown) MedicationDetailScreen(list, MockData.ID.HEART, onBack = {}, onEdit = {}, viewModel = detail)
            }
        }

        assertMidnightReload { shown = it }
    }
}
