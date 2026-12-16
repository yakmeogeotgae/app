package app.yakmeogeotgae.core.domain.medication

import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/** 처방을 걸거나 고칠 때 보내는 값. 고칠 때 [startDate]는 바뀌지 않는다(RX-3, RX-14). */
data class PrescriptionDraft(
    val repeat: RepeatRule,
    val times: List<DoseTime>,
    val startDate: LocalDate,
    val endDate: LocalDate?,
)

/** 처방의 입력 규칙(RX-11, RX-15). iOS `PrescriptionRules`와 같다. */
object PrescriptionRules {
    const val AMOUNT_STEP = 0.5
    const val AMOUNT_MAX = 999.9
    const val INTERVAL_MIN = 2
    const val INTERVAL_MAX = 365

    /** 밤 11시 이후의 약은 늦게 기록할 수 없다(DOSE-14). 처방 화면의 경고이고 시간 판정은 아니다. */
    fun isLateDoseTime(time: LocalTime): Boolean = time.hour >= 23

    enum class AmountError {
        /** 0이거나 숫자가 아니다 */
        NOT_POSITIVE,
        TOO_LARGE,

        /** 소수 둘째 자리 이상 */
        TOO_PRECISE,
    }

    sealed interface AmountResult {
        data class Valid(
            val amount: Double,
        ) : AmountResult

        data class Invalid(
            val reason: AmountError,
        ) : AmountResult
    }

    fun validate(amountText: String): AmountResult {
        val text = amountText.trim()
        val value = text.toDoubleOrNull()
        return when {
            value == null || !value.isFinite() || value <= 0 -> AmountResult.Invalid(AmountError.NOT_POSITIVE)
            value > AMOUNT_MAX -> AmountResult.Invalid(AmountError.TOO_LARGE)
            '.' in text && text.substringAfter('.').length > 1 -> AmountResult.Invalid(AmountError.TOO_PRECISE)
            else -> AmountResult.Valid(value)
        }
    }

    /** `+`와 `−`. 0.5씩 바꾸고, 0 아래나 상한 위로는 가지 않는다(05-prompts 5단계). */
    fun stepped(
        amount: Double,
        up: Boolean,
    ): Double {
        val next = ((amount + if (up) AMOUNT_STEP else -AMOUNT_STEP) * 10).roundToLong() / 10.0
        return if (next > 0 && next <= AMOUNT_MAX) next else amount
    }
}

private const val NEXT_DATE_LIMIT = 400L

/**
 * 그날이 먹이는 날인지(RX-11). [anchor]는 며칠마다를 세는 기준일이고, 그 앞의 날은 아니다.
 * 매달 같은 날에서 그 날짜가 없는 달은 마지막 날이다.
 */
fun RepeatRule.occurs(
    day: LocalDate,
    anchor: LocalDate,
): Boolean =
    when (this) {
        RepeatRule.Daily -> true
        is RepeatRule.Weekdays -> Weekday.entries[day.dayOfWeek.value - 1] in weekdays
        is RepeatRule.EveryNDays -> {
            val passed = ChronoUnit.DAYS.between(anchor, day)
            intervalDays > 0 && passed >= 0 && passed % intervalDays == 0L
        }
        is RepeatRule.MonthlyDay -> day.dayOfMonth == minOf(dayOfMonth, day.lengthOfMonth())
    }

/** [from] 이후의 첫 먹이는 날. 400일 안에 없으면 null이다. */
fun RepeatRule.nextDate(
    from: LocalDate,
    anchor: LocalDate,
): LocalDate? = (0 until NEXT_DATE_LIMIT).asSequence().map(from::plusDays).firstOrNull { occurs(it, anchor) }
