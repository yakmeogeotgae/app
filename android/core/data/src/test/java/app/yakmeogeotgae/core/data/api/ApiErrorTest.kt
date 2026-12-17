package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorTest {
    @Test
    fun `오류의 글에는 투약 기록, 건너뛴 사유, 회원 ID가 없다 (architecture 보안의 기본)`() {
        val record = DoseRecord(DoseRecordKind.SKIPPED, "member-sister", DesignTime.now, null, "병원에서 쉬래요", null)

        val conflict = ApiError.Conflict(ApiConflict.AlreadyRecorded(record)).toString()
        val cooldown = ApiError.NudgeCooldown(listOf(NudgeWait("member-dad", 300))).toString()

        assertEquals("ApiError.Conflict(AlreadyRecorded)", conflict)
        assertEquals("ApiError.NudgeCooldown(1)", cooldown)
    }

    @Test
    fun `충돌 값만 글로 만들어도 투약 기록과 회원 ID가 없다 iOS와 같다 #46`() {
        val record = DoseRecord(DoseRecordKind.SKIPPED, "member-sister", DesignTime.now, null, "병원에서 쉬래요", null)

        val text = ApiConflict.AlreadyRecorded(record).toString()

        assertEquals("AlreadyRecorded", text)
    }

    @Test
    fun `잔소리 대기의 글에는 회원 ID가 없다 (#141)`() {
        val text = NudgeWait("member-dad", 300).toString()

        assertEquals("NudgeWait(remainingSeconds=300)", text)
    }

    @Test
    fun `값이 없는 오류는 여러 번 던져도 suppressed 목록이 쌓이지 않는다`() {
        ApiError.NotFound.addSuppressed(IllegalStateException())

        assertTrue(ApiError.NotFound.suppressed.isEmpty())
    }
}
