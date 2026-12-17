package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyTabNavRequest
import app.yakmeogeotgae.launch.LaunchDialog
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** G8-Blocked 내보낸 사람. iOS `BlockedViewModelTests`와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
class BlockedViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val flow = AppFlow()
    private val kongine = Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())

    private fun api(member: String = ID.TAEPUNG) =
        MockApiClient(clock = Clock.fixed(MockData.designTime, ZoneOffset.UTC), currentMemberId = member)

    private fun TestScope.loaded(
        api: MockApiClient,
        launch: LaunchOptions = LaunchOptions(),
    ): BlockedViewModel {
        val viewModel =
            BlockedViewModel(
                kongine,
                FamilyRepository(api, InMemoryLastFamilyStore()),
                flow,
                LaunchOptionsStore().apply { options = launch },
            )
        viewModel.onAction(BlockedAction.Load)
        runCurrent()
        return viewModel
    }

    private val BlockedViewModel.names: List<String>
        get() =
            state.value.items.items
                .map { it.name }

    @Test
    fun `내보낸 사람은 12월 1일에 내보낸 민수다 (#35 AC-21, G8)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(api())

            assertEquals(LoadState.LOADED, viewModel.state.value.loadState)
            assertEquals(listOf("민수"), viewModel.names)
            assertEquals(
                listOf(LocalDate.of(2026, 12, 1)),
                viewModel.state.value.items.items
                    .map { it.bannedOn },
            )
        }

    @Test
    fun `차단 풀기는 다이얼로그로 묻고, 확인하면 줄이 바로 사라진다 (#35 AC-22, FAM-15)`() =
        runTest(main.dispatcher) {
            val api = api()
            val viewModel = loaded(api)

            viewModel.onAction(
                BlockedAction.RequestUnban(
                    viewModel.state.value.items.items[0]
                        .member,
                ),
            )
            assertEquals(
                "민수",
                viewModel.state.value.unbanTarget
                    ?.nickname,
            )
            viewModel.onAction(BlockedAction.ConfirmUnban)
            assertTrue(viewModel.names.isEmpty())
            assertNull(viewModel.state.value.unbanTarget)
            runCurrent()

            assertTrue(api.bans(ID.FAMILY).isEmpty())
        }

    @Test
    fun `그만두기는 아무것도 풀지 않는다 (#35 AC-22)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(api())

            viewModel.onAction(
                BlockedAction.RequestUnban(
                    viewModel.state.value.items.items[0]
                        .member,
                ),
            )
            viewModel.onAction(BlockedAction.DismissDialog)

            assertNull(viewModel.state.value.unbanTarget)
            assertEquals(1, viewModel.names.size)
        }

    @Test
    fun `차단 풀기가 5xx로 실패하면 줄을 되돌리고 다시 시도 토스트이고 다시 시도하면 푼다 (#35 AC-22·AC-16)`() =
        runTest(main.dispatcher) {
            val api = api()
            val viewModel = loaded(api)
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(
                BlockedAction.RequestUnban(
                    viewModel.state.value.items.items[0]
                        .member,
                ),
            )
            viewModel.onAction(BlockedAction.ConfirmUnban)
            runCurrent()

            assertEquals(listOf("민수"), viewModel.names)
            assertTrue(
                viewModel.state.value.toast
                    ?.retry == true,
            )

            api.simulateFailure(null)
            viewModel.onAction(BlockedAction.RetryLastAction)
            runCurrent()
            assertTrue(viewModel.names.isEmpty())
        }

    @Test
    fun `불러오지 못하면 전체 화면 오류다 (#35 AC-23)`() =
        runTest(main.dispatcher) {
            val api = api()
            api.simulateFailure(ApiError.Server)

            val viewModel = loaded(api)

            assertEquals(LoadState.FAILED, viewModel.state.value.loadState)
        }

    @Test
    fun `가족장이 아니게 된 뒤 차단을 풀면(403) 줄을 되돌리고 가족 탭으로 돌아간다 (#35 AC-22·AC-16, FAM-9)`() =
        runTest(main.dispatcher) {
            // lint-vm: covers AppError.forbidden
            val api = api()
            val viewModel = loaded(api)
            api.switchMember(ID.MOM)

            viewModel.onAction(
                BlockedAction.RequestUnban(
                    viewModel.state.value.items.items[0]
                        .member,
                ),
            )
            viewModel.onAction(BlockedAction.ConfirmUnban)
            runCurrent()

            assertEquals(FamilyTabNavRequest.BlockedForbidden, flow.familyTabNavRequests.first())
            assertTrue(flow.consumeFamilyTabForbidden())
            assertEquals(listOf("민수"), viewModel.names)
            assertNull(viewModel.state.value.toast)
        }

    @Test
    fun `이미 풀린 사람을 풀면(404) 토스트 없이 다시 불러와 줄이 없다 (#35 AC-22·AC-16)`() =
        runTest(main.dispatcher) {
            // lint-vm: covers AppError.notFound
            val api = api()
            val viewModel = loaded(api)
            api.unban(ID.FAMILY, ID.MINSU)

            viewModel.onAction(
                BlockedAction.RequestUnban(
                    viewModel.state.value.items.items[0]
                        .member,
                ),
            )
            viewModel.onAction(BlockedAction.ConfirmUnban)
            runCurrent()

            assertNull(viewModel.state.value.toast)
            assertTrue(viewModel.names.isEmpty())
        }

    @Test
    fun `디버그 다이얼로그 unban은 불러온 뒤 첫 줄의 차단 풀기 다이얼로그를 연다`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(api(), LaunchOptions(dialog = LaunchDialog.UNBAN))

            assertEquals(
                ID.MINSU,
                viewModel.state.value.unbanTarget
                    ?.id,
            )
        }
}
