package app.yakmeogeotgae.feature.today

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.data.api.NudgeWait
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.Family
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
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** 잔소리 시트(C2). iOS `TodayNudgeTests`와 같은 사례다(#30). 대기가 있으면 카운트다운이 끝나지 않으므로 `runCurrent`만 쓴다. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TodayNudgeTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())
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

    private val clock = TestClock(MockData.designTime)

    private class NudgeApi(
        val base: MockApiClient,
    ) : ApiClient by base {
        val sent = mutableListOf<Triple<String, List<String>, String>>()
        var error: Exception? = null
        var waitsError: Exception? = null
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun nudgeWaits(familyId: String): List<NudgeWait> {
            waitsError?.let { throw it }
            return base.nudgeWaits(familyId)
        }

        override suspend fun nudge(
            doseId: String,
            recipientIds: List<String>,
            message: String,
        ) {
            sent += Triple(doseId, recipientIds, message)
            gate?.await()
            error?.let { throw it }
            base.nudge(doseId, recipientIds, message)
        }
    }

    private lateinit var api: NudgeApi

    private fun TestScope.loaded(scenario: MockScenario = MockScenario.DESIGN): TodayViewModel {
        api = NudgeApi(MockApiClient(clock, scenario = scenario))
        val viewModel = TodayViewModel(TodayRepository(api), clock, text)
        viewModel.onAction(TodayAction.Open(family))
        viewModel.onAction(TodayAction.RetryLoad)
        testScheduler.runCurrent()
        return viewModel
    }

    private fun TestScope.opened(scenario: MockScenario = MockScenario.DESIGN): TodayViewModel {
        val viewModel = loaded(scenario)
        viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_HEART_PM))
        testScheduler.runCurrent()
        return viewModel
    }

    private fun TodayViewModel.nudge() = state.value.nudge!!

    private fun TodayViewModel.isNudgeSheet() = state.value.sheet?.body is DoseSheetContent.Body.Nudge

    private fun TodayViewModel.dialog() = state.value.dialog?.kind

    private fun TodayViewModel.send(flies: Boolean = false) = onAction(TodayAction.ConfirmNudge(flies))

    @Test
    fun `시트는 나를 뺀 구성원이 모두 선택되고 첫 문구가 골라져 있다 (#30 AC-1, NOTI-4)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            val nudge = viewModel.nudge()

            assertEquals(
                DoseSheetContent.Body.Nudge("콩이 심장약 0.5정 · 오후 8:00"),
                viewModel.state.value.sheet
                    ?.body,
            )
            assertEquals(listOf(ID.SISTER, ID.MOM, ID.DAD), nudge.recipients.map { it.id })
            assertTrue(nudge.recipients.all { it.isSelected })
            assertEquals(listOf("약 먹일 시간이에요", "콩이 약 챙겨 주세요", "먹였으면 기록해 주세요"), nudge.messages)
            assertEquals(0, nudge.selectedMessage)
            assertEquals(3, nudge.sendCount)
            assertTrue(nudge.canSend)
            assertNull(nudge.banner)
        }

    @Test
    fun `예정 시각 전이거나 처리한 복용은 시트를 열지 않는다 (#30 AC-1, NOTI-4)`() =
        runTest(dispatcher) {
            val viewModel = loaded()

            viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_KIDNEY))
            assertNull(viewModel.state.value.sheet)
            viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_HEART_AM))
            assertNull(viewModel.state.value.sheet)
        }

    @Test
    fun `복용 시트의 잔소리하기가 잔소리 시트를 연다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            viewModel.onAction(TodayAction.RowTapped(ID.DOSE_HEART_PM))

            viewModel.onAction(TodayAction.OpenNudgeFromSheet)
            testScheduler.runCurrent()

            assertTrue(viewModel.isNudgeSheet())
        }

    @Test
    fun `대기 중인 사람은 고를 수 없고 시간이 지나면 풀린다 (#30 AC-1, NOTI-16)`() =
        runTest(dispatcher) {
            val viewModel = opened(MockScenario.NUDGE_WAITING)

            val dad = viewModel.nudge().recipients.first { it.id == ID.DAD }
            assertEquals(6, dad.waitMinutes)
            assertFalse(dad.isSelected)
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.DAD))
            assertEquals(2, viewModel.nudge().sendCount)

            clock.now = clock.now.plusSeconds(301)
            testScheduler.advanceTimeBy(60_001)
            assertEquals(
                1,
                viewModel
                    .nudge()
                    .recipients
                    .first { it.id == ID.DAD }
                    .waitMinutes,
            )

            clock.now = clock.now.plusSeconds(59)
            testScheduler.advanceTimeBy(60_000)
            val after = viewModel.nudge().recipients.first { it.id == ID.DAD }
            assertNull(after.waitMinutes)
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.DAD))
            assertEquals(3, viewModel.nudge().sendCount)
            viewModel.onAction(TodayAction.CloseSheet)
        }

    @Test
    fun `모두 대기 중이면 안내를 보이고 보내기가 꺼진다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded()
            api.base.nudge(ID.DOSE_HEART_PM, listOf(ID.SISTER, ID.MOM, ID.DAD), "약 주세요")

            viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            val nudge = viewModel.nudge()
            assertFalse(nudge.canSend)
            assertEquals(
                "고른 사람이 모두 10분 안에 이미 잔소리를 받았어요. 누나는 10분 뒤에 보낼 수 있어요. " +
                    "엄마는 10분 뒤에 보낼 수 있어요. 아빠는 10분 뒤에 보낼 수 있어요.",
                nudge.banner,
            )
            viewModel.onAction(TodayAction.CloseSheet)
        }

    @Test
    fun `아무도 고르지 않으면 보내지 않고 문구는 하나만 고른다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            listOf(ID.SISTER, ID.MOM, ID.DAD).forEach { viewModel.onAction(TodayAction.ToggleNudgeRecipient(it)) }
            viewModel.onAction(TodayAction.SelectNudgeMessage(2))

            viewModel.send()
            testScheduler.runCurrent()

            assertFalse(viewModel.nudge().canSend)
            assertEquals(2, viewModel.nudge().selectedMessage)
            assertTrue(api.sent.isEmpty())
        }

    @Test
    fun `보내면 비행기 뒤에 시트를 닫고 토스트를 띄운다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.DAD))

            viewModel.send(flies = true)
            testScheduler.runCurrent()

            assertTrue(viewModel.nudge().isSent)
            assertNotNull(viewModel.state.value.nudgeSent)
            assertTrue(viewModel.isNudgeSheet())
            testScheduler.advanceTimeBy(401)
            assertNull(viewModel.state.value.sheet)
            assertEquals(
                TodayToast.Nudged("누나, 엄마에게 잔소리를 보냈어요"),
                viewModel.state.value.toast
                    ?.toast,
            )
            assertEquals(Triple(ID.DOSE_HEART_PM, listOf(ID.SISTER, ID.MOM), "약 먹일 시간이에요"), api.sent.single())
        }

    @Test
    fun `보내는 중에 다시 눌러도 요청은 하나다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.gate = CompletableDeferred()

            viewModel.send()
            viewModel.send()
            testScheduler.runCurrent()
            assertFalse(viewModel.nudge().canSend)
            api.gate?.complete(Unit)
            testScheduler.runCurrent()

            assertEquals(1, api.sent.size)
        }

    @Test
    fun `429면 시트가 남고 대기인 사람의 선택이 풀린다 (#30 AC-1, NOTI-16)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.error = ApiError.NudgeCooldown(listOf(NudgeWait(ID.MOM, 420)))

            viewModel.send()
            testScheduler.runCurrent()

            assertTrue(viewModel.isNudgeSheet())
            assertEquals("엄마는 7분 뒤에 보낼 수 있어요.", viewModel.nudge().banner)
            assertEquals(2, viewModel.nudge().sendCount)
            viewModel.onAction(TodayAction.CloseSheet)
        }

    @Test
    fun `보내는 중에 닫은 시트는 429면 다시 연다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.gate = CompletableDeferred()
            api.error = ApiError.NudgeCooldown(listOf(NudgeWait(ID.MOM, 420)))
            viewModel.send()
            testScheduler.runCurrent()

            viewModel.onAction(TodayAction.CloseSheet)
            api.gate?.complete(Unit)
            testScheduler.runCurrent()

            assertTrue(viewModel.isNudgeSheet())
            viewModel.onAction(TodayAction.CloseSheet)
        }

    @Test
    fun `그사이 다른 사람이 기록했으면 닫고 누가 기록했는지 알린다 (#30 AC-1, NOTI-4)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.base.simulateRecord(ID.DOSE_HEART_PM, by = ID.SISTER, kind = DoseRecordKind.GIVEN)

            viewModel.send()
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
            val dialog = viewModel.dialog() as TodayDialog.AlreadyRecorded
            assertEquals("이미 누나가 기록했어요", dialog.title)
        }

    @Test
    fun `오프라인이면 고른 것을 두고, 그사이 바꿔도 다시 시도는 처음 요청을 보낸다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.DAD))
            viewModel.onAction(TodayAction.SelectNudgeMessage(1))
            api.error = IOException()

            viewModel.send()
            testScheduler.runCurrent()

            assertEquals(TodayDialog.NudgeFailed, viewModel.dialog())
            assertTrue(viewModel.isNudgeSheet())
            assertEquals(2, viewModel.nudge().sendCount)
            assertTrue(viewModel.nudge().canSend)

            api.error = null
            viewModel.onAction(TodayAction.CloseDialog)
            viewModel.onAction(TodayAction.CloseSheet)
            viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_EAR_DROP))
            testScheduler.runCurrent()
            viewModel.onAction(TodayAction.SelectNudgeMessage(2))
            viewModel.onAction(TodayAction.RetryNudge)
            testScheduler.runCurrent()

            assertEquals(2, api.sent.size)
            assertEquals(api.sent[0], api.sent[1])
        }

    @Test
    fun `5xx도 저장 실패 다이얼로그다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.error = ApiError.Server

            viewModel.send()
            testScheduler.runCurrent()

            assertEquals(TodayDialog.NudgeFailed, viewModel.dialog())
        }

    @Test
    fun `404면 시트를 닫고 다시 불러온다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.error = ApiError.NotFound
            api.base.simulateRecord(ID.DOSE_EAR_DROP, by = ID.MOM, kind = DoseRecordKind.GIVEN)

            viewModel.send()
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
            assertNull(viewModel.dialog())
            assertEquals(
                "오늘 4/6",
                viewModel.state.value.content
                    ?.header
                    ?.countText,
            )
        }

    @Test
    fun `고른 사람이 모두 대기라서 429면 앞 문장이 붙는다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.SISTER))
            viewModel.onAction(TodayAction.ToggleNudgeRecipient(ID.DAD))
            api.error = ApiError.NudgeCooldown(listOf(NudgeWait(ID.MOM, 420)))

            viewModel.send()
            testScheduler.runCurrent()

            assertEquals(
                "고른 사람이 모두 10분 안에 이미 잔소리를 받았어요. 엄마는 7분 뒤에 보낼 수 있어요.",
                viewModel.nudge().banner,
            )
            viewModel.onAction(TodayAction.CloseSheet)
        }

    @Test
    fun `다시 불러온 복용에 기록이 있으면 시트를 닫는다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            api.base.simulateRecord(ID.DOSE_HEART_PM, by = ID.SISTER, kind = DoseRecordKind.GIVEN)

            viewModel.onAction(TodayAction.RetryLoad)
            testScheduler.runCurrent()

            assertNull(viewModel.state.value.sheet)
        }

    @Test
    fun `밤 12시가 지난 뒤에 보내면 요청 없이 안내한다 (#30 AC-1, DOSE-14)`() =
        runTest(dispatcher) {
            val viewModel = opened()
            clock.now = FamilyCalendar.instant(FamilyCalendar.date(MockData.designTime).plusDays(1), LocalTime.MIDNIGHT)

            viewModel.send()
            testScheduler.runCurrent()

            assertEquals(TodayDialog.TimePassed, viewModel.dialog())
            assertNull(viewModel.state.value.sheet)
            assertTrue(api.sent.isEmpty())
        }

    @Test
    fun `대기 시간을 읽지 못하면 대기 줄 없이 보인다 (#30 AC-1)`() =
        runTest(dispatcher) {
            val viewModel = loaded(MockScenario.NUDGE_WAITING)
            api.waitsError = ApiError.Server

            viewModel.onAction(TodayAction.OpenNudge(ID.DOSE_HEART_PM))
            testScheduler.runCurrent()

            assertEquals(3, viewModel.nudge().sendCount)
            assertNull(viewModel.dialog())
        }
}
