package app.yakmeogeotgae.feature.medication

import android.content.Context
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.core.domain.time.KoreanTime
import app.yakmeogeotgae.label
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** 약 탭의 글자. 문구는 10-exceptions 4절·7절·8절이고 키는 iOS `MedicationText`와 같다. */
class MedicationText
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private fun string(
            id: Int,
            vararg args: Any,
        ): String = context.getString(id, *args)

        fun unit(unit: DoseUnit): String = string(unit.label)

        fun rule(rule: RepeatRule): String =
            when (rule) {
                RepeatRule.Daily -> string(R.string.med_repeat_daily)
                is RepeatRule.Weekdays -> Weekday.entries.filter { it in rule.weekdays }.joinToString("·") { weekday(it) }
                is RepeatRule.EveryNDays ->
                    if (rule.intervalDays == 2) {
                        string(R.string.med_repeat_two_days)
                    } else {
                        string(R.string.med_repeat_days, rule.intervalDays)
                    }
                is RepeatRule.MonthlyDay -> string(R.string.med_repeat_monthly, rule.dayOfMonth)
            }

        fun monthDay(day: LocalDate): String = string(R.string.med_month_day, day.monthValue, day.dayOfMonth)

        /** `콩이 · 매일 오전 8:00, 오후 8:00 · 12월 10일까지`(D1) */
        fun summary(
            pet: String,
            prescription: Prescription,
        ): String {
            val times = prescription.times.joinToString(", ") { time(it.time, prescription.startDate) }
            val summary = "$pet · ${rule(prescription.repeat)} $times"
            val end = prescription.endDate ?: return summary
            return "$summary · ${string(R.string.med_until, monthDay(end))}"
        }

        /** `매일 · 오전 8:00 1정, 오후 8:00 0.5정`(D2) */
        fun schedule(
            prescription: Prescription,
            unit: DoseUnit,
        ): String {
            val times =
                prescription.times.joinToString(", ") {
                    "${time(it.time, prescription.startDate)} ${DoseAmount.text(it.amount)}${unit(unit)}"
                }
            return "${rule(prescription.repeat)} · $times"
        }

        /** `매일 오전 8:00 1정 · 오후 8:00 0.5정`(G3) */
        fun petSchedule(
            prescription: Prescription,
            unit: DoseUnit,
        ): String {
            val times =
                prescription.times.joinToString(" · ") {
                    "${time(it.time, prescription.startDate)} ${DoseAmount.text(it.amount)}${unit(unit)}"
                }
            return "${rule(prescription.repeat)} $times"
        }

        /** 먹이는 중이면 `11월 2일부터 · 끝나는 날 없음`, 끝났으면 `10월 1일 ~ 10월 14일`(D2) */
        fun period(
            prescription: Prescription,
            isActive: Boolean,
            today: LocalDate,
        ): String {
            val start = monthDay(prescription.startDate)
            if (!isActive) {
                // 자동 종료의 `endedAt`은 끝나는 날의 다음 날 0시라(RX-13) 더 이른 날짜를 보인다.
                // 서버는 끝낸 시각을 주지 않는다. 그때 앞날의 끝나는 날은 끝난 날이 아니라 보이지 않는다(#44)
                val planned = prescription.endDate?.takeUnless { prescription.endedAt == null && it >= today }
                val end = listOfNotNull(prescription.endedAt?.let(FamilyCalendar::date), planned).minOrNull()
                return if (end == null) start else "$start ~ ${monthDay(end)}"
            }
            val end = prescription.endDate?.let { string(R.string.med_until, monthDay(it)) } ?: string(R.string.med_no_end)
            return "${string(R.string.med_from, start)} · $end"
        }

        fun time(
            time: LocalTime,
            day: LocalDate,
        ): String = KoreanTime.time(FamilyCalendar.instant(day, time))

        private fun weekday(day: Weekday): String =
            string(
                when (day) {
                    Weekday.MONDAY -> R.string.weekday_mon
                    Weekday.TUESDAY -> R.string.weekday_tue
                    Weekday.WEDNESDAY -> R.string.weekday_wed
                    Weekday.THURSDAY -> R.string.weekday_thu
                    Weekday.FRIDAY -> R.string.weekday_fri
                    Weekday.SATURDAY -> R.string.weekday_sat
                    Weekday.SUNDAY -> R.string.weekday_sun
                },
            )
    }
