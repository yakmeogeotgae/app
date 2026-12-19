package app.yakmeogeotgae.feature.today

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.component.DoseRowEffectKind
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.push.PushPayload
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TodayViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val text = TodayText(ApplicationProvider.getApplicationContext())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class TestClock(
        var now: Instant,
    ) : Clock() {
        override fun instant(): Instant = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    private fun at(
        hour: Int,
        minute: Int,
    ): Instant = FamilyCalendar.instant(FamilyCalendar.date(MockData.designTime), java.time.LocalTime.of(hour, minute))

    private val clock = TestClock(MockData.designTime)
    private lateinit var api: MockApiClient

    /** 불러온 뒤의 뷰모델. 경계 시각의 반복은 [TodayAction.Stop]으로 멈춘다 */
    private fun TestScope.loaded(scenario: MockScenario = MockScenario.DESIGN): TodayViewModel {
        api = MockApiClient(clock, scenario = scenario)
        val viewModel = TodayViewModel(TodayRepository(api), clock, text)
        viewModel.onAction(TodayAction.Open(family))
        viewModel.onAction(TodayAction.Start)
        testScheduler.runCurrent()
        viewModel.onAction(TodayAction.Stop)
        return viewModel
    }

    private fun TodayViewModel.content() = state.value.content!!

    private fun TodayViewModel.row(id: String) =
        (content().groups + content().fold?.groups.orEmpty()).flatMap { it.rows }.first { it.id == id }

    @Test
    fun `시안의 오늘은 6개 중 3개를 챙겼고 놓침 배너가 있다 (#23 AC-1)`() =
        runTest(dispatcher) {
            val content = loaded().content()

            assertEquals("12월 4일 금요일", content.header.dateText)
            assertEquals("오늘 3/6", content.header.countText)
            assertEquals("챙겼어요", content.header.statusText)
            assertEquals(MascotMood.Sad, content.header.mood)
            assertEquals("오후 7:00 약 1개를 놓쳤어요. 먹였다면 밤 12시 전까지 기록해 주세요.", content.missedBanner)
            assertEquals("3개 모두 챙겼어요", content.fold?.title)
            assertEquals("오전 8:00 · 오후 1:00", content.fold?.detail)
            assertEquals(listOf("오후 7:00", "오후 8:00 · 지금", "오후 10:00"), content.groups.map { it.title })
        }

    @Test
    fun `먹였어요는 바로 반영하고 조사에 맞는 토스트를 보인다 (#23 AC-1, DOSE-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))

            assertTrue(viewModel.row(MockData.ID.DOSE_HEART_PM).state is DoseRowState.Done)
            assertEquals("오늘 4/6", viewModel.content().header.countText)
            assertEquals(MascotMood.Cheer, viewModel.content().header.mood)
            val toast =
                viewModel.state.value.toast
                    ?.toast as TodayToast.Given
            assertEquals("콩이 심장약을 먹였어요. 가족에게 알렸어요", toast.message)
            assertNotNull(viewModel.state.value.celebration)
        }

    @Test
    fun `되돌리면 놓침 경계 뒤의 복용은 놓침으로 돌아간다 (#23 AC-1, DOSE-8)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_EAR_DROP))
            val message =
                (
                    viewModel.state.value.toast
                        ?.toast as TodayToast.Given
                ).message

            viewModel.onAction(TodayAction.Undo(MockData.ID.DOSE_EAR_DROP))
            testScheduler.advanceUntilIdle()

            assertEquals("오후 7:00 약을 늦게 기록했어요", message)
            assertEquals(DoseRowState.Miss, viewModel.row(MockData.ID.DOSE_EAR_DROP).state)
            assertEquals(
                TodayToast.Canceled,
                viewModel.state.value.toast
                    ?.toast,
            )
        }

    @Test
    fun `기록이 실패하면 누르기 전으로 되돌리고 다시 시도를 보인다 (#23 AC-1)`() =
        runTest(dispatcher) {
            var fails = false
            api = MockApiClient(clock)
            val failing =
                object : ApiClient by api {
                    override suspend fun give(
                        doseId: String,
                        givenAt: Instant?,
                    ): Dose = if (fails) throw ApiError.Server else api.give(doseId, givenAt)
                }
            val viewModel = TodayViewModel(TodayRepository(failing), clock, text)
            viewModel.onAction(TodayAction.Open(family))
            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()
            fails = true

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.advanceUntilIdle()

            assertEquals(DoseRowState.Due, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
            assertEquals("오늘 3/6", viewModel.content().header.countText)
            assertEquals(
                TodayToast.Failed(TodayRetry.Give(MockData.ID.DOSE_HEART_PM)),
                viewModel.state.value.toast
                    ?.toast,
            )
        }

    @Test
    fun `마지막 약이면 마스코트가 끝난 뒤에 다 챙김으로 바뀐다 (#23 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_EAR_DROP))
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            clock.now = at(21, 30)

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_KIDNEY))
            assertEquals("챙겼어요", viewModel.content().header.statusText)
            testScheduler.advanceUntilIdle()

            assertEquals("다 챙겼어요", viewModel.content().header.statusText)
            assertEquals(MascotMood.Sleep, viewModel.content().header.mood)
            assertEquals("내일 첫 약은 오전 8:00이에요", viewModel.content().finished?.detail)
        }

    @Test
    fun `밤 11시 뒤에는 내일 새벽 구역과 지금 시각이 있다 (#23 AC-1, DOSE-12)`() =
        runTest(dispatcher) {
            clock.now = at(23, 40)

            val content = loaded(MockScenario.LATE_NIGHT).content()

            assertEquals("12월 4일 금요일 · 오후 11:40", content.header.dateText)
            assertEquals("12월 5일 토요일", content.dawn?.dateText)
            assertEquals(listOf("갑상선약 1정"), content.dawn?.rows?.map { it.medicineName })
            assertNull(content.finished)
        }

    @Test
    fun `가족을 바꾸면 앞 가족의 값과 토스트 요청을 지운다 (#23 AC-1, FAM-3)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.Open(Family(MockData.ID.STUDIO, "자취방", MockData.ID.MOM, emptyList())))

            assertNull(viewModel.state.value.content)
            assertNull(viewModel.state.value.toast)
        }

    @Test
    fun `처음 불러오기가 실패하면 오류 화면이다 (#23 AC-1)`() =
        runTest(dispatcher) {
            api = MockApiClient(clock)
            api.simulateFailure(ApiError.Server)
            val viewModel = TodayViewModel(TodayRepository(api), clock, text)
            viewModel.onAction(TodayAction.Open(family))

            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.advanceUntilIdle()

            assertEquals(TodayPhase.FAILED, viewModel.state.value.phase)
        }

    /** 읽기, 기록, 취소를 바꿔 끼우는 API */
    private class ScriptedApi(
        private val base: MockApiClient,
    ) : ApiClient by base {
        var giveCount = 0
        var doseReads = 0
        var giveError: Exception? = null
        var cancelError: Exception? = null
        var skipError: Exception? = null
        val skippedReasons = mutableListOf<String?>()
        var readError: Exception? = null
        var gate: CompletableDeferred<Unit>? = null

        /** 다음 복용 읽기 하나만 기다리게 한다 */
        var readGate: CompletableDeferred<Unit>? = null

        override suspend fun doses(
            familyId: String,
            date: LocalDate,
        ): List<Dose> {
            doseReads++
            readError?.let { throw it }
            readGate?.also { readGate = null }?.await()
            return base.doses(familyId, date)
        }

        override suspend fun give(
            doseId: String,
            givenAt: Instant?,
        ): Dose {
            giveCount++
            gate?.await()
            giveError?.let { throw it }
            return base.give(doseId, givenAt)
        }

        override suspend fun skip(
            doseId: String,
            reason: String?,
        ): Dose {
            skippedReasons += reason
            skipError?.let { throw it }
            return base.skip(doseId, reason)
        }

        override suspend fun cancelRecord(doseId: String): Dose {
            cancelError?.let { throw it }
            return base.cancelRecord(doseId)
        }
    }

    private fun TestScope.scripted(): Pair<TodayViewModel, ScriptedApi> {
        val scripted = ScriptedApi(MockApiClient(clock))
        val viewModel = TodayViewModel(TodayRepository(scripted), clock, text)
        viewModel.onAction(TodayAction.Open(family))
        viewModel.onAction(TodayAction.RetryLoad)
        testScheduler.runCurrent()
        return viewModel to scripted
    }

    private val studio = Family(MockData.ID.STUDIO, "자취방", MockData.ID.MOM, emptyList())

    @Test
    fun `요청이 진행 중이면 같은 복용의 기록을 한 번만 보낸다 (#21 AC-13)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            val gate = CompletableDeferred<Unit>()
            scripted.gate = gate

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()
            gate.complete(Unit)
            testScheduler.advanceUntilIdle()

            assertEquals(1, scripted.giveCount)
        }

    @Test
    fun `409, 403, 404로 거절되면 되돌리고 다시 불러온다 (#21 AC-16)`() =
        runTest(dispatcher) {
            listOf(ApiError.Conflict(ApiConflict.Stale), ApiError.NotFound, ApiError.Forbidden).forEach { error ->
                val (viewModel, scripted) = scripted()
                scripted.giveError = error
                val reads = scripted.doseReads

                viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
                testScheduler.advanceUntilIdle()

                assertEquals(DoseRowState.Due, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
                assertEquals(
                    if (error == ApiError.NotFound) TodayToast.Deleted else TodayToast.Dismiss,
                    viewModel.state.value.toast
                        ?.toast,
                )
                assertTrue(scripted.doseReads > reads)
            }
        }

    @Test
    fun `되돌리기가 실패하면 먹임으로 돌아가고 다시 시도가 취소를 다시 보낸다 (#21 AC-17)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()
            scripted.cancelError = ApiError.Server

            viewModel.onAction(TodayAction.Undo(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            assertTrue(viewModel.row(MockData.ID.DOSE_HEART_PM).state is DoseRowState.Done)
            val retry = TodayRetry.Undo(MockData.ID.DOSE_HEART_PM)
            assertEquals(
                TodayToast.Failed(retry),
                viewModel.state.value.toast
                    ?.toast,
            )
            scripted.cancelError = null
            viewModel.onAction(TodayAction.RetryRecord(retry))
            testScheduler.runCurrent()
            assertEquals(DoseRowState.Due, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
        }

    @Test
    fun `다시 불러오기가 실패하면 보던 목록을 그대로 둔다 (#21 AC-27)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            val before = viewModel.content()
            scripted.readError = ApiError.Server
            clock.now = at(23, 0)

            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()

            assertEquals(before, viewModel.content())
            assertEquals(TodayPhase.LOADED, viewModel.state.value.phase)
        }

    @Test
    fun `화면이 앞에 있으면 경계 시각에 다시 불러온다 (#21 AC-22)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            viewModel.onAction(TodayAction.Start)
            testScheduler.runCurrent()
            val reads = scripted.doseReads

            clock.now = at(21, 0)
            // 8:10의 다음 경계는 오후 9시(신장 영양제를 기록할 수 있는 때)다
            testScheduler.advanceTimeBy(FIFTY_MINUTES_MS + 1)
            testScheduler.runCurrent()
            viewModel.onAction(TodayAction.Stop)

            assertTrue(scripted.doseReads > reads)
            assertEquals(DoseRowState.Ready, viewModel.row(MockData.ID.DOSE_KIDNEY).state)
        }

    @Test
    fun `먹임 줄에는 누가 언제 먹였는지 있고 내 기록은 (나)가 붙는다 (#21 AC-6, AC-11)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))

            val mine = viewModel.row(MockData.ID.DOSE_HEART_PM).state as DoseRowState.Done
            assertEquals("태풍 (나)", mine.memberName)
            val others = viewModel.row(MockData.ID.DOSE_HEART_AM).state as DoseRowState.Done
            assertEquals("엄마", others.memberName)
            assertEquals("오전 8:03", others.timeText)
        }

    @Test
    fun `기록이 하나도 없으면 아직 못 챙겼어요다 (#21 AC-2)`() =
        runTest(dispatcher) {
            clock.now = at(9, 5)

            assertEquals("아직 못 챙겼어요", loaded(MockScenario.MISSED).content().header.statusText)
        }

    @Test
    fun `지워진 복용을 기록하면 알리고 다시 불러온다 (#39 AC-11)`() =
        runTest(dispatcher) {
            val (viewModel, api) = scripted()
            viewModel.onAction(TodayAction.Open(family))
            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()
            val reads = api.doseReads
            api.giveError = ApiError.NotFound

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            assertEquals(
                TodayToast.Deleted,
                viewModel.state.value.toast
                    ?.toast,
            )
            assertTrue(api.doseReads > reads)
        }

    @Test
    fun `함께 있는 반려동물이 있고 없음에 따라 빈 상태가 다르다 (#39 AC-9, AC-10)`() {
        val day = FamilyCalendar.date(MockData.designTime)
        val snapshot =
            TodaySnapshot(day, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), MockData.ID.TAEPUNG)
        val pet = Pet("p", family.id, PetSpecies.DOG, "콩이", "dog1", starredAt = null)

        fun empty(pets: List<Pet>) = TodayContent.of(snapshot.copy(pets = pets), MockData.designTime, text).empty

        assertEquals(TodayContent.Empty.NO_PET, empty(emptyList()))
        assertEquals(TodayContent.Empty.NO_PET, empty(listOf(pet.copy(starredAt = MockData.designTime))))
        assertEquals(TodayContent.Empty.NO_PRESCRIPTION, empty(listOf(pet)))
    }

    @Test
    fun `약이 없는 가족은 0 나누기 0이고 빈 상태다 (#21 AC-26)`() =
        runTest(dispatcher) {
            val (viewModel, _) = scripted()

            viewModel.onAction(TodayAction.Open(studio))
            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()

            assertNotNull(viewModel.content().empty)
            assertEquals("오늘 0/0", viewModel.content().header.countText)
            assertEquals(MascotMood.Sleep, viewModel.content().header.mood)
        }

    @Test
    fun `가족을 바꾼 뒤에 끝난 앞 가족의 요청은 반영하지 않는다 (#21 AC-28)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            val gate = CompletableDeferred<Unit>()
            scripted.gate = gate
            scripted.giveError = ApiError.Server
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.Open(studio))
            gate.complete(Unit)
            testScheduler.advanceUntilIdle()

            assertNull(viewModel.state.value.toast)
            assertEquals("자취방", viewModel.state.value.familyName)
        }

    @Test
    fun `마지막 약의 완료 효과는 마스코트이고 그 밖에는 발도장이다 (#21 AC-19, AC-20)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_EAR_DROP))
            assertEquals(
                DoseRowEffectKind.PAW,
                viewModel.state.value.celebration
                    ?.kind,
            )
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            clock.now = at(21, 30)

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_KIDNEY))

            assertEquals(
                DoseRowEffectKind.MASCOT,
                viewModel.state.value.celebration
                    ?.kind,
            )
        }

    private fun TodayViewModel.sheetBody() = state.value.sheet?.body

    private fun TodayViewModel.dialog() = state.value.dialog?.kind

    private fun TodayViewModel.openSkip(doseId: String) {
        onAction(TodayAction.RowTapped(doseId))
        onAction(TodayAction.OpenSkip)
    }

    @Test
    fun `놓친 줄의 복용 시트는 놓침과 세 행을 보인다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_EAR_DROP))

            val sheet = viewModel.state.value.sheet!!
            assertTrue(sheet.subtitle.endsWith("오후 7:00 · 놓침"))
            assertEquals(
                DoseSheetContent.Body.Actions(DoseSheetContent.Give.Available, canSkip = true, canNudge = true),
                sheet.body,
            )
        }

    @Test
    fun `건너뛰면 공백을 지운 사유로 바로 건너뜀이 된다 (#24 AC-1, DOSE-15)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            viewModel.onAction(TodayAction.ChangeSkipReason("  병원에서 쉬래요 "))

            viewModel.onAction(TodayAction.ConfirmSkip)
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
            val state = viewModel.row(MockData.ID.DOSE_HEART_PM).state as DoseRowState.Skip
            assertEquals("병원에서 쉬래요", state.reason)
            assertEquals("태풍 (나)", state.memberName)
            assertEquals(
                TodayToast.Skipped,
                viewModel.state.value.toast
                    ?.toast,
            )
        }

    @Test
    fun `사유가 200자를 넘으면 건너뛰지 않는다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            viewModel.onAction(TodayAction.ChangeSkipReason("가".repeat(201)))

            viewModel.onAction(TodayAction.ConfirmSkip)

            assertFalse(viewModel.state.value.canConfirmSkip)
            assertTrue(viewModel.sheetBody() is DoseSheetContent.Body.Skip)
        }

    @Test
    fun `사유 200자는 서버처럼 코드 포인트로 센다 (#163, DOSE-15)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            // 가족 이모지는 보이는 글자 1개지만 코드 포인트는 5개다
            listOf(40 to true, 41 to false).forEach { (families, allowed) ->
                viewModel.onAction(TodayAction.ChangeSkipReason(" " + "👨‍👩‍👧".repeat(families) + " "))
                assertEquals("코드 포인트 ${families * 5}", families * 5, viewModel.state.value.skipReasonCount)
                assertEquals(allowed, viewModel.state.value.canConfirmSkip)
            }
        }

    @Test
    fun `내 건너뜀은 확인 뒤에 취소한다 (#24 AC-1, DOSE-7)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            viewModel.onAction(TodayAction.ConfirmSkip)
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))
            assertTrue((viewModel.sheetBody() as DoseSheetContent.Body.Record).canCancel)
            viewModel.onAction(TodayAction.RequestCancel)
            val dialog = viewModel.dialog() as TodayDialog.Cancel
            assertEquals("건너뛰기를 취소할까요?", dialog.title)
            assertEquals("콩이 심장약 0.5정 (오후 8:00)을 다시 먹일 약으로 돌려요.", dialog.message)
            viewModel.onAction(TodayAction.ConfirmCancel(dialog.doseId))
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.dialog)
            assertEquals(DoseRowState.Due, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
        }

    @Test
    fun `남의 기록은 취소 버튼 대신 안내를 보인다 (#24 AC-1, DOSE-7)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_AM))

            val record = viewModel.sheetBody() as DoseSheetContent.Body.Record
            assertFalse(record.canCancel)
            assertEquals("기록을 남긴 엄마만 취소할 수 있어요", record.othersNote)
        }

    @Test
    fun `누나가 먼저 먹였으면 서버 값과 409 다이얼로그를 보인다 (#24 AC-1, DOSE-4)`() =
        runTest(dispatcher) {
            val viewModel = loaded(MockScenario.CONFLICT_GIVEN)

            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            val dialog = viewModel.dialog() as TodayDialog.AlreadyRecorded
            assertEquals("이미 누나가 기록했어요", dialog.title)
            assertEquals("콩이 심장약 0.5정을 오후 8:10에 먹였다고 남겼어요. 두 번 먹이지 않게 확인해 주세요.", dialog.message)
            assertEquals("누나", (viewModel.row(MockData.ID.DOSE_HEART_PM).state as DoseRowState.Done).memberName)
            assertEquals(
                TodayToast.Dismiss,
                viewModel.state.value.toast
                    ?.toast,
            )
        }

    @Test
    fun `누나가 먼저 건너뛰었으면 건너뜀 안내를 보인다 (#24 AC-1, DOSE-4)`() =
        runTest(dispatcher) {
            val viewModel = loaded(MockScenario.CONFLICT_SKIPPED)
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)

            viewModel.onAction(TodayAction.ConfirmSkip)
            testScheduler.runCurrent()

            val dialog = viewModel.dialog() as TodayDialog.AlreadyRecorded
            assertEquals("이미 누나가 건너뛰었어요", dialog.title)
            assertEquals("먹였다면 누나에게 건너뛰기를 취소해 달라고 해 주세요.", dialog.message)
        }

    @Test
    fun `밤 12시가 지난 뒤에 누르면 요청 없이 안내한다 (#24 AC-1, DOSE-14)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            clock.now = at(23, 59).plusSeconds(120)

            viewModel.onAction(TodayAction.ConfirmSkip)

            assertEquals(TodayDialog.TimePassed, viewModel.dialog())
        }

    @Test
    fun `가족을 바꾸면 시트와 다이얼로그가 닫힌다 (#24 AC-1, FAM-3)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()
            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))
            viewModel.onAction(TodayAction.RequestCancel)
            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_EAR_DROP))
            assertNotNull(viewModel.state.value.dialog)
            assertNotNull(viewModel.state.value.sheet)

            viewModel.onAction(TodayAction.Open(studio))

            assertNull(viewModel.state.value.sheet)
            assertNull(viewModel.state.value.dialog)
        }

    @Test
    fun `건너뛰기가 실패하면 되돌리고 다시 시도는 같은 사유를 보낸다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            scripted.skipError = ApiError.Server
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            viewModel.onAction(TodayAction.ChangeSkipReason("약이 떨어졌어요"))

            viewModel.onAction(TodayAction.ConfirmSkip)
            assertTrue(viewModel.row(MockData.ID.DOSE_HEART_PM).state is DoseRowState.Skip)
            testScheduler.runCurrent()

            assertEquals(DoseRowState.Due, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
            val toast =
                viewModel.state.value.toast
                    ?.toast as TodayToast.Failed
            viewModel.onAction(TodayAction.RetryRecord(toast.retry))
            testScheduler.runCurrent()
            assertEquals(listOf<String?>("약이 떨어졌어요", "약이 떨어졌어요"), scripted.skippedReasons)
        }

    @Test
    fun `빈 사유는 보내지 않고 200자까지 건너뛸 수 있다 (#24 AC-1, DOSE-15)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
            viewModel.onAction(TodayAction.ChangeSkipReason("가".repeat(199)))
            assertTrue(viewModel.state.value.canConfirmSkip)
            viewModel.onAction(TodayAction.ChangeSkipReason("가".repeat(200)))
            assertTrue(viewModel.state.value.canConfirmSkip)
            viewModel.onAction(TodayAction.ChangeSkipReason("   "))

            viewModel.onAction(TodayAction.ConfirmSkip)
            testScheduler.runCurrent()

            assertEquals(listOf<String?>(null), scripted.skippedReasons)
        }

    @Test
    fun `밤 12시 직전에는 보내고 정각과 직후에는 보내지 않는다 (#24 AC-1, DOSE-14)`() =
        runTest(dispatcher) {
            val midnight = at(23, 59).plusSeconds(60)
            listOf(-1L to 1, 0L to 0, 1L to 0).forEach { (offset, sent) ->
                clock.now = MockData.designTime
                val (viewModel, scripted) = scripted()
                viewModel.openSkip(MockData.ID.DOSE_HEART_PM)
                clock.now = midnight.plusSeconds(offset)

                viewModel.onAction(TodayAction.ConfirmSkip)
                testScheduler.runCurrent()

                assertEquals(sent, scripted.skippedReasons.size)
                assertEquals(sent == 0, viewModel.dialog() == TodayDialog.TimePassed)
            }
        }

    @Test
    fun `기록 전 줄의 시트는 기록할 수 있는 시각을 알린다 (#24 AC-1, DOSE-12)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_KIDNEY))

            assertEquals(
                DoseSheetContent.Body.Actions(
                    DoseSheetContent.Give.From("오후 9:00부터 기록할 수 있어요"),
                    canSkip = true,
                    canNudge = false,
                ),
                viewModel.sheetBody(),
            )
        }

    @Test
    fun `시트의 먹였어요는 시트를 닫고 기록한다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))

            viewModel.onAction(TodayAction.GiveFromSheet)

            assertNull(viewModel.state.value.sheet)
            assertTrue(viewModel.row(MockData.ID.DOSE_HEART_PM).state is DoseRowState.Done)
        }

    @Test
    fun `먹임 취소 확인은 놓침 시각 앞뒤로 다르다 (#24 AC-1, DOSE-8)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.Give(MockData.ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))
            val record = viewModel.sheetBody() as DoseSheetContent.Body.Record
            assertEquals("태풍 (나)", record.recorderName)
            assertEquals("오후 8:10", record.timeText)
            viewModel.onAction(TodayAction.RequestCancel)
            assertEquals("기록을 취소할까요?", (viewModel.dialog() as TodayDialog.Cancel).title)
            viewModel.onAction(TodayAction.CloseDialog)
            assertTrue(viewModel.row(MockData.ID.DOSE_HEART_PM).state is DoseRowState.Done)

            clock.now = at(21, 1)
            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))
            viewModel.onAction(TodayAction.RequestCancel)
            val dialog = viewModel.dialog() as TodayDialog.Cancel
            assertEquals("취소하면 놓침이 돼요", dialog.title)
            viewModel.onAction(TodayAction.ConfirmCancel(dialog.doseId))
            testScheduler.runCurrent()

            assertEquals(DoseRowState.Miss, viewModel.row(MockData.ID.DOSE_HEART_PM).state)
            assertEquals(
                TodayToast.Canceled,
                viewModel.state.value.toast
                    ?.toast,
            )
        }

    @Test
    fun `그사이 바뀜은 다이얼로그로 알린다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            scripted.skipError = ApiError.Conflict(ApiConflict.Stale)
            viewModel.openSkip(MockData.ID.DOSE_HEART_PM)

            viewModel.onAction(TodayAction.ConfirmSkip)
            testScheduler.runCurrent()

            assertEquals(TodayDialog.Stale, viewModel.dialog())
        }

    @Test
    fun `다시 불러온 복용에 기록이 생겼으면 시트를 닫는다 (#24 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.RowTapped(MockData.ID.DOSE_HEART_PM))
            api.simulateRecord(MockData.ID.DOSE_HEART_PM, MockData.ID.SISTER, DoseRecordKind.GIVEN)

            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
        }

    @Test
    fun `동시 기록 다이얼로그만 흔들린다 (#24 AC-1, M4)`() {
        val labels = DialogLabels("확인", "그만두기", "", "", "", "", "", "", "", "")
        val conflict = TodayDialog.AlreadyRecorded(null, "", "").content(labels) {}

        assertTrue(conflict.shakes && conflict.isProminent)
        listOf(TodayDialog.TimePassed, TodayDialog.Stale, TodayDialog.Cancel("", "", "", "")).forEach {
            assertFalse(it.content(labels) {}.shakes)
        }
    }

    private companion object {
        const val FIFTY_MINUTES_MS = 50L * 60 * 1000
    }

    @Test
    fun `당겨서 새로고침이 성공하면 1초 동안 알리고 돌아온다 (#40 AC-2)`() =
        runTest(dispatcher) {
            val (viewModel, _) = scripted()

            viewModel.onAction(TodayAction.Refresh)
            testScheduler.runCurrent()
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)

            testScheduler.advanceTimeBy(999)
            testScheduler.runCurrent()
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
        }

    @Test
    fun `새로고침 중에 다른 불러오기가 성공해도 새로 불러왔다고 알린다 (#40 AC-2)`() =
        runTest(dispatcher) {
            val (viewModel, scripted) = scripted()
            val gate = CompletableDeferred<Unit>()
            scripted.readGate = gate
            viewModel.onAction(TodayAction.Refresh)
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()
            gate.complete(Unit)
            testScheduler.runCurrent()

            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
        }

    @Test
    fun `화면을 떠나면 새로고침 표시를 거둔다 (#40 AC-2)`() =
        runTest(dispatcher) {
            val (viewModel, _) = scripted()
            viewModel.onAction(TodayAction.Refresh)
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.Stop)

            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
        }

    @Test
    fun `당겨서 새로고침이 실패하면 보던 목록을 두고 바로 돌아온다 (#40 AC-3)`() =
        runTest(dispatcher) {
            val (viewModel, api) = scripted()
            api.readError = IOException()

            viewModel.onAction(TodayAction.Refresh)
            testScheduler.runCurrent()

            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
            assertEquals(TodayPhase.LOADED, viewModel.state.value.phase)
        }

    private fun push(
        kind: PushPayload.Kind,
        doseId: String? = null,
        time: Instant? = null,
    ) = PushPayload(kind, MockData.ID.FAMILY, time, doseId)

    @Test
    fun `잔소리를 누르면 그 복용의 메뉴를 연다 (#43 AC-6, NOTI-18)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.OpenPush(push(PushPayload.Kind.NUDGE, MockData.ID.DOSE_HEART_PM)))
            testScheduler.runCurrent()

            assertNotNull(viewModel.state.value.sheet)
        }

    @Test
    fun `이미 처리한 복용이면 메뉴 대신 기록한 사람을 알린다 (#43 AC-7)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.OpenPush(push(PushPayload.Kind.DOSE_DUE, MockData.ID.DOSE_HEART_AM)))
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
            assertTrue(
                viewModel.state.value.toast
                    ?.toast is TodayToast.AlreadyRecorded,
            )
        }

    @Test
    fun `복용이 여러 개이거나 놓침이면 그 시각으로 스크롤한다 (#43 AC-5)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.OpenPush(push(PushPayload.Kind.DOSE_MISSED, time = at(13, 0))))
            testScheduler.runCurrent()

            assertEquals(at(13, 0), viewModel.state.value.scrollTarget)
            viewModel.onAction(TodayAction.Scrolled)
            assertNull(viewModel.state.value.scrollTarget)
        }

    @Test
    fun `먹임 알림은 복용과 시각이 있어도 오늘 화면만 연다 (#43 AC-8)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.OpenPush(push(PushPayload.Kind.DOSE_GIVEN, MockData.ID.DOSE_HEART_PM, at(20, 0))))
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
            assertNull(viewModel.state.value.toast)
            assertNull(viewModel.state.value.scrollTarget)
        }

    @Test
    fun `로그인이 만료돼 못 읽으면 누른 푸시를 남겨 다시 읽은 뒤에 연다 (#43 AC-10)`() =
        runTest(dispatcher) {
            val (viewModel, api) = scripted()
            api.readError = ApiError.Unauthorized

            viewModel.onAction(TodayAction.OpenPush(push(PushPayload.Kind.NUDGE, MockData.ID.DOSE_HEART_PM)))
            testScheduler.runCurrent()
            assertNull(viewModel.state.value.sheet)

            api.readError = null
            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()

            assertNotNull(viewModel.state.value.sheet)
        }
}
