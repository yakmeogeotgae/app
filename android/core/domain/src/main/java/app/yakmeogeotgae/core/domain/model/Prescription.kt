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
)

/** 종료하지 않았고, 끝나는 날이 없거나 [today](가족 시간대)나 그 뒤다(RX-6, RX-13). */
fun Prescription.isOngoing(today: LocalDate): Boolean = endedAt == null && (endDate?.let { it >= today } ?: true)
