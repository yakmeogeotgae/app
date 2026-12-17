package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.FamilyRequestGate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** G7 뷰모델(#64 AC-12·AC-13·AC-15·AC-16). iOS `StarPetsViewModel`의 테스트와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
class StarPetsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())

    private class FailingApi(
        val mock: MockApiClient,
    ) : ApiClient by mock {
        var writeError: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        var starredAt: Instant? = null
        var loadError: Exception? = null
        val restored = mutableListOf<String>()

        override suspend fun pets(familyId: String): List<Pet> {
            loadError?.let { throw it }
            val pets = mock.pets(familyId)
            return pets.map { pet -> if (pet.starredAt != null && starredAt != null) pet.copy(starredAt = starredAt) else pet }
        }

        override suspend fun unstarPet(
            familyId: String,
            petId: String,
        ) {
            restored += petId
            gate?.await()
            writeError?.let { throw it }
            mock.unstarPet(familyId, petId)
        }
    }

    private val api = FailingApi(MockApiClient(Clock.fixed(MockData.designTime, ZoneOffset.UTC)))

    private fun TestScope.viewModel(): StarPetsViewModel {
        val viewModel = StarPetsViewModel(family, PetRepository(api), FamilyRequestGate(CoroutineScope(main.dispatcher)))
        viewModel.onAction(StarPetsAction.Load)
        advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.restore(viewModel: StarPetsViewModel) {
        viewModel.onAction(
            StarPetsAction.RequestRestore(
                viewModel.state.value.items.items
                    .first(),
            ),
        )
        viewModel.onAction(StarPetsAction.ConfirmRestore)
        advanceUntilIdle()
    }

    @Test
    fun `별이 된 아이와 가족장 여부를 보인다 (#64 AC-12)`() =
        runTest(main.dispatcher) {
            val state = viewModel().state.value

            assertEquals(listOf("초코"), state.items.items.map { it.pet.name })
            assertTrue(state.isLeader)
        }

    @Test
    fun `되돌리면 카드가 사라진다 (#64 AC-13)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            restore(viewModel)

            assertTrue(
                viewModel.state.value.items.items
                    .isEmpty(),
            )
        }

    @Test
    fun `되돌리기가 실패하면 카드가 남고 다시 시도는 같은 대상을 보낸다 (#64 AC-15)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            api.writeError = IOException()

            restore(viewModel)
            assertEquals(
                PetToast.Kind.OFFLINE,
                viewModel.state.value.toast
                    ?.kind,
            )
            assertEquals(
                1,
                viewModel.state.value.items.items.size,
            )

            api.writeError = null
            viewModel.onAction(StarPetsAction.RetryLastAction)
            advanceUntilIdle()
            assertEquals(listOf(MockData.ID.CHOCO, MockData.ID.CHOCO), api.restored)
            assertTrue(
                viewModel.state.value.items.items
                    .isEmpty(),
            )
        }

    @Test
    fun `403이면 가족장 토스트이고 404면 다시 불러온다 (#64 AC-15)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            api.writeError = ApiError.Forbidden
            restore(viewModel)
            assertEquals(
                PetToast.Kind.FORBIDDEN,
                viewModel.state.value.toast
                    ?.kind,
            )

            api.writeError = ApiError.NotFound
            viewModel.onAction(
                StarPetsAction.ToastShown(
                    viewModel.state.value.toast!!
                        .id,
                ),
            )
            restore(viewModel)
            assertNull(viewModel.state.value.toast)
            assertEquals(1, viewModel.state.value.items.items.size)
        }

    @Test
    fun `불러오지 못하면 전체 화면 오류다 (#64 AC-16)`() =
        runTest(main.dispatcher) {
            api.loadError = IOException()

            assertEquals(LoadState.FAILED, viewModel().state.value.loadState)
        }

    @Test
    fun `별로 보낸 날은 가족 시간대의 날짜다 (#64 AC-12)`() =
        runTest(main.dispatcher) {
            api.starredAt = Instant.parse("2026-10-19T15:30:00Z")

            assertEquals(
                LocalDate.of(2026, 10, 20),
                viewModel()
                    .state.value.items.items
                    .single()
                    .starredOn,
            )
        }

    @Test
    fun `구성원은 되돌리기를 요청할 수 없다 (#64 AC-12)`() =
        runTest(main.dispatcher) {
            val member = MockApiClient(Clock.fixed(MockData.designTime, ZoneOffset.UTC), currentMemberId = MockData.ID.MOM)
            val viewModel = StarPetsViewModel(family, PetRepository(member), FamilyRequestGate(CoroutineScope(main.dispatcher)))
            viewModel.onAction(StarPetsAction.Load)
            advanceUntilIdle()

            viewModel.onAction(
                StarPetsAction.RequestRestore(
                    viewModel.state.value.items.items
                        .first(),
                ),
            )

            assertNull(viewModel.state.value.restoreTarget)
        }

    @Test
    fun `되돌리는 중에 다시 눌러도 요청은 하나다 (#64 AC-15)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            val item =
                viewModel.state.value.items.items
                    .first()
            api.gate = CompletableDeferred()

            restore(viewModel)
            viewModel.onAction(StarPetsAction.RetryLastAction)
            viewModel.onAction(StarPetsAction.RequestRestore(item))
            advanceUntilIdle()

            assertEquals(1, api.restored.size)
            assertNull(viewModel.state.value.restoreTarget)
            api.gate?.complete(Unit)
            advanceUntilIdle()
        }
}
