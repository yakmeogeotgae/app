package app.yakmeogeotgae.core.data.medication

import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class PrescriptionRepositoryTest {
    private val api = MockApiClient(Clock.fixed(MockData.designTime, ZoneOffset.UTC))
    private val repository = MedicationRepository(api)
    private val today = FamilyCalendar.date(MockData.designTime)

    private fun draft(
        repeat: RepeatRule = RepeatRule.Daily,
        times: List<Pair<Int, Double>> = listOf(8 to 1.0, 22 to 1.0),
        start: LocalDate = today,
        end: LocalDate? = null,
    ) = PrescriptionDraft(repeat, times.map { DoseTime(LocalTime.of(it.first, 0), it.second) }, start, end)

    private suspend fun snapshot() = repository.load(MockData.ID.FAMILY, today)

    private suspend fun doses(day: LocalDate) = api.doses(MockData.ID.FAMILY, day)

    private suspend fun rejects(
        expected: AppError,
        block: suspend () -> Unit,
    ) {
        val error = runCatching { block() }.exceptionOrNull()
        assertEquals(expected, error)
    }

    @Test
    fun `처방을 걸면 지금 뒤의 시각만 오늘 복용이 된다 (RX-12)`() =
        runTest {
            val outcome = repository.prescribe(MockData.ID.KONGI, MockData.ID.APOQUEL, draft())
            assertEquals(PrescriptionSaveOutcome.SAVED, outcome)
            val scheduled = doses(today).filter { it.medicationId == MockData.ID.APOQUEL }.map { it.scheduledAt }
            assertEquals(listOf(FamilyCalendar.instant(today, LocalTime.of(22, 0))), scheduled)
        }

    @Test
    fun `지난 시작일과 시작일보다 앞인 끝나는 날은 거절한다 (RX-12, RX-13)`() =
        runTest {
            rejects(AppError.Server) {
                repository.prescribe(MockData.ID.KONGI, MockData.ID.APOQUEL, draft(start = today.minusDays(1)))
            }
            rejects(AppError.Server) {
                repository.prescribe(MockData.ID.KONGI, MockData.ID.APOQUEL, draft(start = today.plusDays(1), end = today))
            }
        }

    @Test
    fun `다음에 먹일 날은 내일부터다 (RX-14)`() =
        runTest {
            listOf(-1L, 0L).forEach { offset ->
                rejects(AppError.Server) {
                    repository.updatePrescription(MockData.ID.RX_KIDNEY, draft(RepeatRule.EveryNDays(2)), today.plusDays(offset))
                }
            }
            repository.updatePrescription(MockData.ID.RX_KIDNEY, draft(RepeatRule.EveryNDays(2)), today.plusDays(1))
        }

    @Test
    fun `며칠마다는 2일부터다 (RX-11)`() =
        runTest {
            rejects(AppError.Server) {
                repository.prescribe(MockData.ID.KONGI, MockData.ID.APOQUEL, draft(RepeatRule.EveryNDays(1)))
            }
            assertEquals(
                PrescriptionSaveOutcome.SAVED,
                repository.prescribe(MockData.ID.KONGI, MockData.ID.APOQUEL, draft(RepeatRule.EveryNDays(2))),
            )
        }

    @Test
    fun `진행 중인 같은 약은 걸지 못한다 (RX-17)`() =
        runTest {
            val outcome = repository.prescribe(MockData.ID.KONGI, MockData.ID.HEART, draft())
            assertEquals(PrescriptionSaveOutcome.ALREADY_ACTIVE, outcome)
        }

    @Test
    fun `고친 시각과 양은 내일부터다 (RX-14, D-160)`() =
        runTest {
            val before = doses(today).first { it.prescriptionId == MockData.ID.RX_KIDNEY }
            repository.updatePrescription(MockData.ID.RX_KIDNEY, draft(times = listOf(21 to 3.0)), null)
            assertEquals(before, doses(today).first { it.prescriptionId == MockData.ID.RX_KIDNEY })
            val tomorrows = doses(today.plusDays(1)).filter { it.prescriptionId == MockData.ID.RX_KIDNEY }
            assertEquals(listOf(3.0), tomorrows.map { it.amount })
        }

    @Test
    fun `끝내면 지난 시각의 복용은 남고 뒤의 복용은 없어진다 (RX-21)`() =
        runTest {
            repository.endPrescription(MockData.ID.RX_KIDNEY)
            val ids = doses(today).map { it.id }
            assertTrue(MockData.ID.DOSE_KIDNEY !in ids)
            assertTrue(MockData.ID.DOSE_HEART_AM in ids)
            assertNotNull(snapshot().prescription(MockData.ID.RX_KIDNEY)?.endedAt)
        }

    @Test
    fun `다시 먹이면 내일이 시작일이고 지난 끝나는 날은 없다 (RX-8)`() =
        runTest {
            assertEquals(
                PrescriptionSaveOutcome.SAVED,
                repository.reactivatePrescription(MockData.ID.RX_HEART_ENDED, null),
            )
            val prescription = snapshot().prescription(MockData.ID.RX_HEART_ENDED)!!
            assertEquals(today.plusDays(1), prescription.startDate)
            assertNull(prescription.endDate)
            assertNull(prescription.endedAt)
        }

    @Test
    fun `기록이 있는 처방은 삭제하지 못하고 없는 처방은 삭제한다 (RX-20)`() =
        runTest {
            val loaded = snapshot()
            assertEquals(true, loaded.prescription(MockData.ID.RX_HEART)?.hasRecords)
            assertEquals(false, loaded.prescription(MockData.ID.RX_KIDNEY)?.hasRecords)
            val error = runCatching { repository.deletePrescription(MockData.ID.RX_HEART) }.exceptionOrNull()
            assertTrue(error is AppError.Conflict)
            repository.deletePrescription(MockData.ID.RX_KIDNEY)
            assertNull(snapshot().prescription(MockData.ID.RX_KIDNEY))
        }

    @Test
    fun `오늘 먹인 약은 먹임이다 (RX-12)`() =
        runTest {
            val loaded = snapshot()
            assertEquals(DoseRecordKind.GIVEN, loaded.handledToday(MockData.ID.BORI, MockData.ID.EYE_DROP))
            assertNull(loaded.handledToday(MockData.ID.KONGI, MockData.ID.KIDNEY))
        }
}
