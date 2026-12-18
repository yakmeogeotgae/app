package app.yakmeogeotgae.feature.medication

import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PrescriptionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val clock = Clock.fixed(MockData.designTime, ZoneOffset.UTC)
    private val today = FamilyCalendar.date(MockData.designTime)
    private val text = MedicationText(ApplicationProvider.getApplicationContext())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** 처방 쓰기의 실패를 정할 수 있는 API */
    private class FailingApi(
        val mock: MockApiClient,
    ) : ApiClient by mock {
        var writeError: Exception? = null

        private fun fail() {
            writeError?.let { throw it }
        }

        override suspend fun createPrescription(
            petId: String,
            medicationId: String,
            draft: PrescriptionDraft,
        ): Prescription {
            fail()
            return mock.createPrescription(petId, medicationId, draft)
        }

        override suspend fun updatePrescription(
            prescriptionId: String,
            draft: PrescriptionDraft,
            nextDoseDate: LocalDate?,
        ): Prescription {
            fail()
            return mock.updatePrescription(prescriptionId, draft, nextDoseDate)
        }

        override suspend fun endPrescription(prescriptionId: String) {
            fail()
            mock.endPrescription(prescriptionId)
        }

        override suspend fun reactivatePrescription(
            prescriptionId: String,
            endDate: LocalDate?,
        ) {
            fail()
            mock.reactivatePrescription(prescriptionId, endDate)
        }

        override suspend fun deletePrescription(prescriptionId: String) {
            fail()
            mock.deletePrescription(prescriptionId)
        }
    }

    private val api = FailingApi(MockApiClient(clock))

    /** 화면을 연 채 날이 바뀌는 것을 보려고 시각을 옮길 수 있는 시계 */
    private class MovingClock(
        var now: Instant,
    ) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = now
    }

    private fun TestScope.list(listClock: Clock = clock): MedicationListViewModel {
        val list = MedicationListViewModel(family, MedicationRepository(api), listClock, text)
        list.onAction(MedicationListAction.Load)
        advanceUntilIdle()
        return list
    }

    private fun TestScope.addForm(
        list: MedicationListViewModel,
        medicationId: String,
    ): PrescriptionFormViewModel {
        list.onAction(MedicationListAction.RouteChanged(MedicationRoute.Prescribe(medicationId)))
        return PrescriptionFormViewModel(list, PrescriptionMode.Add(medicationId), FamilyRequestGate(this), text)
    }

    private fun TestScope.editForm(
        list: MedicationListViewModel,
        prescriptionId: String,
    ): PrescriptionFormViewModel {
        list.onAction(MedicationListAction.RouteChanged(MedicationRoute.EditPrescription(prescriptionId)))
        return PrescriptionFormViewModel(list, PrescriptionMode.Edit(prescriptionId), FamilyRequestGate(this), text)
    }

    private fun TestScope.detail(
        list: MedicationListViewModel,
        medicationId: String,
    ): MedicationDetailViewModel {
        list.onAction(MedicationListAction.RouteChanged(MedicationRoute.Detail(medicationId)))
        return MedicationDetailViewModel(list, medicationId, FamilyRequestGate(this))
    }

    private suspend fun TestScope.nav(list: MedicationListViewModel) = withTimeoutOrNull(1) { list.navRequests.first() }

    private fun MedicationListViewModel.prescription(id: String) = state.value.snapshot?.prescription(id)

    private fun time(
        hour: Int,
        minute: Int = 0,
    ) = LocalTime.of(hour, minute)

    @Test
    fun `처음 값은 오전 8시 1, 오늘, 먹고 있지 않은 반려동물이다 (#26 AC-1, AC-2)`() =
        runTest(dispatcher) {
            val state = addForm(list(), MockData.ID.JOINT).state.value
            assertEquals(MockData.ID.BORI, state.petId)
            assertEquals(MockData.ID.RX_JOINT, state.pets.first { it.id == MockData.ID.KONGI }.ongoingId)
            assertEquals(listOf(DoseTime(time(8), 1.0)), state.slots)
            assertEquals(today, state.startDate)
            assertNull(state.endDate)
            assertFalse(state.pets.any { it.id == MockData.ID.CHOCO })
        }

    @Test
    fun `며칠마다 처방을 저장하면 알리고 다음 날짜를 보낸다 (#26 AC-9~11)`() =
        runTest(dispatcher) {
            val list = list()
            val form = editForm(list, MockData.ID.RX_EAR_DROP)
            assertEquals("보리", form.state.value.petName)
            assertEquals(PrescriptionRepeatKind.EVERY_N_DAYS, form.state.value.kind)
            val next = form.state.value.nextDoseDate
            assertTrue(next > today)

            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()

            assertEquals(MedicationNotice.PrescriptionSaved, list.state.value.notice)
            assertEquals(next, list.prescription(MockData.ID.RX_EAR_DROP)?.intervalStartDate)
        }

    @Test
    fun `시작일을 뒤로 옮기면 앞선 끝나는 날을 비우고 시각을 고치면 양은 남는다 (#26 AC-4, AC-6)`() =
        runTest(dispatcher) {
            val form = addForm(list(), MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.PickEnd(today))
            form.onAction(PrescriptionFormAction.PickStart(today.plusDays(1)))
            assertNull(form.state.value.endDate)
            form.onAction(PrescriptionFormAction.SetAmount(time(8), 2.0))
            form.onAction(PrescriptionFormAction.ConfirmTime(time(9), time(8)))
            assertEquals(listOf(DoseTime(time(9), 2.0)), form.state.value.slots)
        }

    @Test
    fun `같은 시각은 넣지 않고 시각은 이른 순서이며 마지막 시각은 남는다 (#26 AC-4)`() =
        runTest(dispatcher) {
            val form = addForm(list(), MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.ConfirmTime(time(7), null))
            assertEquals(
                listOf(time(7), time(8)),
                form.state.value.slots
                    .map { it.time },
            )
            form.onAction(PrescriptionFormAction.OpenTime(null))
            form.onAction(PrescriptionFormAction.ConfirmTime(time(8), null))
            assertEquals(time(8), form.state.value.timeError)
            assertEquals(2, form.state.value.slots.size)
            form.onAction(PrescriptionFormAction.RemoveTime(time(7)))
            form.onAction(PrescriptionFormAction.RemoveTime(time(8)))
            assertEquals(1, form.state.value.slots.size)
        }

    @Test
    fun `요일이 없으면 걸 수 없다 (#26 AC-3)`() =
        runTest(dispatcher) {
            val form = addForm(list(), MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.SelectKind(PrescriptionRepeatKind.WEEKDAYS))
            assertFalse(form.state.value.canSubmit)
            form.onAction(PrescriptionFormAction.ToggleWeekday(Weekday.FRIDAY))
            assertTrue(form.state.value.canSubmit)
            assertEquals(RepeatRule.Weekdays(listOf(Weekday.FRIDAY)), form.state.value.rule)
        }

    @Test
    fun `먹는 중인 칩을 누르면 처방 보기로 걸기 화면을 D6로 바꾼다 (#26 AC-2)`() =
        runTest(dispatcher) {
            val list = list()
            val form = addForm(list, MockData.ID.JOINT)
            form.onAction(
                PrescriptionFormAction.SelectPet(
                    form.state.value.pets
                        .first { it.id == MockData.ID.KONGI },
                ),
            )
            assertEquals(MockData.ID.BORI, form.state.value.petId)
            assertEquals(
                PrescriptionDialog.AlreadyActive("콩이", "관절 영양제", MockData.ID.RX_JOINT),
                form.state.value.dialog,
            )
            form.onAction(PrescriptionFormAction.ShowPrescription(MockData.ID.RX_JOINT))
            assertEquals(
                MedicationNavRequest.Replace(
                    MedicationRoute.Prescribe(MockData.ID.JOINT),
                    MedicationRoute.EditPrescription(MockData.ID.RX_JOINT),
                ),
                nav(list),
            )
        }

    @Test
    fun `오늘 먹인 약이면 시작일이 내일이다 (#26 AC-7)`() =
        runTest(dispatcher) {
            api.mock.endPrescription(MockData.ID.RX_EYE_DROP)
            val form = addForm(list(), MockData.ID.EYE_DROP)
            form.onAction(
                PrescriptionFormAction.SelectPet(
                    form.state.value.pets
                        .first { it.id == MockData.ID.BORI },
                ),
            )
            assertEquals(DoseRecordKind.GIVEN, form.state.value.handledToday)
            assertEquals(today.plusDays(1), form.state.value.startDate)
        }

    @Test
    fun `걸면 화면을 닫고 처방이 생긴다 (#26 AC-8)`() =
        runTest(dispatcher) {
            val list = list()
            val form = addForm(list, MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()
            assertEquals(MedicationNavRequest.Pop(MedicationRoute.Prescribe(MockData.ID.APOQUEL)), nav(list))
            assertTrue(
                list.state.value.snapshot!!
                    .isPrescribed(MockData.ID.APOQUEL),
            )
        }

    @Test
    fun `저장이 실패하면 적은 값이 남고 화면에 있다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            val form = addForm(list, MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.SetAmount(time(8), 2.0))
            api.writeError = ApiError.Server
            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()
            assertEquals(PrescriptionDialog.SaveFailure, form.state.value.dialog)
            assertEquals(
                2.0,
                form.state.value.slots
                    .single()
                    .amount,
                0.0,
            )
            assertFalse(form.state.value.isSubmitting)
            assertNull(nav(list))
        }

    @Test
    fun `화면을 떠난 뒤의 저장 실패는 알림으로 남는다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            val form = addForm(list, MockData.ID.APOQUEL)
            api.writeError = ApiError.Server
            form.onAction(PrescriptionFormAction.Submit)
            list.onAction(MedicationListAction.RouteChanged(null))
            advanceUntilIdle()
            assertNull(form.state.value.dialog)
            assertEquals(MedicationNotice.SaveFailed, list.state.value.notice)
        }

    @Test
    fun `걸기가 거절되면 다시 시도 대신 알린다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val changes = listOf(MockData.ID.RX_KIDNEY, MockData.ID.RX_EAR_DROP, MockData.ID.RX_EYE_DROP).iterator()
            listOf(
                Triple(ApiError.Forbidden, MedicationNotice.Forbidden, false),
                Triple(ApiError.NotFound, MedicationNotice.PetNotFound, true),
                Triple(ApiError.Conflict(ApiConflict.Stale), MedicationNotice.PrescriptionStale, true),
            ).forEach { (error, notice, closes) ->
                val list = list()
                val form = addForm(list, MockData.ID.APOQUEL)
                // 다시 불러오면 보이는 서버의 변경
                val changed = changes.next()
                api.mock.endPrescription(changed)
                api.writeError = error
                form.onAction(PrescriptionFormAction.Submit)
                advanceUntilIdle()
                assertNotNull(list.prescription(changed)?.endedAt)
                assertNull(form.state.value.dialog)
                assertEquals(notice, list.state.value.notice)
                assertEquals(closes, nav(list) != null)
            }
        }

    @Test
    fun `지워진 처방을 저장하면 알리고 닫는다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            val form = editForm(list, MockData.ID.RX_KIDNEY)
            api.writeError = ApiError.NotFound
            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()
            assertEquals(MedicationNotice.PrescriptionNotFound, list.state.value.notice)
            assertNotNull(nav(list))
        }

    @Test
    fun `끝내면 되돌리기 알림을 남기고 되돌리면 내일부터다 (#26 AC-12)`() =
        runTest(dispatcher) {
            val list = list()
            val form = editForm(list, MockData.ID.RX_KIDNEY)
            form.onAction(PrescriptionFormAction.ConfirmEnd)
            advanceUntilIdle()
            assertEquals(MedicationNotice.PrescriptionEnded("콩이", MockData.ID.RX_KIDNEY), list.state.value.notice)
            list.onAction(MedicationListAction.Restart(MockData.ID.RX_KIDNEY))
            advanceUntilIdle()
            assertEquals(today.plusDays(1), list.prescription(MockData.ID.RX_KIDNEY)?.startDate)
        }

    @Test
    fun `되돌리기가 거절되거나 실패하면 알리고 끝난 채다 (#26 AC-16)`() =
        runTest(dispatcher) {
            api.mock.endPrescription(MockData.ID.RX_KIDNEY)
            val list = list()
            listOf(
                ApiError.Forbidden to MedicationNotice.Forbidden,
                ApiError.NotFound to MedicationNotice.PrescriptionNotFound,
                ApiError.Conflict(ApiConflict.Stale) to MedicationNotice.PrescriptionStale,
                ApiError.Server to MedicationNotice.SaveFailed,
            ).forEach { (error, notice) ->
                api.writeError = error
                list.onAction(MedicationListAction.Restart(MockData.ID.RX_KIDNEY))
                advanceUntilIdle()
                assertEquals(notice, list.state.value.notice)
                assertNotNull(list.prescription(MockData.ID.RX_KIDNEY)?.endedAt)
            }
        }

    @Test
    fun `끝내기나 삭제가 실패하면 다시 시도가 같은 동작을 한다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            // 지난 복용(#32)에 기록이 없는 처방은 신장 영양제뿐이라 삭제는 그 처방으로 한다(RX-20).
            val ending = editForm(list, MockData.ID.RX_EAR_DROP)
            api.writeError = ApiError.Server
            ending.onAction(PrescriptionFormAction.ConfirmEnd)
            advanceUntilIdle()
            assertEquals(PrescriptionDialog.SaveFailure, ending.state.value.dialog)
            api.writeError = null
            ending.onAction(PrescriptionFormAction.Retry)
            advanceUntilIdle()
            assertNotNull(list.prescription(MockData.ID.RX_EAR_DROP)?.endedAt)

            val deleting = editForm(list, MockData.ID.RX_KIDNEY)
            api.writeError = ApiError.Server
            deleting.onAction(PrescriptionFormAction.ConfirmDelete)
            advanceUntilIdle()
            api.writeError = null
            deleting.onAction(PrescriptionFormAction.Retry)
            advanceUntilIdle()
            assertNull(list.prescription(MockData.ID.RX_KIDNEY))
        }

    @Test
    fun `기록이 있는 처방은 삭제를 묻지 않는다 (#26 AC-14, AC-15)`() =
        runTest(dispatcher) {
            val list = list()
            val locked = editForm(list, MockData.ID.RX_HEART)
            locked.onAction(PrescriptionFormAction.DeleteTapped)
            assertNull(locked.state.value.dialog)
            val form = editForm(list, MockData.ID.RX_KIDNEY)
            form.onAction(PrescriptionFormAction.DeleteTapped)
            assertEquals(PrescriptionDialog.ConfirmDelete, form.state.value.dialog)
        }

    @Test
    fun `끝난 처방을 다시 먹이면 앞선 끝나는 날을 비운다 (#26 AC-13)`() =
        runTest(dispatcher) {
            val list = list()
            val detail = detail(list, MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.RestartTapped(MockData.ID.RX_HEART_ENDED))
            assertTrue(
                detail.state.value.restart!!
                    .clearedEnd,
            )
            detail.onAction(MedicationDetailAction.ConfirmRestart)
            advanceUntilIdle()
            assertEquals(today.plusDays(1), list.prescription(MockData.ID.RX_HEART_ENDED)?.startDate)
        }

    @Test
    fun `0시가 지나 종료일이 새 시작일보다 앞서면 보내지 않고 비운 시트를 보인다 (#159, RX-8)`() =
        runTest(dispatcher) {
            val moving = MovingClock(MockData.designTime)
            val list = list(moving)
            val detail = detail(list, MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.RestartTapped(MockData.ID.RX_HEART_ENDED))
            detail.onAction(MedicationDetailAction.SetRestartEnd(today.plusDays(1)))
            moving.now = MockData.designTime.plusSeconds(24 * 60 * 60)

            detail.onAction(MedicationDetailAction.ConfirmRestart)
            advanceUntilIdle()

            val restart = detail.state.value.restart!!
            assertNull(restart.endDate)
            assertTrue(restart.clearedEnd)
            assertFalse(detail.state.value.isRestarting)
        }

    @Test
    fun `0시가 지나도 종료일이 새 시작일과 같으면 보낸다 (#159, RX-8)`() = restartAfterMidnightSends(daysAfterToday = 2)

    @Test
    fun `0시가 지나도 종료일이 새 시작일보다 뒤면 보낸다 (#159, RX-8)`() = restartAfterMidnightSends(daysAfterToday = 3)

    private fun restartAfterMidnightSends(daysAfterToday: Long) =
        runTest(dispatcher) {
            val moving = MovingClock(MockData.designTime)
            val list = list(moving)
            val detail = detail(list, MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.RestartTapped(MockData.ID.RX_HEART_ENDED))
            detail.onAction(MedicationDetailAction.SetRestartEnd(today.plusDays(daysAfterToday)))
            moving.now = MockData.designTime.plusSeconds(24 * 60 * 60)

            detail.onAction(MedicationDetailAction.ConfirmRestart)
            assertNull(detail.state.value.restart)
            advanceUntilIdle()
        }

    @Test
    fun `진행 중인 같은 약이 있으면 다시 먹이기 대신 알린다 (#26 AC-13)`() =
        runTest(dispatcher) {
            api.mock.endPrescription(MockData.ID.RX_HEART)
            api.mock.createPrescription(
                MockData.ID.KONGI,
                MockData.ID.HEART,
                PrescriptionDraft(RepeatRule.Daily, listOf(DoseTime(time(8), 1.0)), today, null),
            )
            val detail = detail(list(), MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.RestartTapped(MockData.ID.RX_HEART))
            assertNull(detail.state.value.restart)
            assertTrue(detail.state.value.dialog is MedicationDetailDialog.AlreadyActive)
        }

    @Test
    fun `다시 먹이기가 실패하면 다시 시도하고 거절되면 알린다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            val detail = detail(list, MockData.ID.HEART)
            detail.onAction(MedicationDetailAction.RestartTapped(MockData.ID.RX_HEART_ENDED))
            api.writeError = ApiError.Server
            detail.onAction(MedicationDetailAction.ConfirmRestart)
            advanceUntilIdle()
            assertEquals(MedicationDetailDialog.RestartFailure, detail.state.value.dialog)
            listOf(
                ApiError.Forbidden to MedicationNotice.Forbidden,
                ApiError.NotFound to MedicationNotice.PrescriptionNotFound,
                ApiError.Conflict(ApiConflict.Stale) to MedicationNotice.PrescriptionStale,
            ).forEach { (error, notice) ->
                api.writeError = error
                detail.onAction(MedicationDetailAction.ConfirmRestart)
                advanceUntilIdle()
                assertNull(detail.state.value.dialog)
                assertEquals(notice, list.state.value.notice)
            }
        }

    @Test
    fun `화면을 연 채 날이 바뀌면 달력의 오늘이 바뀌고 지난 날짜로는 걸지 않는다 (#26 AC-6)`() =
        runTest(dispatcher) {
            val moving = MovingClock(MockData.designTime)
            val list = list(moving)
            val form = addForm(list, MockData.ID.APOQUEL)
            moving.now = MockData.designTime.plusSeconds(24 * 60 * 60)
            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()
            assertTrue(form.state.value.showsPastDateError)
            assertFalse(
                list.state.value.snapshot!!
                    .isPrescribed(MockData.ID.APOQUEL),
            )
            form.onAction(PrescriptionFormAction.OpenSheet(PrescriptionSheetKind.StartDate))
            assertEquals(today.plusDays(1), form.state.value.today)
            form.onAction(PrescriptionFormAction.PickStart(today.plusDays(1)))
            assertFalse(form.state.value.showsPastDateError)
        }

    @Test
    fun `며칠마다의 일수는 2일과 365일 밖으로 가지 않는다 (#26 AC-3)`() =
        runTest(dispatcher) {
            val form = addForm(list(), MockData.ID.APOQUEL)

            fun change(delta: Int): Int {
                form.onAction(PrescriptionFormAction.ChangeInterval(delta))
                return form.state.value.interval
            }
            assertEquals(2, change(-1))
            assertEquals(3, change(1))
            assertEquals(364, change(361))
            assertEquals(365, change(366 - 364))
            assertEquals(364, change(-1))
            assertEquals(365, change(1))
        }

    @Test
    fun `다른 가족이 지운 처방의 화면에 있으면 알리고 닫는다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            editForm(list, MockData.ID.RX_KIDNEY)
            api.mock.deletePrescription(MockData.ID.RX_KIDNEY)
            list.onAction(MedicationListAction.Load)
            advanceUntilIdle()
            assertEquals(MedicationNotice.PrescriptionNotFound, list.state.value.notice)
            assertEquals(MedicationNavRequest.Pop(MedicationRoute.EditPrescription(MockData.ID.RX_KIDNEY)), nav(list))
        }

    @Test
    fun `걸려던 약이 지워졌으면 약 목록으로 돌아간다 (#26 AC-16)`() =
        runTest(dispatcher) {
            val list = list()
            val form = addForm(list, MockData.ID.APOQUEL)
            api.mock.deleteMedication(MockData.ID.APOQUEL)
            form.onAction(PrescriptionFormAction.Submit)
            advanceUntilIdle()
            assertEquals(MedicationNotice.NotFound, list.state.value.notice)
        }
}
