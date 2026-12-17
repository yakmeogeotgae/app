package app.yakmeogeotgae.core.domain.push

import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/** 푸시의 데이터(백엔드 spec 194~196). 값은 모두 문자열이고, 화면을 열기 전에 서버 값으로 다시 확인한다(ADR-0010). iOS `PushPayload`와 같다. */
data class PushPayload(
    val kind: Kind,
    val familyId: String,
    val scheduledAt: Instant? = null,
    /** 복용이 하나일 때만 있다 */
    val doseId: String? = null,
) {
    enum class Kind(
        val type: String,
    ) {
        DOSE_DUE("DOSE_DUE"),
        DOSE_MISSED("DOSE_MISSED"),
        DOSE_GIVEN("DOSE_GIVEN"),
        NUDGE("NUDGE"),

        /** 모르는 종류. 그 가족의 오늘 화면을 연다 */
        OTHER(""),
    }

    companion object {
        /** `familyId`가 없으면 열 화면이 없어 null이다 */
        fun of(data: Map<String, String?>): PushPayload? {
            val familyId = data["familyId"]?.takeIf { it.isNotEmpty() } ?: return null
            return PushPayload(
                kind = Kind.entries.firstOrNull { it != Kind.OTHER && it.type == data["type"] } ?: Kind.OTHER,
                familyId = familyId,
                scheduledAt = data["scheduledAt"]?.let(::parseTime),
                doseId = data["doseId"],
            )
        }

        /** 오프셋 없는 서울 시각 */
        private fun parseTime(text: String): Instant? =
            try {
                val time = LocalDateTime.parse(text)
                FamilyCalendar.instant(time.toLocalDate(), time.toLocalTime())
            } catch (_: DateTimeParseException) {
                null
            }
    }
}
