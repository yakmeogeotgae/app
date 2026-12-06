package app.yakmeogeotgae.feature.family

import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyNameViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val api = CountingApi(MockApiClient())
    private val store = InMemoryLastFamilyStore()
    private val flow = AppFlow().apply { go(LaunchDestination.FAMILY_START) }
    private val gate by lazy { FamilyRequestGate(CoroutineScope(main.dispatcher)) }

    private fun viewModel(api: CountingApi = this.api) = FamilyNameViewModel(FamilyRepository(api, store), flow, gate, LaunchOptionsStore())

    @Test
    fun `처음 열면 칸이 비고 오류가 없고 가족 만들기가 꺼져 있다 (#20 AC-3)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("", state.name.text)
            assertEquals(0, state.name.count)
            assertEquals(30, state.name.maxLength)
            assertNull(state.name.visibleError)
            assertFalse(state.canSubmit)
            assertEquals(listOf("콩이네", "우리 가족", "본가"), FamilyNameViewModel.SUGGESTIONS)
        }

    @Test
    fun `추천 칩을 누르면 칸에 그 글자가 들어가고 만들 수 있다 (#20 AC-4)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(FamilyNameAction.Choose("우리 가족"))
            runCurrent()

            assertEquals("우리 가족", viewModel.state.value.name.text)
            assertTrue(viewModel.state.value.canSubmit)
        }

    @Test
    fun `규칙 밖의 문자는 입력을 멈추고 0점4초 뒤에 오류다 (#20 AC-5)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(FamilyNameAction.ChangeName("우리집!"))
            advanceTimeBy(399)
            runCurrent()
            assertNull(viewModel.state.value.name.visibleError)
            advanceTimeBy(1)
            runCurrent()

            assertEquals(NicknameError.INVALID_CHARACTERS, viewModel.state.value.name.visibleError)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `30자는 받고 31자는 0점4초 뒤에 글자 수 오류다 (#20 AC-6)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(FamilyNameAction.ChangeName("가".repeat(30)))
            advanceUntilIdle()
            assertNull(viewModel.state.value.name.visibleError)
            assertTrue(viewModel.state.value.canSubmit)

            viewModel.onAction(FamilyNameAction.ChangeName("가".repeat(31)))
            advanceUntilIdle()
            assertEquals(31, viewModel.state.value.name.count)
            assertEquals(NicknameError.TOO_LONG, viewModel.state.value.name.visibleError)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `공백만 있으면 오류 없이 버튼만 꺼진다 (#20 AC-7)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(FamilyNameAction.ChangeName("   "))
            advanceUntilIdle()

            assertNull(viewModel.state.value.name.visibleError)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `가족 만들기를 누르면 줄인 이름으로 만들고 지금 가족으로 저장하고 반려동물 등록으로 간다 (#20 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(FamilyNameAction.ChangeName("  우리   집 "))

            viewModel.onAction(FamilyNameAction.Submit)
            advanceUntilIdle()

            assertEquals(listOf("우리 집"), api.createdNames)
            val created = flow.petSetupFamily.value
            assertEquals("우리 집", created?.name)
            assertEquals(created?.id, store.load())
        }

    @Test
    fun `요청이 끝나기 전에 다시 누르거나 새 화면에서 눌러도 한 번만 보낸다 (#20 AC-9)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val first = viewModel()
            first.onAction(FamilyNameAction.ChangeName("우리 집"))
            first.onAction(FamilyNameAction.Submit)
            runCurrent()
            first.onAction(FamilyNameAction.Submit)
            val second = viewModel()
            second.onAction(FamilyNameAction.ChangeName("우리 집"))
            runCurrent()
            assertFalse(second.state.value.canSubmit)
            second.onAction(FamilyNameAction.Submit)
            runCurrent()

            assertEquals(1, api.creates)
            api.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, api.creates)
        }

    @Test
    fun `화면을 떠나도 만들기는 끝나고 반려동물 등록으로 간다 (spec #18 AI가 정한 것)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = viewModel()
            viewModel.onAction(FamilyNameAction.ChangeName("우리 집"))
            viewModel.onAction(FamilyNameAction.Submit)
            runCurrent()

            viewModel.viewModelScope.cancel()
            api.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals("우리 집", flow.petSetupFamily.value?.name)
        }

    @Test
    fun `만들기가 실패하면 저장 실패 다이얼로그이고 다시 시도는 같은 이름으로 보낸다 (#20 AC-10)`() =
        runTest(main.dispatcher) {
            api.mock.simulateFailure(ApiError.Server)
            val viewModel = viewModel()
            viewModel.onAction(FamilyNameAction.ChangeName("우리 집"))

            viewModel.onAction(FamilyNameAction.Submit)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.showsSaveFailure)
            assertEquals("우리 집", viewModel.state.value.name.text)
            assertNull(flow.petSetupFamily.value)

            api.mock.simulateFailure(null)
            viewModel.onAction(FamilyNameAction.Retry)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsSaveFailure)
            assertEquals(listOf("우리 집", "우리 집"), api.createdNames)
            assertEquals("우리 집", flow.petSetupFamily.value?.name)
        }
}
