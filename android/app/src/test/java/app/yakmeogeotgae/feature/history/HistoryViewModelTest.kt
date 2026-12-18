package app.yakmeogeotgae.feature.history

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.history.HistoryRepository
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseMark
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val text = HistoryText(ApplicationProvider.getApplicationContext())
    private val today: LocalDate = FamilyCalendar.date(MockData.designTime)

    private class TestClock(
        var now: Instant,
    ) : Clock() {
        override fun instant(): Instant = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    /** 복용 읽기를 실패시키거나 붙잡는다 */
    private class ControlledApi(
        private val base: ApiClient,
    ) : ApiClient by base {
        var failure: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        var loads = 0

        override suspend fun doses(
            familyId: String,
            date: LocalDate,
        ): List<Dose> {
            loads++
            val held = gate
            gate = null
            held?.await()
            failure?.let { throw it }
            return base.doses(familyId, date)
        }
    }

    private val clock = TestClock(MockData.designTime)
    private val api = ControlledApi(MockApiClient(clock))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.opened(): HistoryViewModel {
        val viewModel = HistoryViewModel(HistoryRepository(api), clock, text)
        viewModel.onAction(HistoryAction.Open(family))
        return viewModel
    }

    private fun TestScope.loaded(): HistoryViewModel {
        val viewModel = opened()
        act(viewModel, HistoryAction.Start)
        viewModel.onAction(HistoryAction.Stop)
        return viewModel
    }

    private fun TestScope.act(
        viewModel: HistoryViewModel,
        action: HistoryAction,
    ) {
        viewModel.onAction(action)
        testScheduler.runCurrent()
    }

    private val HistoryViewModel.content: HistoryContent get() = state.value.content!!

    private fun HistoryViewModel.day(number: Int) = content.days.first { it.date.dayOfMonth == number }

    @Test
    fun `처음에는 전체와 오늘이 선택되고 별이 된 반려동물은 칩에 없다 #31 AC-1 AC-7`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            assertEquals(listOf("전체", "콩이", "보리"), viewModel.content.chips.map { it.name })
            assertEquals(listOf(true, false, false), viewModel.content.chips.map { it.isSelected })
            assertEquals("2026년 12월", viewModel.content.monthTitle)
            assertEquals(2, viewModel.content.leadingBlanks)
            assertTrue(viewModel.day(4).isSelected)
            assertEquals("12월 4일 금요일", viewModel.content.list?.title)
            assertEquals(
                6,
                viewModel.content.list
                    ?.rows
                    ?.size,
            )
            assertNull(viewModel.content.summary)
        }

    @Test
    fun `날짜마다 서버의 표시가 있고 뒤의 날짜는 누를 수 없다 #31 AC-3 AC-4`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            assertEquals(DoseMark.COMPLETED, viewModel.day(1).mark)
            assertEquals(DoseMark.MISSED, viewModel.day(2).mark)
            assertNull(viewModel.day(5).mark)
            assertTrue(viewModel.day(5).isFuture)
            act(viewModel, HistoryAction.SelectDay(today.plusDays(1)))
            assertTrue(viewModel.day(4).isSelected)
        }

    @Test
    fun `지난 날짜의 목록에 늦은 기록과 탈퇴한 회원과 건너뜀이 보인다 #31 AC-10 AC-11`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            act(viewModel, HistoryAction.SelectDay(today.minusDays(1)))

            assertEquals(
                listOf(
                    DoseRowState.Done(MemberIcon.Cloud, "태풍 (나)", "오전 8:06"),
                    DoseRowState.Done(MemberIcon.Flower, "엄마", "오전 8:15"),
                    DoseRowState.Skip(MemberIcon.Leaf, "아빠", "오후 1:05", "병원에서 쉬래요"),
                    DoseRowState.Done(MemberIcon.Sun, "누나", "오후 9:20 · 늦게 기록"),
                    DoseRowState.Done(null, "탈퇴한 회원", "오후 10:02"),
                ),
                viewModel.content.list
                    ?.rows
                    ?.map { it.state },
            )
        }

    @Test
    fun `오늘의 기록 없는 줄은 놓침 시각 뒤면 놓침이고 그 전이면 비어 있다 #31 AC-12`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            assertEquals(
                listOf(DoseRowState.Closed, DoseRowState.Upcoming, DoseRowState.Upcoming),
                viewModel.content.list
                    ?.rows
                    ?.map { it.state }
                    ?.takeLast(3),
            )
        }

    @Test
    fun `반려동물을 고르면 표시와 목록과 카드가 그 반려동물의 것이고 고른 날은 그대로다 #31 AC-8 AC-9`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            act(viewModel, HistoryAction.SelectPet(MockData.ID.KONGI))

            assertEquals("콩이의 12월", viewModel.content.summary?.title)
            assertEquals("놓친 날 1일 · 모두 챙긴 날 2일", viewModel.content.summary?.detail)
            assertTrue(
                viewModel.content.list!!
                    .rows
                    .all { it.petName == "콩이" },
            )
            assertTrue(viewModel.day(4).isSelected)
            assertNull(viewModel.day(4).mark)

            act(viewModel, HistoryAction.SelectPet(null))

            assertEquals(listOf(true, false, false), viewModel.content.chips.map { it.isSelected })
            assertNull(viewModel.content.summary)
            assertEquals(
                6,
                viewModel.content.list
                    ?.rows
                    ?.size,
            )
            assertTrue(viewModel.day(4).isSelected)
        }

    @Test
    fun `지난 달은 마지막 날, 뒤의 달은 고른 날이 없고, 이번 달은 오늘이다 #31 AC-6`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            act(viewModel, HistoryAction.MoveMonth(-1))
            assertEquals("2026년 11월", viewModel.content.monthTitle)
            assertTrue(viewModel.day(30).isSelected)
            assertEquals(emptyList<Any>(), viewModel.content.list?.rows)

            act(viewModel, HistoryAction.MoveMonth(2))
            assertEquals("2027년 1월", viewModel.content.monthTitle)
            assertNull(viewModel.content.list)

            act(viewModel, HistoryAction.MoveMonth(-1))
            assertTrue(viewModel.day(4).isSelected)
        }

    @Test
    fun `처음 불러오기가 실패하면 오류 화면이고 다시 시도하면 보인다 #31 AC-14`() =
        runTest(dispatcher) {
            api.failure = IOException()
            val viewModel = loaded()
            assertEquals(HistoryPhase.FAILED, viewModel.state.value.phase)

            api.failure = null
            act(viewModel, HistoryAction.Retry)
            assertEquals(HistoryPhase.LOADED, viewModel.state.value.phase)
        }

    @Test
    fun `날짜를 바꾼 뒤 실패하면 오류 화면이고 같은 선택의 다시 불러오기는 보던 화면을 둔다 #31 AC-14`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            val before = viewModel.content
            api.failure = IOException()

            act(viewModel, HistoryAction.Start)
            viewModel.onAction(HistoryAction.Stop)
            assertEquals(HistoryPhase.LOADED, viewModel.state.value.phase)
            assertEquals(before, viewModel.content)

            act(viewModel, HistoryAction.SelectDay(today.minusDays(1)))
            assertEquals(HistoryPhase.FAILED, viewModel.state.value.phase)
        }

    @Test
    fun `늦게 온 앞 선택의 결과는 버린다 #31 AC-15`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            val gate = CompletableDeferred<Unit>()
            api.gate = gate

            act(viewModel, HistoryAction.Start)
            act(viewModel, HistoryAction.SelectDay(today.minusDays(2)))
            gate.complete(Unit)
            testScheduler.runCurrent()
            viewModel.onAction(HistoryAction.Stop)

            assertEquals("12월 2일 수요일", viewModel.content.list?.title)
        }

    @Test
    fun `지난 날짜를 보고 있어도 오늘의 다음 경계 시각에 다시 불러온다 #31 AC-15`() =
        runTest(dispatcher) {
            val viewModel = opened()
            act(viewModel, HistoryAction.Start)
            act(viewModel, HistoryAction.SelectDay(today.minusDays(1)))
            val before = api.loads

            // 오후 8:10의 다음 경계는 신장 영양제의 기록 가능 시각(오후 9:00)이다.
            advanceTimeBy(Duration.ofMinutes(50).toMillis() - 1)
            assertEquals(before, api.loads)
            clock.now = clock.now.plus(Duration.ofMinutes(50))
            advanceTimeBy(2)

            // 지난 날짜는 한 번에 날짜 둘을 읽는다.
            assertEquals(before + 2, api.loads)
            viewModel.onAction(HistoryAction.Stop)
        }

    @Test
    fun `날짜가 지난 뒤에 불러오면 새 오늘이 선택된다 #31 AC-1`() =
        runTest(dispatcher) {
            val viewModel = opened()
            clock.now = clock.now.plus(Duration.ofDays(28))

            act(viewModel, HistoryAction.Start)
            viewModel.onAction(HistoryAction.Stop)

            assertEquals("2027년 1월", viewModel.content.monthTitle)
            assertEquals(
                1,
                viewModel.content.days
                    .first { it.isSelected }
                    .date.dayOfMonth,
            )
        }

    @Test
    fun `별로 보낸 반려동물의 복용은 목록에 없다 #31 AC-7 PET-10`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            act(viewModel, HistoryAction.SelectDay(today.minusDays(3)))

            assertFalse(
                viewModel.content.list!!
                    .rows
                    .any { it.id == MockData.ID.DOSE_CHOCO_LEFT },
            )
        }

    @Test
    fun `별이 됐거나 지워진 반려동물을 고르면 전체로 돌아간다 #31`() =
        runTest(dispatcher) {
            // lint-vm: covers AppError.notFound (NABI는 다른 가족이라 목이 404를 준다)
            for (petId in listOf(MockData.ID.CHOCO, MockData.ID.NABI)) {
                val viewModel = loaded()

                act(viewModel, HistoryAction.SelectPet(petId))

                assertEquals(HistoryPhase.LOADED, viewModel.state.value.phase)
                assertEquals(listOf(true, false, false), viewModel.content.chips.map { it.isSelected })
                assertNull(viewModel.content.summary)
            }
        }

    @Test
    fun `가족을 바꾸면 이번 달과 오늘과 전체다 #31 AC-16`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            act(viewModel, HistoryAction.SelectPet(MockData.ID.KONGI))
            act(viewModel, HistoryAction.MoveMonth(-1))

            viewModel.onAction(HistoryAction.Open(Family(MockData.ID.STUDIO, "자취방", MockData.ID.MOM, emptyList())))
            act(viewModel, HistoryAction.Start)
            viewModel.onAction(HistoryAction.Stop)

            assertEquals("2026년 12월", viewModel.content.monthTitle)
            assertEquals("자취방", viewModel.state.value.familyName)
            assertEquals(
                "전체",
                viewModel.content.chips
                    .single { it.isSelected }
                    .name,
            )
            assertTrue(viewModel.day(4).isSelected)
        }

    @Test
    fun `예정 1시간의 분이 끝난 뒤에 남긴 먹임만 늦게 기록이다 #31 AC-10 DOSE-5`() =
        runTest(dispatcher) {
            for ((minutes, expected) in listOf(59L to "오전 8:59", 60L to "오전 9:00", 61L to "오전 9:01 · 늦게 기록")) {
                val mock = MockApiClient(clock)
                val day = today.minusDays(1)
                val scheduled = FamilyCalendar.instant(day, LocalTime.of(8, 0))
                val source = mock.doses(MockData.ID.FAMILY, day).first()
                val record = source.activeRecord!!.copy(recordedAt = scheduled.plus(Duration.ofMinutes(minutes)))
                val dose = source.copy(history = listOf(record), recordedAt = record.recordedAt)
                val snapshot =
                    HistoryRepository(mock)
                        .load(mock.families().first(), java.time.YearMonth.from(day), day, null, today)
                        .day
                        .copy(doses = listOf(dose))

                val content =
                    HistoryContent.of(
                        HistoryContent.Selection(java.time.YearMonth.from(day), day, null),
                        snapshot.pets,
                        emptyList(),
                        snapshot,
                        clock.now,
                        text,
                    )

                assertEquals(
                    expected,
                    (
                        content.list!!
                            .rows
                            .first()
                            .state as DoseRowState.Done
                    ).timeText,
                )
            }
        }

    @Test
    fun `당겨서 새로고침이 성공하면 1초 동안 알리고 돌아온다 (#40 AC-2)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            act(viewModel, HistoryAction.Refresh)
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)

            testScheduler.advanceTimeBy(999)
            testScheduler.runCurrent()
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
        }

    @Test
    fun `새로고침 중에 다른 불러오기가 성공해도 새로 불러왔다고 알린다 (#161)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            val gate = CompletableDeferred<Unit>()
            api.gate = gate
            act(viewModel, HistoryAction.Refresh)

            act(viewModel, HistoryAction.Retry)
            gate.complete(Unit)
            testScheduler.runCurrent()

            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
        }

    @Test
    fun `화면을 떠나면 새로고침 표시를 거둔다 (#40 AC-2)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(HistoryAction.Refresh)
            testScheduler.runCurrent()

            viewModel.onAction(HistoryAction.Stop)

            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
        }

    @Test
    fun `당겨서 새로고침이 실패하면 보던 화면을 두고 바로 돌아온다 (#40 AC-3)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            api.failure = IOException()

            act(viewModel, HistoryAction.Refresh)

            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
            assertEquals(HistoryPhase.LOADED, viewModel.state.value.phase)
        }
}
