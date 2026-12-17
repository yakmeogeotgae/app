package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MockApiClientRecordTest {
    private suspend fun dose(
        api: MockApiClient,
        id: String,
    ): Dose = api.doses(ID.FAMILY, DesignTime.day).first { it.id == id }

    private fun given(
        by: String,
        at: java.time.Instant,
        kind: DoseRecordKind = DoseRecordKind.GIVEN,
    ) = DoseRecord(kind, by, at, givenAt = null, skipReason = null, canceledAt = null)

    // 먹였어요

    @Test
    fun `기록할 수 있는 복용을 먹였어요로 기록하면 먹임이 되고 누른 사람과 시각이 남는다 (#16 AC-13, DOSE-1·2)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            val dose = api.give(ID.DOSE_HEART_PM, givenAt = null)

            assertEquals(DoseStatus.GIVEN, dose.status)
            assertEquals(ID.TAEPUNG, dose.recordedBy)
            assertEquals(DesignTime.now, dose.recordedAt)
            assertNull(dose.givenAt)
            assertEquals(dose, dose(api, ID.DOSE_HEART_PM))
        }

    @Test
    fun `실제 먹인 시각을 주면 그 값이 남는다 (#16 AC-13, DOSE-13)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            val dose = api.give(ID.DOSE_HEART_PM, givenAt = DesignTime.at(20, 5))

            assertEquals(DesignTime.at(20, 5), dose.givenAt)
            assertEquals(DesignTime.at(20, 5), dose.history.last().givenAt)
        }

    @Test
    fun `놓친 복용도 밤 12시 전에는 먹였어요로 기록한다 (#16 AC-13, DOSE-14)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            assertEquals(DoseStatus.GIVEN, api.give(ID.DOSE_EAR_DROP, givenAt = null).status)
        }

    @Test
    fun `실제 먹인 시각의 경계 - 예정 1시간 전과 지금은 받고, 그 밖은 400이다 (#16 AC-16, DOSE-13)`() =
        runTest {
            val earliest = DesignTime.at(19, 0) // 오후 8시 심장약의 1시간 전
            listOf(
                earliest.minusSeconds(1) to false,
                earliest to true,
                DesignTime.now to true,
                DesignTime.now.plusSeconds(1) to false,
            ).forEach { (givenAt, accepted) ->
                val api = MockApiClient(clock = DesignTime.fixed())
                if (accepted) {
                    assertEquals(givenAt, api.give(ID.DOSE_HEART_PM, givenAt).givenAt)
                } else {
                    expectError(ApiError.BadRequest) { api.give(ID.DOSE_HEART_PM, givenAt) }
                    assertEquals(DoseStatus.PENDING, dose(api, ID.DOSE_HEART_PM).status)
                }
            }
        }

    @Test
    fun `다른 구성원이 먹인 복용을 기록하면 409 이미 기록됨이고 먼저 기록한 사람을 알려 준다 (#16 AC-14, DOSE-3·4)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            val before = dose(api, ID.DOSE_HEART_AM)

            expectError(ApiError.Conflict(ApiConflict.AlreadyRecorded(given(ID.MOM, DesignTime.at(8, 3))))) {
                api.give(ID.DOSE_HEART_AM, givenAt = null)
            }
            assertEquals(before, dose(api, ID.DOSE_HEART_AM))
        }

    @Test
    fun `그사이 다른 구성원이 건너뛴 복용을 기록하면 409 이미 기록됨이고 건너뜀을 알려 준다 (#16 AC-14, DOSE-3·4)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateRecord(ID.DOSE_HEART_PM, by = ID.SISTER, kind = DoseRecordKind.SKIPPED)

            expectError(
                ApiError.Conflict(ApiConflict.AlreadyRecorded(given(ID.SISTER, DesignTime.now, DoseRecordKind.SKIPPED))),
            ) {
                api.give(ID.DOSE_HEART_PM, givenAt = null)
            }
            assertEquals(ID.SISTER, dose(api, ID.DOSE_HEART_PM).recordedBy)
        }

    @Test
    fun `기록할 수 있는 때 밖에서 기록하면 409 그사이 바뀜이다 (#16 AC-15, DOSE-12·14)`() =
        runTest {
            // 오후 10시 신장 영양제는 오후 9시부터 기록한다
            val early = MockApiClient(clock = DesignTime.fixed(DesignTime.at(20, 59, 59)))
            expectError(ApiError.Conflict(ApiConflict.Stale)) { early.give(ID.DOSE_KIDNEY, givenAt = null) }

            val onTime = MockApiClient(clock = DesignTime.fixed(DesignTime.at(21, 0)))
            assertEquals(DoseStatus.GIVEN, onTime.give(ID.DOSE_KIDNEY, givenAt = null).status)

            // 밤 12시가 지나면 놓친 복용도 기록하지 못한다. 목의 시드는 만든 날의 복용이라 시계를 뒤에 옮긴다.
            val clock = MutableClock(DesignTime.now)
            val midnight = MockApiClient(clock = clock)
            clock.set(FamilyCalendar.startOfDay(DesignTime.day.plusDays(1)))
            expectError(ApiError.Conflict(ApiConflict.Stale)) { midnight.give(ID.DOSE_EAR_DROP, givenAt = null) }
        }

    @Test
    fun `이미 기록된 복용에 다른 구성원의 기록을 흉내 내면 409 이미 기록됨이고 기록은 하나다 (DOSE-3)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            expectError(ApiError.Conflict(ApiConflict.AlreadyRecorded(given(ID.MOM, DesignTime.at(8, 3))))) {
                api.simulateRecord(ID.DOSE_HEART_AM, by = ID.DAD, kind = DoseRecordKind.GIVEN)
            }
            assertEquals(1, dose(api, ID.DOSE_HEART_AM).history.size)
        }

    // 건너뛰기

    @Test
    fun `건너뛰면 건너뜀이 되고 사유가 남는다 (DOSE-15)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            val dose = api.skip(ID.DOSE_KIDNEY, reason = "병원에서 쉬래요")

            assertEquals(DoseStatus.SKIPPED, dose.status)
            assertEquals(ID.TAEPUNG, dose.recordedBy)
            assertEquals("병원에서 쉬래요", dose.skipReason)
        }

    @Test
    fun `이미 먹인 복용을 건너뛰면 409 이미 기록됨이다 (#16 AC-14, DOSE-3)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            val before = dose(api, ID.DOSE_JOINT)

            expectError(ApiError.Conflict(ApiConflict.AlreadyRecorded(given(ID.SISTER, DesignTime.at(13, 10))))) {
                api.skip(ID.DOSE_JOINT, reason = null)
            }
            assertEquals(before, dose(api, ID.DOSE_JOINT))
        }

    @Test
    fun `예정한 날 전이나 밤 12시 뒤에 건너뛰면 409 그사이 바뀜이다 (#16 AC-15, DOSE-15)`() =
        runTest {
            // 목의 시드는 만든 날의 복용이라 시계를 뒤에 옮긴다.
            val clock = MutableClock(DesignTime.now)
            val api = MockApiClient(clock = clock)
            val dayStart = FamilyCalendar.startOfDay(DesignTime.day)

            clock.set(dayStart.minusSeconds(1))
            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.skip(ID.DOSE_KIDNEY, reason = null) }

            clock.set(FamilyCalendar.startOfDay(DesignTime.day.plusDays(1)))
            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.skip(ID.DOSE_KIDNEY, reason = null) }

            clock.set(dayStart)
            assertEquals(DoseStatus.SKIPPED, api.skip(ID.DOSE_KIDNEY, reason = null).status)
        }

    // 취소

    @Test
    fun `내 기록을 놓침의 경계 전에 취소하면 아직 먹이지 않음이 되고 흔적이 남는다 (#16 AC-17, DOSE-7·8)`() =
        runTest {
            val clock = MutableClock(DesignTime.now)
            val api = MockApiClient(clock = clock)
            api.give(ID.DOSE_HEART_PM, givenAt = null)
            clock.set(DesignTime.at(21, 0, 59))

            val dose = api.cancelRecord(ID.DOSE_HEART_PM)

            assertEquals(DoseStatus.PENDING, dose.status)
            assertNull(dose.recordedBy)
            assertNull(dose.recordedAt)
            assertEquals(1, dose.history.size)
            assertEquals(DesignTime.at(21, 0, 59), dose.history[0].canceledAt)
        }

    @Test
    fun `내 기록을 놓침의 경계 뒤에 취소하면 놓침이 되고 다시 기록할 수 있다 (#16 AC-17, DOSE-8)`() =
        runTest {
            val clock = MutableClock(DesignTime.now)
            val api = MockApiClient(clock = clock)
            api.skip(ID.DOSE_HEART_PM, reason = null)
            clock.set(DesignTime.at(21, 1))

            val canceled = api.cancelRecord(ID.DOSE_HEART_PM)
            val again = api.give(ID.DOSE_HEART_PM, givenAt = null)

            assertEquals(DoseStatus.MISSED, canceled.status)
            assertEquals(DoseStatus.GIVEN, again.status)
            assertEquals(2, again.history.size)
        }

    @Test
    fun `내 기록을 취소하면 다시 건너뛸 수 있다 (#16 AC-17, DOSE-7·15)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.give(ID.DOSE_HEART_PM, givenAt = null)
            api.cancelRecord(ID.DOSE_HEART_PM)

            val skipped = api.skip(ID.DOSE_HEART_PM, reason = null)

            assertEquals(DoseStatus.SKIPPED, skipped.status)
            assertEquals(2, skipped.history.size)
        }

    @Test
    fun `다른 구성원의 기록을 취소하면 가족장이어도 403이다 (#16 AC-18, DOSE-7)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            expectError(ApiError.Forbidden) { api.cancelRecord(ID.DOSE_JOINT) }
            assertEquals(DoseStatus.GIVEN, dose(api, ID.DOSE_JOINT).status)
        }

    @Test
    fun `밤 12시가 지나면 내 기록도 취소하지 못하고 409 그사이 바뀜이다 (#16 AC-15, DOSE-7)`() =
        runTest {
            val clock = MutableClock(DesignTime.now)
            val api = MockApiClient(clock = clock)
            api.give(ID.DOSE_HEART_PM, givenAt = null)
            clock.set(FamilyCalendar.startOfDay(DesignTime.day.plusDays(1)))

            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.cancelRecord(ID.DOSE_HEART_PM) }
        }

    @Test
    fun `기록이 없는 복용을 취소하면 409 그사이 바뀜이다 (#16 AC-15)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.cancelRecord(ID.DOSE_HEART_PM) }
        }

    @Test
    fun `기록을 취소한 복용은 처방을 끝내면 앞으로의 복용에서 빠진다 (#152, D-158, RX-21)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(DesignTime.at(21, 0)))
            // 오후 10시 신장 영양제를 1시간 전에 기록했다가 취소한다.
            val kidney = api.give(ID.DOSE_KIDNEY, givenAt = null)
            api.cancelRecord(ID.DOSE_KIDNEY)

            api.endPrescription(kidney.prescriptionId)

            assertFalse(api.doses(ID.FAMILY, DesignTime.day).any { it.id == ID.DOSE_KIDNEY })
        }
}
