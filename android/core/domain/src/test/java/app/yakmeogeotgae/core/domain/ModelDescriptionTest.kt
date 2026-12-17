package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant

/** 기록과 복용의 글에 회원 ID와 건너뛴 사유가 나오지 않는다(architecture.md 보안의 기본, #141). */
class ModelDescriptionTest {
    private val record =
        DoseRecord(DoseRecordKind.SKIPPED, "member-secret-7", Instant.EPOCH, null, "토해서 못 먹였어요", null)

    @Test
    fun `기록과 복용의 글에는 회원 ID와 사유가 나오지 않는다`() {
        val dose =
            Dose(
                "dose-1",
                "rx-1",
                "pet-1",
                "med-1",
                Instant.EPOCH,
                1.0,
                DoseStatus.SKIPPED,
                "member-secret-7",
                Instant.EPOCH,
                null,
                "토해서 못 먹였어요",
                listOf(record),
            )
        listOf(record.toString(), dose.toString()).forEach { text ->
            assertFalse(text.contains("member-secret"))
            assertFalse(text.contains("토해서"))
        }
    }
}
