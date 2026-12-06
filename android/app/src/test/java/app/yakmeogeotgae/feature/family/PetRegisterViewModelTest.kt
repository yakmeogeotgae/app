package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyTabNavRequest
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
class PetRegisterViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val api = CountingApi(MockApiClient())
    private val kongine = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val flow = AppFlow().apply { go(LaunchDestination.FAMILY_START) }

    private fun viewModel(origin: PetRegisterOrigin = PetRegisterOrigin.SETUP) =
        PetRegisterViewModel(
            kongine,
            origin,
            PetRepository(api),
            flow,
            FamilyRequestGate(CoroutineScope(main.dispatcher)),
            LaunchOptionsStore(),
        )

    private fun PetRegisterViewModel.fill(
        icon: String = "dog2",
        name: String = "두부",
    ) {
        onAction(PetRegisterAction.SelectIcon(icon))
        onAction(PetRegisterAction.ChangeName(name))
    }

    @Test
    fun `처음 열면 강아지이고 아이콘을 고르지 않았고 등록하기가 꺼져 있다 (#20 AC-11)`() =
        runTest(main.dispatcher) {
            val state = viewModel().state.value

            assertEquals(PetSpecies.DOG, state.species)
            assertEquals(listOf("dog1", "dog2", "dog3", "dog4"), state.icons)
            assertNull(state.selectedIcon)
            assertEquals("", state.name.text)
            assertFalse(state.canSubmit)
        }

    @Test
    fun `종류를 바꾸면 그 종류의 아이콘이 되고 고른 아이콘이 풀린다 (#20 AC-12)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetRegisterAction.SelectIcon("dog3"))

            viewModel.onAction(PetRegisterAction.SelectSpecies(PetSpecies.CAT))

            assertEquals(listOf("cat1", "cat2", "cat3", "cat4"), viewModel.state.value.icons)
            assertNull(viewModel.state.value.selectedIcon)
        }

    @Test
    fun `이름은 가족 이름과 같은 규칙으로 오류를 보여 준다 (#20 AC-13)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.fill(name = "콩이♥")
            advanceUntilIdle()

            assertEquals(PetNameError.Field(NicknameError.INVALID_CHARACTERS), viewModel.state.value.error)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `셋 중 하나라도 없으면 등록하기가 꺼져 있다 (#20 AC-14)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetRegisterAction.ChangeName("두부"))
            assertFalse(viewModel.state.value.canSubmit)

            viewModel.onAction(PetRegisterAction.SelectIcon("dog1"))

            assertTrue(viewModel.state.value.canSubmit)
        }

    @Test
    fun `등록하면 지금 가족에 등록하고 그 가족의 오늘 화면으로 간다 (#20 AC-14)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetRegisterAction.SelectSpecies(PetSpecies.CAT))
            viewModel.fill(icon = "cat3", name = " 두부 ")

            viewModel.onAction(PetRegisterAction.Submit)
            advanceUntilIdle()

            val pet = api.mock.pets(MockData.ID.FAMILY).first { it.name == "두부" }
            assertEquals(PetSpecies.CAT, pet.species)
            assertEquals("cat3", pet.icon)
            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertEquals(kongine, flow.currentFamily.value)
        }

    @Test
    fun `같은 이름이면 가족 이름과 받침에 맞는 조사로 오류를 보여 주고 이름을 바꾸면 사라진다 (#20 AC-15)`() =
        runTest(main.dispatcher) {
            api.mock.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "밤", "dog1")
            val viewModel = viewModel()
            viewModel.fill(name = "밤")

            viewModel.onAction(PetRegisterAction.Submit)
            advanceUntilIdle()

            assertEquals(PetNameError.Duplicate("콩이네", "밤이"), viewModel.state.value.error)
            assertFalse(viewModel.state.value.canSubmit)
            assertEquals(AppPhase.FAMILY_START, flow.phase.value)

            viewModel.onAction(PetRegisterAction.ChangeName("밤톨"))
            assertNull(viewModel.state.value.error)
        }

    @Test
    fun `받침이 없는 이름이면 조사가 가다 (#20 AC-15)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.fill(name = "보리")

            viewModel.onAction(PetRegisterAction.Submit)
            advanceUntilIdle()

            assertEquals(PetNameError.Duplicate("콩이네", "보리가"), viewModel.state.value.error)
        }

    @Test
    fun `등록이 실패하면 저장 실패 다이얼로그이고 고른 것과 이름은 그대로다 (#20 AC-16)`() =
        runTest(main.dispatcher) {
            api.mock.simulateFailure(ApiError.Server)
            val viewModel = viewModel()
            viewModel.fill(icon = "dog4", name = "두부")

            viewModel.onAction(PetRegisterAction.Submit)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertTrue(state.showsSaveFailure)
            assertEquals("dog4", state.selectedIcon)
            assertEquals("두부", state.name.text)
            assertTrue(state.canSubmit)
        }

    @Test
    fun `나중에 할게요는 반려동물 없이 오늘 화면으로 간다, 등록 중에는 건너뛰지 않는다 (#20 AC-17)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = viewModel()
            viewModel.fill()
            viewModel.onAction(PetRegisterAction.Submit)
            runCurrent()

            viewModel.onAction(PetRegisterAction.Skip)
            assertEquals(AppPhase.FAMILY_START, flow.phase.value)

            api.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, api.registers)

            val skipping = viewModel()
            flow.go(LaunchDestination.FAMILY_START)
            skipping.onAction(PetRegisterAction.Skip)
            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertEquals(kongine, flow.currentFamily.value)
        }

    @Test
    fun `가족 탭에서 연 등록은 뒤로 가기가 있고, 등록하면 가족 탭으로 돌아간다 (#35 AC-19)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(PetRegisterOrigin.FAMILY_TAB)
            assertTrue(viewModel.state.value.showsBack)
            viewModel.fill()

            viewModel.onAction(PetRegisterAction.Submit)
            advanceUntilIdle()

            assertEquals(FamilyTabNavRequest.PetRegistered, flow.familyTabNavRequests.first())
            assertEquals(null, flow.currentFamily.value)
        }

    @Test
    fun `가족을 만든 뒤의 등록은 뒤로 가기 대신 나중에 할게요다 (#20 AC-17)`() =
        runTest(main.dispatcher) {
            assertFalse(viewModel().state.value.showsBack)
        }
}
