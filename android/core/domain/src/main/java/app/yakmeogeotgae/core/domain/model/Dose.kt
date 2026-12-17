@file:UseSerializers(ServerDateTimeSerializer::class, LocalDateSerializer::class, LocalTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 기록의 종류. */
@Serializable
enum class DoseRecordKind { GIVEN, SKIPPED }

/** 사람이 복용에 남긴 먹임이나 건너뛰기. 취소한 기록도 `canceledAt`과 함께 남는다(DOSE-7). */
@Serializable
data class DoseRecord(
    val kind: DoseRecordKind,
    val memberId: String,
    val recordedAt: Instant,
    val givenAt: Instant?,
    val skipReason: String?,
    val canceledAt: Instant?,
) {
    /** 회원 ID와 건너뛴 사유를 로그에 남기지 않는다(architecture.md 보안의 기본). iOS `description`과 같다. */
    override fun toString(): String = "DoseRecord($kind)"
}

/** 처방에 따라 예정 시각에 먹이는 한 번. 반려동물마다 따로다(DOSE-9). */
@Serializable
data class Dose(
    val id: String,
    val prescriptionId: String,
    val petId: String,
    val medicationId: String,
    val scheduledAt: Instant,
    /** 이 복용의 양. 처방의 양을 바꿔도 지난 복용은 그대로다(RX-14). */
    val amount: Double,
    val status: DoseStatus,
    /** 지금 기록의 회원. 기록이 없으면 null이다. */
    val recordedBy: String?,
    val recordedAt: Instant?,
    val givenAt: Instant?,
    val skipReason: String?,
    /** 취소한 것을 포함한 기록, 오래된 것부터. */
    val history: List<DoseRecord>,
) {
    /** 취소하지 않은 기록. 많아야 하나다(DOSE-3, R-MED-11). */
    val activeRecord: DoseRecord?
        get() = history.lastOrNull { it.canceledAt == null }

    override fun toString(): String = "Dose($status)"
}
