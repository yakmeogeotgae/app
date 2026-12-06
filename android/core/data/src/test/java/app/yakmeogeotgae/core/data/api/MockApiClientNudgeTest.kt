package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MockApiClientNudgeTest {
    // 잔소리

    @Test
    fun `나를 뺀 구성원에게 잔소리를 보낸다 (#16 AC-19, NOTI-4)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            val result = api.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD, ID.MOM), "약 주세요")

            assertEquals(NudgeResult(sentTo = listOf(ID.DAD, ID.MOM), waiting = emptyList()), result)
        }

    @Test
    fun `10분 안에 받은 사람은 빼고 보내고 남은 초를 알려 준다 (#16 AC-19, NOTI-16)`() =
        runTest {
            val clock = MutableClock(DesignTime.at(20, 5))
            val sister = MockApiClient(clock = clock, currentMemberId = ID.SISTER)
            sister.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD), "약 주세요")
            clock.set(DesignTime.at(20, 14, 59))

            val result = sister.nudge(ID.DOSE_EAR_DROP, listOf(ID.DAD, ID.MOM), "약 주세요")

            assertEquals(NudgeResult(sentTo = listOf(ID.MOM), waiting = listOf(NudgeWait(ID.DAD, 1))), result)
        }

    @Test
    fun `받는 사람이 모두 대기 중이면 429이고 사람마다 남은 초를 준다 (#16 AC-19, NOTI-16)`() =
        runTest {
            val clock = MutableClock(DesignTime.at(20, 5))
            val api = MockApiClient(clock = clock)
            api.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD, ID.MOM), "약 주세요")
            clock.set(DesignTime.at(20, 10))

            expectError(ApiError.NudgeCooldown(listOf(NudgeWait(ID.DAD, 300), NudgeWait(ID.MOM, 300)))) {
                api.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD, ID.MOM), "약 주세요")
            }

            clock.set(DesignTime.at(20, 15))
            assertEquals(listOf(ID.DAD), api.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD), "약 주세요").sentTo)
        }

    @Test
    fun `예정 시각 전의 복용에 잔소리를 보내면 409 그사이 바뀜이다 (#16 AC-20, NOTI-4)`() =
        runTest {
            val before = MockApiClient(clock = DesignTime.fixed(DesignTime.at(19, 59, 59)))
            expectError(ApiError.Conflict(ApiConflict.Stale)) { before.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD), "약 주세요") }

            val onTime = MockApiClient(clock = DesignTime.fixed(DesignTime.at(20, 0)))
            assertEquals(listOf(ID.DAD), onTime.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD), "약 주세요").sentTo)
        }

    @Test
    fun `이미 먹였거나 건너뛴 복용에 잔소리를 보내면 409 그사이 바뀜이다 (#16 AC-20, NOTI-4)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateRecord(ID.DOSE_EAR_DROP, by = ID.MOM, kind = DoseRecordKind.SKIPPED)

            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.nudge(ID.DOSE_HEART_AM, listOf(ID.DAD), "약 주세요") }
            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.nudge(ID.DOSE_EAR_DROP, listOf(ID.DAD), "약 주세요") }
        }

    @Test
    fun `받는 사람에 나를 넣거나 아무도 고르지 않거나 가족이 아닌 사람이나 같은 사람을 두 번 넣으면 400이다 (#16 AC-21, NOTI-4)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            expectError(ApiError.BadRequest) { api.nudge(ID.DOSE_HEART_PM, listOf(ID.TAEPUNG, ID.DAD), "약 주세요") }
            expectError(ApiError.BadRequest) { api.nudge(ID.DOSE_HEART_PM, emptyList(), "약 주세요") }
            expectError(ApiError.BadRequest) { api.nudge(ID.DOSE_HEART_PM, listOf("member-none"), "약 주세요") }
            expectError(ApiError.BadRequest) { api.nudge(ID.DOSE_HEART_PM, listOf(ID.DAD, ID.DAD), "약 주세요") }
        }

    // 약 삭제

    @Test
    fun `가족장이 아닌 회원이 약을 삭제하면 403이다 (#16 AC-22, RX-18)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), currentMemberId = ID.SISTER)

            expectError(ApiError.Forbidden) { api.deleteMedication(ID.APOQUEL) }
            assertEquals(6, api.medications(ID.FAMILY).size)
        }

    @Test
    fun `가족장이 처방한 적이 없는 약을 삭제하면 목록에서 빠진다 (#16 AC-23, RX-19)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            api.deleteMedication(ID.APOQUEL)

            val ids = api.medications(ID.FAMILY).map { it.id }
            assertFalse(ID.APOQUEL in ids)
            assertEquals(5, ids.size)
        }

    @Test
    fun `처방한 적이 있는 약을 삭제하면 409 그사이 바뀜이다 (#16 AC-23, RX-19)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())

            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.deleteMedication(ID.HEART) }
            assertEquals(6, api.medications(ID.FAMILY).size)
        }
}
