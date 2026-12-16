package app.yakmeogeotgae.feature.history

import android.content.Context
import app.yakmeogeotgae.DoseNames
import app.yakmeogeotgae.R
import app.yakmeogeotgae.ResourceDoseNames
import app.yakmeogeotgae.core.domain.model.DoseMark
import app.yakmeogeotgae.core.domain.time.KoreanTime
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** 기록 화면의 글자. 키는 iOS `HistoryText`와 같다. */
class HistoryText
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : DoseNames by ResourceDoseNames(context) {
        val all: String get() = context.getString(R.string.history_all)

        fun month(month: YearMonth): String = context.getString(R.string.history_month, month.year, month.monthValue)

        fun summaryTitle(
            pet: String,
            month: Int,
        ): String = context.getString(R.string.history_pet_month, pet, month)

        fun summaryDetail(
            missed: Int,
            completed: Int,
        ): String = context.getString(R.string.history_pet_counts, missed, completed)

        fun late(time: String): String = context.getString(R.string.history_late, time)

        fun dayLabel(
            date: LocalDate,
            mark: DoseMark?,
        ): String {
            val day = KoreanTime.date(date)
            return when (mark) {
                DoseMark.MISSED -> "$day, ${context.getString(R.string.history_legend_missed)}"
                DoseMark.COMPLETED -> "$day, ${context.getString(R.string.history_legend_completed)}"
                null -> day
            }
        }
    }
