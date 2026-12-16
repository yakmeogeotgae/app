package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyNavRequest
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyRoute
import app.yakmeogeotgae.flow.FamilyToast
import app.yakmeogeotgae.flow.JoinRejection
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class JoinViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val start: Instant = Instant.parse("2026-12-04T11:10:00Z")
    private val clock by lazy { SchedulerClock(main.dispatcher.scheduler, start) }
    private val api by lazy { CountingApi(MockApiClient(clock = clock)) }
    private val store = InMemoryLastFamilyStore()
    private val flow = AppFlow().apply { go(LaunchDestination.FAMILY_START) }
    private val gate by lazy { FamilyRequestGate(CoroutineScope(main.dispatcher)) }
    private val repository by lazy { FamilyRepository(api, store) }

    private fun codeViewModel() = JoinCodeViewModel(repository, flow, gate, clock, LaunchOptionsStore())

    private fun confirmViewModel(code: String = MockData.Code.PARENTS) =
        JoinConfirmViewModel(
            FamilyRoute.JoinConfirm.of(InviteCheck(MockData.ID.PARENTS, "본가", joined = false), code),
            repository,
            flow,
            gate,
        )

    private suspend fun TestScope.enterWrongCode(
        viewModel: JoinCodeViewModel,
        times: Int,
    ) {
        repeat(times) {
            viewModel.onAction(JoinCodeAction.Submit("ZZZZZZ"))
            runCurrent()
        }
    }

    // 초대 코드 (B2)

    @Test
    fun `처음 열면 칸이 비고 오류와 잠금이 없다 (#20 AC-18)`() =
        runTest(main.dispatcher) {
            val state = codeViewModel().state.value

            assertEquals("", state.code)
            assertNull(state.error)
            assertFalse(state.isLocked)
        }

    @Test
    fun `6자리가 아니면 확인하지 않는다 (#20 AC-20)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.Submit("KG4A2"))
            advanceUntilIdle()

            assertEquals(0, api.checks)
        }

    @Test
    fun `6자리를 넣으면 한 번 확인하고 참여하지 않은 가족이면 참여 확인으로 간다 (#20 AC-20, AC-24)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = codeViewModel()
            viewModel.onAction(JoinCodeAction.ChangeCode("KG4A2P"))

            viewModel.onAction(JoinCodeAction.Submit("KG4A2P"))
            runCurrent()
            viewModel.onAction(JoinCodeAction.Submit("KG4A2P"))
            api.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, api.checks)
            assertEquals(
                FamilyNavRequest.ShowJoinConfirm(FamilyRoute.JoinConfirm(MockData.ID.PARENTS, "본가", false, "KG4A2P")),
                flow.familyNavRequests.first(),
            )
            assertEquals("", viewModel.state.value.code)
        }

    @Test
    fun `없는 코드면 칸을 비우고 오류를 보여 주고 다시 입력하면 오류가 사라진다 (#20 AC-21)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.Submit("ZZZZZZ"))
            advanceUntilIdle()
            assertEquals(JoinRejection.InvalidCode, viewModel.state.value.error)
            assertEquals("", viewModel.state.value.code)

            viewModel.onAction(JoinCodeAction.ChangeCode("K"))
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun `차단된 가족이면 차단 오류다 (#20 AC-22)`() =
        runTest(main.dispatcher) {
            api.mock.simulateRemoval(MockData.ID.FAMILY)
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.Submit(MockData.Code.KONGINE))
            advanceUntilIdle()

            assertEquals(JoinRejection.Banned, viewModel.state.value.error)
        }

    @Test
    fun `이미 참여한 가족이면 다이얼로그이고 확인하면 그 가족을 저장하고 오늘 화면으로 간다 (#20 AC-23)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.Submit("k7q2mx"))
            advanceUntilIdle()
            assertEquals(
                MockData.ID.FAMILY,
                viewModel.state.value.alreadyJoined
                    ?.id,
            )

            viewModel.onAction(JoinCodeAction.ConfirmAlreadyJoined)
            advanceUntilIdle()

            assertNull(viewModel.state.value.alreadyJoined)
            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertEquals(MockData.ID.FAMILY, flow.currentFamily.value?.id)
            assertEquals(MockData.ID.FAMILY, store.load())
        }

    @Test
    fun `5번 틀리면 잠그고 남은 시간이 1초마다 줄고 풀리는 시각에 풀린다 (#20 AC-25)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            enterWrongCode(viewModel, times = 5)
            runCurrent()
            assertTrue(viewModel.state.value.isLocked)
            assertEquals(600L, viewModel.state.value.remainingSeconds)
            assertEquals("", viewModel.state.value.code)

            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(599L, viewModel.state.value.remainingSeconds)

            // 잠긴 동안은 확인하지 않는다
            viewModel.onAction(JoinCodeAction.Submit(MockData.Code.PARENTS))
            runCurrent()
            assertEquals(5, api.checks)

            advanceTimeBy(598_000)
            runCurrent()
            assertTrue(viewModel.state.value.isLocked)
            assertEquals(1L, viewModel.state.value.remainingSeconds)

            advanceTimeBy(1_000)
            runCurrent()
            assertFalse(viewModel.state.value.isLocked)
            assertNull(viewModel.state.value.error)
            assertEquals("", viewModel.state.value.code)
        }

    @Test
    fun `확인이 5xx면 저장 실패 다이얼로그이고 다시 시도는 같은 코드로 확인한다 (#20 AC-26)`() =
        runTest(main.dispatcher) {
            api.mock.simulateFailure(ApiError.Server)
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.Submit("KG4A2P"))
            advanceUntilIdle()
            assertTrue(viewModel.state.value.showsSaveFailure)

            api.mock.simulateFailure(null)
            viewModel.onAction(JoinCodeAction.Retry)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsSaveFailure)
            assertEquals(listOf("KG4A2P", "KG4A2P"), api.checkedCodes)
        }

    @Test
    fun `참여 확인에서 거절돼 돌아오면 칸을 비우고 거절을 보여 준다 (#20 AC-30)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()
            viewModel.onAction(JoinCodeAction.ChangeCode("KG4A"))
            runCurrent()

            flow.rejectJoin(JoinRejection.Banned)
            runCurrent()
            // 경로에서 다시 보일 때 가져온다. 그 전에는 바꾸지 않는다(칸이 흔들리게)
            assertNull(viewModel.state.value.error)
            viewModel.onAction(JoinCodeAction.Appear)

            assertEquals(JoinRejection.Banned, viewModel.state.value.error)
            assertEquals("", viewModel.state.value.code)
            assertNull(flow.pendingJoinRejection.value)
        }

    // 참여 확인 (B5)

    @Test
    fun `참여 확인은 가족 이름과 코드를 보여 준다 (#20 AC-27)`() =
        runTest(main.dispatcher) {
            val state = confirmViewModel().state.value

            assertEquals("본가", state.familyName)
            assertEquals("KG4A2P", state.code)
            assertTrue(state.canJoin)
        }

    @Test
    fun `참여하기는 한 번만 보내고 그 가족의 오늘 화면으로 가며 참여 토스트를 남긴다 (#20 AC-28)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = confirmViewModel()

            viewModel.onAction(JoinConfirmAction.Join)
            runCurrent()
            viewModel.onAction(JoinConfirmAction.Join)
            confirmViewModel().onAction(JoinConfirmAction.Join)
            api.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, api.joins)
            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertEquals(MockData.ID.PARENTS, flow.currentFamily.value?.id)
            assertEquals(MockData.ID.PARENTS, store.load())
            assertEquals(FamilyToast.Joined("본가"), flow.consumeToast())
        }

    @Test
    fun `참여가 404로 거절되면 초대 코드 화면으로 돌아가 보여 준다 (#20 AC-30)`() =
        runTest(main.dispatcher) {
            val viewModel = confirmViewModel(code = "ZZZZZZ")

            viewModel.onAction(JoinConfirmAction.Join)
            advanceUntilIdle()

            assertEquals(JoinRejection.InvalidCode, flow.pendingJoinRejection.value)
            assertEquals(FamilyNavRequest.BackToJoinCode, flow.familyNavRequests.first())
        }

    @Test
    fun `참여가 429로 거절되면 잠금을 보여 준다 (#20 AC-30, AC-25)`() =
        runTest(main.dispatcher) {
            val code = codeViewModel()
            enterWrongCode(code, times = 4)
            runCurrent()

            confirmViewModel(code = "ZZZZZZ").onAction(JoinConfirmAction.Join)
            runCurrent()
            code.onAction(JoinCodeAction.Appear)

            assertEquals(JoinRejection.Limited(start.plusSeconds(600)), code.state.value.error)
            assertTrue(code.state.value.isLocked)
        }

    @Test
    fun `참여가 5xx면 저장 실패 다이얼로그다 (#20 AC-30)`() =
        runTest(main.dispatcher) {
            api.mock.simulateFailure(ApiError.Server)
            val viewModel = confirmViewModel()

            viewModel.onAction(JoinConfirmAction.Join)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.showsSaveFailure)
            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        }

    @Test
    fun `틀린 코드는 0,6초 보인 뒤 비운다 (#40 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.ChangeCode("ZZZZZZ"))
            viewModel.onAction(JoinCodeAction.Submit("ZZZZZZ"))
            runCurrent()
            assertEquals(JoinRejection.InvalidCode, viewModel.state.value.error)
            assertEquals("ZZZZZZ", viewModel.state.value.code)

            advanceTimeBy(599)
            runCurrent()
            assertEquals("ZZZZZZ", viewModel.state.value.code)
            advanceTimeBy(1)
            runCurrent()
            assertEquals("", viewModel.state.value.code)
            assertEquals(JoinRejection.InvalidCode, viewModel.state.value.error)
        }

    @Test
    fun `차단된 코드도 0,6초 보인 뒤 비운다 (#40 AC-8)`() =
        runTest(main.dispatcher) {
            api.mock.simulateRemoval(MockData.ID.FAMILY)
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.ChangeCode(MockData.Code.KONGINE))
            viewModel.onAction(JoinCodeAction.Submit(MockData.Code.KONGINE))
            runCurrent()
            assertEquals(MockData.Code.KONGINE, viewModel.state.value.code)

            advanceTimeBy(600)
            runCurrent()
            assertEquals("", viewModel.state.value.code)
        }

    @Test
    fun `0,6초 전에 글자를 고치면 비우지 않는다 (#40 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = codeViewModel()

            viewModel.onAction(JoinCodeAction.ChangeCode("ZZZZZZ"))
            viewModel.onAction(JoinCodeAction.Submit("ZZZZZZ"))
            runCurrent()
            viewModel.onAction(JoinCodeAction.ChangeCode("ZZZZZ"))
            advanceTimeBy(600)
            runCurrent()

            assertEquals("ZZZZZ", viewModel.state.value.code)
            assertNull(viewModel.state.value.error)
        }
}
