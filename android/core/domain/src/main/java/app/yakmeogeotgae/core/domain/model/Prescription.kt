@file:UseSerializers(ServerDateTimeSerializer::class, LocalDateSerializer::class, LocalTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** 처방의 하루 중 복용 시각과 그 시각의 양(RX-11, RX-15). */
@Serializable
data class DoseTime(
    val time: LocalTime,
    val amount: Double,
)

/** 반려동물에게 건 약. 종료한 처방은 `endedAt`이 있다. */
@Serializable
data class Prescription(
    val id: String,
    val petId: String,
    val medicationId: String,
    val repeat: RepeatRule,
    val times: List<DoseTime>,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val endedAt: Instant?,
    /** 취소하지 않은 먹임이나 건너뛰기 기록이 있는지(RX-20). 서버가 주지 않으면 null이다. */
    val hasRecords: Boolean? = null,
    /** 며칠마다를 세는 기준일(RX-14). 없으면 시작일이다. */
    val intervalStartDate: LocalDate? = null,
    /** 서버는 끝낸 시각을 주지 않아 시각과 따로 둔다(#44) */
    val ended: Boolean? = null,
) {
    /** 며칠마다를 세는 기준일 */
    val isEnded: Boolean get() = ended ?: (endedAt != null)

    val anchorDate: LocalDate get() = intervalStartDate ?: startDate
}

/** 종료하지 않았고, 끝나는 날이 없거나 [today](가족 시간대)나 그 뒤다(RX-6, RX-13). */
fun Prescription.isOngoing(today: LocalDate): Boolean = !isEnded && (endDate?.let { it >= today } ?: true)
