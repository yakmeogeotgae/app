package app.yakmeogeotgae.feature.history

import androidx.compose.runtime.Immutable
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.component.DoseRowItem
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.domain.DoseRowTiming
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseDayMark
import app.yakmeogeotgae.core.domain.model.DoseMark
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.core.domain.time.KoreanTime
import app.yakmeogeotgae.doseTitle
import app.yakmeogeotgae.petIcon
import app.yakmeogeotgae.recorder
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** 기록 화면에 그릴 값(#31). 읽은 값이 지금 고른 것과 다르면 null을 받아 그 부분을 비워 둔다. iOS `HistoryContent`와 같다. */
@Immutable
data class HistoryContent(
    val chips: List<Chip>,
    val monthTitle: String,
    /** 1일 앞의 빈 칸 수. 주는 일요일에 시작한다(App-4-History) */
    val leadingBlanks: Int,
    val days: List<Day>,
    val summary: Summary?,
    val list: DayList?,
) {
    /** 고른 달, 날, 반려동물. 뒤의 달은 고른 날이 없다 */
    data class Selection(
        val month: YearMonth,
        val date: LocalDate?,
        val petId: String?,
    )

    data class Chip(
        /** null이면 `전체` */
        val petId: String?,
        val name: String,
        val icon: PetIcon?,
        val isSelected: Boolean,
    )

    data class Day(
        val date: LocalDate,
        val mark: DoseMark?,
        val isSelected: Boolean,
        val isFuture: Boolean,
        val accessibilityText: String,
    )

    /** 반려동물 하나를 골랐을 때의 카드 */
    data class Summary(
        val icon: PetIcon,
        val title: String,
        val detail: String,
    )

    data class DayList(
        val title: String,
        val rows: List<DoseRowItem>,
    )

    companion object {
        /**
         * [pets]의 별로 보낸 반려동물은 뺀다(PET-10). [marks]는 고른 달과 반려동물의 표시,
         * [snapshot]은 고른 날의 값이고, 아직 읽지 못했으면 null이다.
         */
        fun of(
            selection: Selection,
            pets: List<Pet>,
            marks: List<DoseDayMark>?,
            snapshot: TodaySnapshot?,
            now: Instant,
            text: HistoryText,
        ): HistoryContent {
            val active = pets.filter { it.starredAt == null }
            val today = FamilyCalendar.date(now)
            val markByDate = marks.orEmpty().associate { it.date to it.mark }
            val month = selection.month
            return HistoryContent(
                chips =
                    listOf(Chip(null, text.all, null, selection.petId == null)) +
                        active.map { Chip(it.id, it.name, petIcon(it.icon), selection.petId == it.id) },
                monthTitle = text.month(month),
                leadingBlanks = month.atDay(1).dayOfWeek.value % DayOfWeek.entries.size,
                days =
                    (1..month.lengthOfMonth()).map { number ->
                        val date = month.atDay(number)
                        val mark = markByDate[date]
                        Day(date, mark, date == selection.date, date > today, text.dayLabel(date, mark))
                    },
                summary =
                    active.firstOrNull { it.id == selection.petId }?.let { pet ->
                        Summary(
                            icon = petIcon(pet.icon),
                            title = text.summaryTitle(pet.name, month.monthValue),
                            detail =
                                marks
                                    ?.let { list ->
                                        text.summaryDetail(
                                            missed = list.count { it.mark == DoseMark.MISSED },
                                            completed = list.count { it.mark == DoseMark.COMPLETED },
                                        )
                                    }.orEmpty(),
                        )
                    },
                list =
                    selection.date?.let { date ->
                        snapshot?.takeIf { it.day == date }?.let {
                            DayList(KoreanTime.date(date), rows(it, selection.petId, now, text))
                        }
                    },
            )
        }

        private fun rows(
            snapshot: TodaySnapshot,
            petId: String?,
            now: Instant,
            text: HistoryText,
        ): List<DoseRowItem> {
            val pets = snapshot.pets.filter { it.starredAt == null }.associateBy { it.id }
            return snapshot.doses
                .filter { it.petId in pets && (petId == null || it.petId == petId) }
                .sortedBy { it.scheduledAt }
                .map { dose ->
                    val pet = pets[dose.petId]
                    DoseRowItem(
                        id = dose.id,
                        petIcon = petIcon(pet?.icon),
                        petName = pet?.name.orEmpty(),
                        medicineName = snapshot.doseTitle(dose, text),
                        timeText = KoreanTime.time(dose.scheduledAt),
                        state = state(dose, snapshot, now, text),
                    )
                }
        }

        private fun state(
            dose: Dose,
            snapshot: TodaySnapshot,
            now: Instant,
            text: HistoryText,
        ): DoseRowState {
            val record =
                dose.activeRecord
                    ?: return when (TimeRules.rowTiming(dose.scheduledAt, now)) {
                        DoseRowTiming.MISS, DoseRowTiming.CLOSED -> DoseRowState.Closed
                        DoseRowTiming.WAIT, DoseRowTiming.READY, DoseRowTiming.DUE -> DoseRowState.Upcoming
                    }
            val recorder = snapshot.recorder(record, text)
            if (record.kind == DoseRecordKind.SKIPPED) {
                return DoseRowState.Skip(recorder.icon, recorder.name, KoreanTime.time(record.recordedAt), record.skipReason)
            }
            val time = KoreanTime.time(record.givenAt ?: record.recordedAt)
            val isLate = TimeRules.rowTiming(dose.scheduledAt, record.recordedAt) == DoseRowTiming.MISS
            return DoseRowState.Done(recorder.icon, recorder.name, if (isLate) text.late(time) else time)
        }
    }
}
