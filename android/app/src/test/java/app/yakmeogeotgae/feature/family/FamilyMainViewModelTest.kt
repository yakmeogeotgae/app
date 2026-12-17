package app.yakmeogeotgae.feature.family

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyEntry
import app.yakmeogeotgae.flow.FamilyRequestGate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 내보내짐(B6), 가족 바꾸기(B7), 지금 가족 불러오기. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FamilyMainViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val api = MockApiClient()
    private val store = InMemoryLastFamilyStore()
    private val repository = FamilyRepository(api, store)
    private val flow = AppFlow()
    private val text = FamilySwitchText(ApplicationProvider.getApplicationContext())
    private val gate by lazy { FamilyRequestGate(CoroutineScope(main.dispatcher)) }

    // 내보내짐 (B6)

    @Test
    fun `마지막 안내를 확인하면 속한 가족의 오늘 화면으로 간다 (#20 AC-32)`() =
        runTest(main.dispatcher) {
            api.simulateRemoval(MockData.ID.FAMILY)
            flow.showRemovalNotices(api.removalNotices())
            val viewModel = KickedViewModel(repository, flow)
            assertEquals(
                "콩이네",
                viewModel.state.value.notice
                    ?.familyName,
            )

            viewModel.onAction(KickedAction.Confirm)
            advanceUntilIdle()

            assertEquals(emptyList<RemovalNotice>(), api.removalNotices())
            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertEquals(MockData.ID.STUDIO, flow.currentFamily.value?.id)
        }

    @Test
    fun `안내가 더 있으면 다음 가족의 안내를 보여 준다 (#20 AC-32)`() =
        runTest(main.dispatcher) {
            api.simulateRemoval(MockData.ID.FAMILY)
            api.simulateRemoval(MockData.ID.STUDIO)
            flow.showRemovalNotices(api.removalNotices())
            val viewModel = KickedViewModel(repository, flow)

            viewModel.onAction(KickedAction.Confirm)
            advanceUntilIdle()

            assertEquals(
                "자취방",
                viewModel.state.value.notice
                    ?.familyName,
            )
            assertEquals(AppPhase.KICKED, flow.phase.value)
        }

    @Test
    fun `속한 가족이 없으면 가족 시작으로 간다 (#20 AC-32, FAM-19)`() =
        runTest(main.dispatcher) {
            api.simulateRemoval(MockData.ID.FAMILY)
            api.simulateRemoval(MockData.ID.STUDIO)
            flow.showRemovalNotices(api.removalNotices())
            val viewModel = KickedViewModel(repository, flow)

            viewModel.onAction(KickedAction.Confirm)
            advanceUntilIdle()
            viewModel.onAction(KickedAction.Confirm)
            advanceUntilIdle()

            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        }

    @Test
    fun `확인이 실패하면 저장 실패 다이얼로그이고 안내는 남는다`() =
        runTest(main.dispatcher) {
            api.simulateRemoval(MockData.ID.FAMILY)
            flow.showRemovalNotices(api.removalNotices())
            val viewModel = KickedViewModel(repository, flow)
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(KickedAction.Confirm)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.showsSaveFailure)
            assertEquals(
                "콩이네",
                viewModel.state.value.notice
                    ?.familyName,
            )
            assertEquals(AppPhase.KICKED, flow.phase.value)
        }

    // 가족 바꾸기 (B7)

    @Test
    fun `시트를 열면 가족마다 요약을 보여 주고 지금 가족을 안다 (#20 AC-33)`() =
        runTest(main.dispatcher) {
            flow.enterFamily(repository.families().first())
            val viewModel = FamilySwitchViewModel(repository, flow, gate, text)

            viewModel.onAction(FamilySwitchAction.Load)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(MockData.ID.FAMILY, state.currentFamilyId)
            assertEquals(listOf("콩이네", "자취방"), state.summaries.items.map { it.family.name })
            assertEquals(listOf(4 to 2, 2 to 1), state.summaries.items.map { it.memberCount to it.petCount })
            assertEquals(listOf(true, false), state.summaries.items.map { it.isLeader })
            assertEquals(
                listOf("구성원 4명 · 반려동물 2마리 · 가족장", "구성원 2명 · 반려동물 1마리"),
                state.summaries.items.map(viewModel::subtitle),
            )
        }

    @Test
    fun `다른 가족을 고르면 시트가 닫히고 그 가족이 지금 가족이 되고 저장한다 (#20 AC-34)`() =
        runTest(main.dispatcher) {
            flow.enterFamily(repository.families().first())
            flow.openFamilySwitch()
            val viewModel = FamilySwitchViewModel(repository, flow, gate, text)
            viewModel.onAction(FamilySwitchAction.Load)
            advanceUntilIdle()

            viewModel.onAction(FamilySwitchAction.Select(viewModel.state.value.summaries.items[1]))
            advanceUntilIdle()

            assertFalse(flow.showsFamilySwitch.value)
            assertEquals(MockData.ID.STUDIO, flow.currentFamily.value?.id)
            assertEquals(MockData.ID.STUDIO, store.load())
        }

    @Test
    fun `시트에서 새 가족 만들기와 코드로 참여는 시트를 닫고 흐름을 덮어 연다 (#20 AC-35)`() =
        runTest(main.dispatcher) {
            flow.enterFamily(repository.families().first())
            flow.openFamilySwitch()

            flow.startFamily(FamilyEntry.JOIN)

            assertFalse(flow.showsFamilySwitch.value)
            assertEquals(FamilyEntry.JOIN, flow.familyCover.value)

            flow.closeFamilyCover()
            assertNull(flow.familyCover.value)
            assertEquals(AppPhase.MAIN, flow.phase.value)
        }

    @Test
    fun `덮어 연 흐름이 닫힌 뒤 가족이 만들어지면 다시 열어 반려동물 등록을 보여 준다 (spec #18 AI가 정한 것)`() =
        runTest(main.dispatcher) {
            val kongine = repository.families().first()
            flow.enterFamily(kongine)
            flow.startFamily(FamilyEntry.CREATE)
            flow.closeFamilyCover()

            flow.familyCreated(kongine)

            assertEquals(FamilyEntry.CREATE, flow.familyCover.value)
            assertEquals(kongine, flow.petSetupFamily.value)
        }

    @Test
    fun `시트를 다시 열면 지난번 목록을 비우고 새로 불러온다 (#20 AC-33)`() =
        runTest(main.dispatcher) {
            flow.enterFamily(repository.families().first())
            val viewModel = FamilySwitchViewModel(repository, flow, gate, text)
            viewModel.onAction(FamilySwitchAction.Load)
            advanceUntilIdle()
            assertEquals(2, viewModel.state.value.summaries.items.size)

            viewModel.onAction(FamilySwitchAction.Load)

            assertEquals(emptyList<Any>(), viewModel.state.value.summaries.items)
            advanceUntilIdle()
            assertEquals(2, viewModel.state.value.summaries.items.size)
        }

    @Test
    fun `시트를 곧바로 다시 열면 앞 불러오기의 늦은 실패가 새 목록에 끼어들지 않는다`() =
        runTest(main.dispatcher) {
            val firstCall = CompletableDeferred<Unit>()
            var calls = 0
            val slowFirst =
                object : ApiClient by api {
                    override suspend fun families(): List<Family> {
                        calls += 1
                        if (calls == 1) {
                            firstCall.await()
                            throw ApiError.Server
                        }
                        return api.families()
                    }
                }
            val repository = FamilyRepository(slowFirst, store)
            flow.enterFamily(api.families().first())
            val viewModel = FamilySwitchViewModel(repository, flow, gate, text)
            viewModel.onAction(FamilySwitchAction.Load)
            runCurrent()

            viewModel.onAction(FamilySwitchAction.Load)
            advanceUntilIdle()
            firstCall.complete(Unit)
            advanceUntilIdle()

            assertNull(viewModel.state.value.error)
            assertEquals(2, viewModel.state.value.summaries.items.size)
        }

    @Test
    fun `가족 바꾸기 시트를 불러오지 못하면 빈 목록이고 이유를 남긴다`() =
        runTest(main.dispatcher) {
            api.simulateFailure(ApiError.Server)
            val viewModel = FamilySwitchViewModel(repository, flow, gate, text)

            viewModel.onAction(FamilySwitchAction.Load)
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), viewModel.state.value.summaries.items)
            assertEquals(AppError.Server, viewModel.state.value.error)
        }

    // 지금 가족 (AC-36)

    @Test
    fun `앱을 열면 마지막으로 본 가족의 오늘 화면이다 (#20 AC-36)`() =
        runTest(main.dispatcher) {
            store.save(MockData.ID.STUDIO)
            flow.go(LaunchDestination.MAIN)

            FamilyLoadViewModel(repository, flow).onAction(FamilyLoadAction.Load)
            advanceUntilIdle()

            assertEquals(MockData.ID.STUDIO, flow.currentFamily.value?.id)
        }

    @Test
    fun `마지막으로 본 가족에 속하지 않으면 첫 가족이다 (#20 AC-36, AC-37)`() =
        runTest(main.dispatcher) {
            store.save(MockData.ID.PARENTS)
            flow.go(LaunchDestination.MAIN)

            FamilyLoadViewModel(repository, flow).onAction(FamilyLoadAction.Load)
            advanceUntilIdle()

            assertEquals(MockData.ID.FAMILY, flow.currentFamily.value?.id)
            assertEquals(MockData.ID.FAMILY, store.load())
        }

    @Test
    fun `가족을 불러오지 못하면 오류를 들고 머문다`() =
        runTest(main.dispatcher) {
            api.simulateFailure(ApiError.Server)
            flow.go(LaunchDestination.MAIN)
            val viewModel = FamilyLoadViewModel(repository, flow)

            viewModel.onAction(FamilyLoadAction.Load)
            advanceUntilIdle()

            assertNull(flow.currentFamily.value)
            assertEquals(app.yakmeogeotgae.core.data.api.AppError.Server, viewModel.state.value.error)
        }
}
