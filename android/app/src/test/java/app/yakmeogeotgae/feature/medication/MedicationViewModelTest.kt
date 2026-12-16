package app.yakmeogeotgae.feature.medication

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.MedicationNavRequest
import app.yakmeogeotgae.flow.MedicationRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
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
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MedicationViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val clock = Clock.fixed(MockData.designTime, ZoneOffset.UTC)
    private val text = MedicationText(ApplicationProvider.getApplicationContext())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** 저장, 삭제, 읽기의 실패를 정할 수 있는 API */
    private class FailingApi(
        val mock: MockApiClient,
    ) : ApiClient by mock {
        var saveError: Exception? = null
        var loadError: Exception? = null
        var deleteCount = 0

        override suspend fun medications(familyId: String): List<Medication> {
            loadError?.let { throw it }
            return mock.medications(familyId)
        }

        override suspend fun createMedication(
            familyId: String,
            name: String,
            unit: DoseUnit,
            memo: String?,
        ): Medication {
            saveError?.let { throw it }
            return mock.createMedication(familyId, name, unit, memo)
        }

        override suspend fun updateMedication(
            medicationId: String,
            name: String,
            unit: DoseUnit,
            memo: String?,
        ): Medication {
            saveError?.let { throw it }
            return mock.updateMedication(medicationId, name, unit, memo)
        }

        override suspend fun deleteMedication(medicationId: String) {
            deleteCount++
            saveError?.let { throw it }
            mock.deleteMedication(medicationId)
        }
    }

    private val api = FailingApi(MockApiClient(clock))

    private fun TestScope.list(member: ApiClient = api): MedicationListViewModel {
        val list = MedicationListViewModel(family, MedicationRepository(member), clock, text)
        list.onAction(MedicationListAction.Load)
        advanceUntilIdle()
        return list
    }

    private fun TestScope.add(
        list: MedicationListViewModel,
        id: String? = null,
    ): AddMedicationViewModel {
        list.onAction(MedicationListAction.RouteChanged(id?.let(MedicationRoute::Edit) ?: MedicationRoute.Add))
        return AddMedicationViewModel(list, id, FamilyRequestGate(this))
    }

    private fun AddMedicationViewModel.name(value: String) = onAction(AddMedicationAction.ChangeName(value))

    private fun TestScope.detail(
        list: MedicationListViewModel,
        id: String,
    ): MedicationDetailViewModel {
        list.onAction(MedicationListAction.RouteChanged(MedicationRoute.Detail(id)))
        return MedicationDetailViewModel(list, id, FamilyRequestGate(this))
    }

    @Test
    fun `목록은 먹이는 중 5개와 전체 6개이고 요약을 보인다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val state = list.state.value
            assertEquals(5, state.activeCount)
            assertEquals(6, state.totalCount)
            assertEquals(
                "콩이 · 매일 오전 8:00, 오후 8:00",
                state.items
                    .first()
                    .lines
                    .single()
                    .text,
            )
            list.onAction(MedicationListAction.SelectSegment(MedicationSegment.ALL))
            assertEquals(6, list.state.value.items.size)
        }

    @Test
    fun `불러오지 못하면 실패이고 다시 시도하면 불러온다 (#27 AC-1)`() =
        runTest(dispatcher) {
            api.loadError = IOException()
            val list = list()
            assertEquals(MedicationPhase.FAILED, list.state.value.phase)
            api.loadError = null
            list.onAction(MedicationListAction.Retry)
            advanceUntilIdle()
            assertEquals(MedicationPhase.LOADED, list.state.value.phase)
        }

    @Test
    fun `상세는 먹이는 반려동물과 끝난 처방을 나눈다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val detail =
                list()
                    .state.value.details
                    .getValue(MockData.ID.HEART)
            assertTrue(detail.isLocked && detail.canDelete)
            assertEquals("콩이", detail.active.single().petName)
            assertEquals("보리", detail.ended.single().petName)
            assertEquals("10월 1일 ~ 10월 14일", detail.ended.single().period)
        }

    @Test
    fun `이름 오류와 겹침이면 등록할 수 없다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val add = add(list())
            assertFalse(add.state.value.canSubmit)
            add.name("  심장약 ")
            assertTrue(add.state.value.isDuplicate)
            assertFalse(add.state.value.canSubmit)
            add.name("가".repeat(31))
            advanceUntilIdle()
            assertFalse(add.state.value.canSubmit)
            add.name("새 약")
            assertTrue(add.state.value.canSubmit)
            add.onAction(AddMedicationAction.ChangeMemo("가".repeat(201)))
            assertFalse(add.state.value.canSubmit)
        }

    @Test
    fun `이름 30자와 메모 200자까지 등록할 수 있다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val add = add(list())
            listOf(29 to true, 30 to true, 31 to false).forEach { (length, expected) ->
                add.name("가".repeat(length))
                assertEquals("이름 $length", expected, add.state.value.canSubmit)
            }
            add.name("새 약")
            listOf(199 to true, 200 to true, 201 to false).forEach { (length, expected) ->
                add.onAction(AddMedicationAction.ChangeMemo("가".repeat(length)))
                assertEquals("메모 $length", expected, add.state.value.canSubmit)
            }
        }

    @Test
    fun `수정에서 자기 이름은 겹침이 아니고 저장하면 앞 화면으로 돌아간다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val edit = add(list, MockData.ID.APOQUEL)
            assertTrue(edit.state.value.canSubmit)
            edit.name("심장약")
            assertTrue(edit.state.value.isDuplicate)
            edit.name("아포퀠 5.4MG")
            assertFalse(edit.state.value.isDuplicate)
            edit.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertEquals(MedicationNavRequest.Pop(MedicationRoute.Edit(MockData.ID.APOQUEL)), list.navRequests.first())
        }

    @Test
    fun `수정 저장의 409는 수정 화면을 닫고 404는 목록으로 간다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val route = MedicationRoute.Edit(MockData.ID.APOQUEL)
            listOf(
                ApiError.Conflict(ApiConflict.Stale) to MedicationNavRequest.Pop(route),
                ApiError.NotFound to MedicationNavRequest.ToList(route),
            ).forEach { (error, request) ->
                val list = list()
                val edit = add(list, MockData.ID.APOQUEL)
                api.saveError = error
                edit.onAction(AddMedicationAction.Submit(opensDetail = false))
                advanceUntilIdle()
                assertEquals(request, list.navRequests.first())
            }
        }

    @Test
    fun `삭제의 거절은 알리고 오프라인은 다시 시도 다이얼로그다 (#27 AC-1)`() =
        runTest(dispatcher) {
            listOf(
                ApiError.Forbidden to MedicationNotice.FORBIDDEN,
                ApiError.NotFound to MedicationNotice.NOT_FOUND,
                ApiError.Conflict(ApiConflict.Stale) to MedicationNotice.STALE,
                IOException() to null,
            ).forEach { (error, notice) ->
                val list = list()
                val detail = detail(list, MockData.ID.APOQUEL)
                api.saveError = error
                detail.onAction(MedicationDetailAction.DeleteTapped)
                detail.onAction(MedicationDetailAction.ConfirmDelete)
                advanceUntilIdle()
                assertEquals(notice, list.state.value.notice)
                assertEquals(MedicationDetailDialog.SaveFailure.takeIf { notice == null }, detail.state.value.dialog)
            }
        }

    @Test
    fun `저장 뒤에 다시 불러오지 못해도 저장한 약이 남는다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            api.loadError = IOException()
            add.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertEquals(MedicationPhase.LOADED, list.state.value.phase)
            assertEquals(7, list.state.value.totalCount)
        }

    @Test
    fun `저장 중에 화면을 떠나면 화면을 옮기지 않는다 (#27 AC-3)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            add.onAction(AddMedicationAction.Submit(opensDetail = true))
            assertTrue(add.state.value.isSubmitting)
            list.onAction(MedicationListAction.RouteChanged(null))
            advanceUntilIdle()
            assertEquals(7, list.state.value.totalCount)
            assertNull(withTimeoutOrNull(1) { list.navRequests.first() })
        }

    @Test
    fun `등록만 하면 전체 목록으로 돌아간다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            add.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertEquals(MedicationNavRequest.Pop(MedicationRoute.Add), list.navRequests.first())
            assertEquals(MedicationSegment.ALL, list.state.value.segment)
            assertEquals(7, list.state.value.totalCount)
        }

    @Test
    fun `등록하고 걸기를 누르면 새 약의 상세를 연다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            add.onAction(AddMedicationAction.Submit(opensDetail = true))
            advanceUntilIdle()
            val request = list.navRequests.first() as MedicationNavRequest.OpenDetail
            assertEquals(
                "새 약",
                list.state.value.details
                    .getValue(request.medicationId)
                    .name,
            )
        }

    @Test
    fun `저장이 실패하면 값이 남고 다시 시도가 같은 요청을 보낸다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            api.saveError = IOException()
            add.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertTrue(add.state.value.showsSaveFailure)
            assertEquals("새 약", add.state.value.name)
            api.saveError = null
            add.onAction(AddMedicationAction.Retry)
            advanceUntilIdle()
            assertEquals(7, list.state.value.totalCount)
        }

    @Test
    fun `화면을 떠난 뒤 저장이 실패하면 알린다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val add = add(list)
            add.name("새 약")
            api.saveError = ApiError.Server
            add.onAction(AddMedicationAction.Submit(opensDetail = false))
            list.onAction(MedicationListAction.RouteChanged(null))
            advanceUntilIdle()
            assertFalse(add.state.value.showsSaveFailure)
            assertEquals(MedicationNotice.SAVE_FAILED, list.state.value.notice)
        }

    @Test
    fun `서버가 같은 이름이라고 하면 겹침 오류다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val add = add(list())
            add.name("새 약")
            api.saveError = ApiError.MedicationNameDuplicated
            add.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertTrue(add.state.value.isDuplicate)
        }

    @Test
    fun `403, 404, 409는 알림을 정한다 (#27 AC-1)`() =
        runTest(dispatcher) {
            listOf(
                ApiError.Forbidden to MedicationNotice.FORBIDDEN,
                ApiError.NotFound to MedicationNotice.NOT_FOUND,
                ApiError.Conflict(ApiConflict.Stale) to MedicationNotice.STALE,
            ).forEach { (error, notice) ->
                val list = list()
                val add = add(list)
                add.name("새 약")
                api.saveError = error
                add.onAction(AddMedicationAction.Submit(opensDetail = false))
                advanceUntilIdle()
                assertEquals(notice, list.state.value.notice)
            }
        }

    @Test
    fun `처방한 적 있는 약은 메모만 고친다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val edit = add(list, MockData.ID.HEART)
            assertTrue(edit.state.value.isLocked)
            edit.name("다른 이름")
            edit.onAction(AddMedicationAction.SelectUnit(DoseUnit.ML))
            assertEquals("심장약", edit.state.value.name)
            assertEquals(DoseUnit.TABLET, edit.state.value.unit)
            edit.onAction(AddMedicationAction.ChangeMemo("새 메모"))
            edit.onAction(AddMedicationAction.Submit(opensDetail = false))
            advanceUntilIdle()
            assertEquals(
                "새 메모",
                list.state.value.details
                    .getValue(MockData.ID.HEART)
                    .memo,
            )
        }

    @Test
    fun `처방한 적 없는 약은 확인 뒤 지우고 목록으로 돌아간다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            val detail = detail(list, MockData.ID.APOQUEL)
            detail.onAction(MedicationDetailAction.DeleteTapped)
            assertEquals(MedicationDetailDialog.ConfirmDelete("아포퀠 5.4mg"), detail.state.value.dialog)
            detail.onAction(MedicationDetailAction.ConfirmDelete)
            advanceUntilIdle()
            assertNull(list.state.value.details[MockData.ID.APOQUEL])
            assertEquals(MedicationNavRequest.Pop(MedicationRoute.Detail(MockData.ID.APOQUEL)), list.navRequests.first())
        }

    @Test
    fun `처방한 적 있는 약은 지울 수 없다고 알리고 요청하지 않는다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val detail = detail(list(), MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.DeleteTapped)
            assertEquals(MedicationDetailDialog.CannotDelete, detail.state.value.dialog)
            assertEquals(0, api.deleteCount)
        }

    @Test
    fun `가족장이 아니면 삭제 버튼이 없다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val member = MockApiClient(clock, currentMemberId = MockData.ID.SISTER)
            val detail =
                list(member)
                    .state.value.details
                    .getValue(MockData.ID.APOQUEL)
            assertFalse(detail.canDelete)
        }

    @Test
    fun `다른 가족이 지운 약의 상세는 목록으로 돌아가 알린다 (#27 AC-1)`() =
        runTest(dispatcher) {
            val list = list()
            detail(list, MockData.ID.APOQUEL)
            api.mock.deleteMedication(MockData.ID.APOQUEL)
            list.onAction(MedicationListAction.Load)
            advanceUntilIdle()
            assertEquals(MedicationNotice.NOT_FOUND, list.state.value.notice)
            assertEquals(MedicationNavRequest.ToList(MedicationRoute.Detail(MockData.ID.APOQUEL)), list.navRequests.first())
        }
}
