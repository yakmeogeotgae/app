package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 요일. JSON은 `MON` … `SUN`이다. */
@Serializable
enum class Weekday {
    @SerialName("MON")
    MONDAY,

    @SerialName("TUE")
    TUESDAY,

    @SerialName("WED")
    WEDNESDAY,

    @SerialName("THU")
    THURSDAY,

    @SerialName("FRI")
    FRIDAY,

    @SerialName("SAT")
    SATURDAY,

    @SerialName("SUN")
    SUNDAY,
}

/**
 * 처방의 반복 일정(RX-11).
 * JSON: `{"type": "DAILY" | "WEEKDAYS" | "EVERY_N_DAYS" | "MONTHLY_DAY", "weekdays"?, "intervalDays"?, "dayOfMonth"?}`
 */
@Serializable
sealed interface RepeatRule {
    /** 매일 */
    @Serializable
    @SerialName("DAILY")
    data object Daily : RepeatRule

    /** 요일 지정 */
    @Serializable
    @SerialName("WEEKDAYS")
    data class Weekdays(
        val weekdays: List<Weekday>,
    ) : RepeatRule

    /** 며칠마다 */
    @Serializable
    @SerialName("EVERY_N_DAYS")
    data class EveryNDays(
        val intervalDays: Int,
    ) : RepeatRule

    /** 매달 같은 날. 그 날짜가 없는 달은 마지막 날이다 */
    @Serializable
    @SerialName("MONTHLY_DAY")
    data class MonthlyDay(
        val dayOfMonth: Int,
    ) : RepeatRule
}
