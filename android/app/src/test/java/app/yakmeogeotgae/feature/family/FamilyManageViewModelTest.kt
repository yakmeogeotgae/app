package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModelStore
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyTabNavRequest
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 이름 바꾸기와 삭제 요청을 세고, [gate]로 멈추고, [error]로 실패시킨다. */
private class ManageApi(
    val mock: MockApiClient,
) : ApiClient by mock {
    var gate: CompletableDeferred<Unit>? = null
    var error: ApiError? = null
    var readError: ApiError? = null

    /** 다음 구성원 읽기 하나만 기다리게 한다 */
    var readGate: CompletableDeferred<Unit>? = null
    val renamedNames = mutableListOf<String>()
    var deletes = 0
        private set

    override suspend fun renameFamily(
        familyId: String,
        name: String,
    ): Family {
        renamedNames += name
        gate?.await()
        error?.let { throw it }
        return mock.renameFamily(familyId, name)
    }

    override suspend fun members(familyId: String): List<FamilyMember> {
        readError?.let { throw it }
        readGate?.also { readGate = null }?.await()
        return mock.members(familyId)
    }

    override suspend fun deleteFamily(familyId: String) {
        deletes += 1
        gate?.await()
        error?.let { throw it }
        mock.deleteFamily(familyId)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyManageViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val clock = SchedulerClock(main.dispatcher.scheduler, MockData.designTime)
    private val kongine = Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())
    private val flow = AppFlow().apply { enterFamily(Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())) }
    private val gate by lazy { FamilyRequestGate(CoroutineScope(main.dispatcher)) }
    private val api = ManageApi(MockApiClient(clock = clock))
    private val repository = FamilyRepository(api, InMemoryLastFamilyStore())

    private fun TestScope.tab(): FamilyViewModel {
        val viewModel =
            FamilyViewModel(kongine, repository, flow, clock, RecordingInviteSender(), gate, LaunchOptionsStore())
        viewModel.onAction(FamilyAction.Load)
        runCurrent()
        return viewModel
    }

    private fun rename() = FamilyRenameViewModel(kongine, repository, flow, gate)

    private suspend fun TestScope.aloneTab(): FamilyViewModel {
        api.mock.simulateFreshFamily()
        return tab()
    }

    private fun TestScope.confirmDelete(viewModel: FamilyViewModel) {
        viewModel.onAction(FamilyAction.RequestDelete)
        viewModel.onAction(FamilyAction.ConfirmDialog)
        runCurrent()
    }

    // 이름 바꾸기

    @Test
    fun `지금 이름이 칸에 있고, 규칙에 맞고 다를 때만 저장이 켜진다 (#65 AC-1·AC-2)`() =
        runTest(main.dispatcher) {
            val viewModel = rename()
            runCurrent()
            assertEquals("콩이네", viewModel.state.value.name.text)
            assertFalse(viewModel.state.value.canSubmit)

            viewModel.onAction(FamilyRenameAction.ChangeName(" 콩이네 "))
            assertFalse(viewModel.state.value.canSubmit)
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            assertTrue(viewModel.state.value.canSubmit)
            viewModel.onAction(FamilyRenameAction.ChangeName(""))
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `저장하면 지금 가족의 이름이 바뀌고, 두 번 눌러도 요청은 하나다 (#65 AC-3)`() =
        runTest(main.dispatcher) {
            val viewModel = rename()
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))

            viewModel.onAction(FamilyRenameAction.Submit)
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()

            assertEquals(listOf("콩이 집"), api.renamedNames)
            assertEquals("콩이 집", flow.currentFamily.value?.name)
        }

    @Test
    fun `오프라인이면 저장 실패이고, 다시 시도는 같은 이름을 다시 보낸다 (#65 AC-4)`() =
        runTest(main.dispatcher) {
            api.error = ApiError.Server
            val viewModel = rename()
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()
            assertTrue(viewModel.state.value.showsSaveFailure)
            assertEquals("콩이 집", viewModel.state.value.name.text)

            api.error = null
            viewModel.onAction(FamilyRenameAction.ChangeName("다른 이름"))
            viewModel.onAction(FamilyRenameAction.Retry)
            runCurrent()

            assertEquals(listOf("콩이 집", "콩이 집"), api.renamedNames)
            assertEquals("콩이 집", flow.currentFamily.value?.name)
        }

    @Test
    fun `403이면 가족 탭이 바로 가족장만 안내를 띄운다 (#65 AC-4)`() =
        runTest(main.dispatcher) {
            val tab = tab()
            api.error = ApiError.Forbidden
            val viewModel = rename()
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()

            assertEquals(
                FamilyTabToastMessage.Forbidden,
                tab.state.value.toast
                    ?.message,
            )
        }

    @Test
    fun `떠난 화면의 늦은 저장은 이름만 바꾸고 화면을 닫지 않는다 (#67 AC-11)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = rename()
            val store = ViewModelStore().apply { put("rename", viewModel) }
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()
            store.clear()
            val requests = mutableListOf<FamilyTabNavRequest>()
            val job = launch { flow.familyTabNavRequests.collect { requests += it } }

            api.gate?.complete(Unit)
            runCurrent()
            job.cancel()

            assertEquals("콩이 집", flow.currentFamily.value?.name)
            assertEquals(emptyList<FamilyTabNavRequest>(), requests)
        }

    @Test
    fun `규칙 밖의 이름은 오류를 보이고 저장이 꺼진다 (#65 AC-2)`() =
        runTest(main.dispatcher) {
            val viewModel = rename()

            viewModel.onAction(FamilyRenameAction.ChangeName("콩이!"))
            advanceUntilIdle()

            assertNotNull(viewModel.state.value.name.visibleError)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `가족장이 아니면 삭제 요청에 다이얼로그가 없다 (#65 AC-9)`() =
        runTest(main.dispatcher) {
            api.mock.switchMember(ID.MOM)
            val viewModel = tab()

            viewModel.onAction(FamilyAction.RequestDelete)

            assertNull(viewModel.state.value.dialog)
        }

    @Test
    fun `404면 지금 가족을 비워 다시 불러오게 한다 (#65 AC-4)`() =
        runTest(main.dispatcher) {
            api.error = ApiError.NotFound
            val viewModel = rename()
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()

            assertNull(flow.currentFamily.value)
        }

    @Test
    fun `늦게 끝난 저장은 그새 바꾼 다른 가족을 건드리지 않는다 (#67 AC-11)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = rename()
            viewModel.onAction(FamilyRenameAction.ChangeName("콩이 집"))
            viewModel.onAction(FamilyRenameAction.Submit)
            runCurrent()
            flow.enterFamily(Family(ID.PARENTS, "본가", ID.MOM, emptyList()))

            api.gate?.complete(Unit)
            runCurrent()

            assertEquals("본가", flow.currentFamily.value?.name)
        }

    @Test
    fun `가족 이름이 바뀌면 가족 탭의 이름과 다이얼로그가 새 이름이다 (#65 AC-3)`() =
        runTest(main.dispatcher) {
            val viewModel = aloneTab()

            viewModel.onAction(FamilyAction.FamilyRenamed("콩이 집"))
            viewModel.onAction(FamilyAction.RequestDelete)

            assertEquals("콩이 집", viewModel.state.value.familyName)
            assertEquals(FamilyDialog.Delete("콩이 집을"), viewModel.state.value.dialog)
        }

    // 삭제

    @Test
    fun `다른 구성원이 있으면 삭제할 수 없다고 알리고 요청하지 않는다 (#65 AC-5)`() =
        runTest(main.dispatcher) {
            val viewModel = tab()

            viewModel.onAction(FamilyAction.RequestDelete)

            assertEquals(FamilyDialog.HasMembers, viewModel.state.value.dialog)
            assertEquals(0, api.deletes)
        }

    @Test
    fun `혼자면 확인한 뒤 삭제하고 지금 가족을 비운다 (#65 AC-6·AC-7)`() =
        runTest(main.dispatcher) {
            val viewModel = aloneTab()
            viewModel.onAction(FamilyAction.RequestDelete)
            assertEquals(FamilyDialog.Delete("콩이네를"), viewModel.state.value.dialog)

            viewModel.onAction(FamilyAction.ConfirmDialog)
            runCurrent()

            assertEquals(1, api.deletes)
            assertNull(flow.currentFamily.value)
        }

    @Test
    fun `삭제 요청 중에는 다시 받지 않고, 늦게 끝나도 다른 가족을 비우지 않는다 (#67 AC-11)`() =
        runTest(main.dispatcher) {
            api.gate = CompletableDeferred()
            val viewModel = aloneTab()
            confirmDelete(viewModel)
            viewModel.onAction(FamilyAction.RequestDelete)
            assertNull(viewModel.state.value.dialog)
            flow.enterFamily(Family(ID.PARENTS, "본가", ID.MOM, emptyList()))

            api.gate?.complete(Unit)
            runCurrent()

            assertEquals(1, api.deletes)
            assertEquals("본가", flow.currentFamily.value?.name)
        }

    @Test
    fun `오프라인이면 다시 시도 토스트이고, 다시 시도는 다시 삭제한다 (#65 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = aloneTab()
            api.error = ApiError.Server
            confirmDelete(viewModel)
            assertEquals(
                FamilyTabToastMessage.Offline,
                viewModel.state.value.toast
                    ?.message,
            )
            assertFalse(viewModel.state.value.isDeleting)

            api.error = null
            viewModel.onAction(FamilyAction.RetryLastAction)
            runCurrent()

            assertEquals(2, api.deletes)
            assertNull(flow.currentFamily.value)
        }

    @Test
    fun `403은 가족장만 안내 뒤 다시 불러온다 (#65 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = aloneTab()
            api.mock.registerPet(ID.FAMILY, PetSpecies.DOG, "두부", "dog2")
            api.error = ApiError.Forbidden

            confirmDelete(viewModel)

            assertEquals(
                FamilyTabToastMessage.Forbidden,
                viewModel.state.value.toast
                    ?.message,
            )
            assertEquals(
                listOf("두부"),
                viewModel.state.value.pets.items
                    .map { it.name },
            )
        }

    @Test
    fun `409는 구성원이 있다는 다이얼로그 뒤 다시 불러온다 (#65 AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = aloneTab()
            api.mock.registerPet(ID.FAMILY, PetSpecies.DOG, "두부", "dog2")
            api.error = ApiError.Conflict(ApiConflict.Stale)

            confirmDelete(viewModel)

            assertEquals(FamilyDialog.HasMembers, viewModel.state.value.dialog)
            assertEquals(
                listOf("두부"),
                viewModel.state.value.pets.items
                    .map { it.name },
            )
            assertEquals(ID.FAMILY, flow.currentFamily.value?.id)
        }

    @Test
    fun `당겨서 새로고침이 성공하면 1초 동안 알리고 돌아온다 (#40 AC-2)`() =
        runTest(main.dispatcher) {
            val viewModel = tab()

            viewModel.onAction(FamilyAction.Refresh)
            runCurrent()
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)

            advanceTimeBy(999)
            runCurrent()
            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
        }

    @Test
    fun `새로고침 중에 다른 불러오기가 성공해도 새로 불러왔다고 알린다 (#161)`() =
        runTest(main.dispatcher) {
            val viewModel = tab()
            val read = CompletableDeferred<Unit>()
            api.readGate = read
            viewModel.onAction(FamilyAction.Refresh)
            runCurrent()

            viewModel.onAction(FamilyAction.Load)
            runCurrent()
            read.complete(Unit)
            runCurrent()

            assertEquals(MascotRefreshState.DONE, viewModel.state.value.refresh)
        }

    @Test
    fun `당겨서 새로고침이 실패하면 보던 화면을 두고 바로 돌아온다 (#40 AC-3)`() =
        runTest(main.dispatcher) {
            val viewModel = tab()
            api.readError = ApiError.Server

            viewModel.onAction(FamilyAction.Refresh)
            runCurrent()

            assertEquals(MascotRefreshState.IDLE, viewModel.state.value.refresh)
            assertEquals(LoadState.LOADED, viewModel.state.value.loadState)
        }
}
