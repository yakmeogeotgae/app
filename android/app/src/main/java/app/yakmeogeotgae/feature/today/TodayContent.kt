package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.component.DoseRowItem
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.domain.DoseRowTiming
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.time.KoreanTime
import java.time.Instant

/**
 * 오늘 화면에 그릴 값. 서버 값([TodaySnapshot])과 지금 시각, 잠깐의 표시 상태로 만드는 순수 값이다(#21 AC-1~AC-10, AC-24~AC-26).
 * 시간 판정은 `TimeRules`, 글자는 `TodayText`가 한다. iOS `TodayContent`와 같다.
 */
@Immutable
data class TodayContent(
    val header: Header,
    val missedBanner: String?,
    val fold: Fold?,
    val groups: List<Group>,
    val dawn: Dawn?,
    val finished: Finished?,
    val isEmpty: Boolean,
) {
    val isAllDone: Boolean get() = header.done == header.total

    data class Header(
        val dateText: String,
        val countText: String,
        val statusText: String,
        val progress: Float,
        val mood: MascotMood,
        val done: Int,
        val total: Int,
    )

    /** 예정 시각이 같은 복용의 묶음 */
    data class Group(
        val id: Instant,
        val title: String,
        /** 놓친 줄이 있으면 `밤 12시까지 늦게 기록할 수 있어요` */
        val missedNote: String?,
        val rows: List<DoseRowItem>,
    )

    /** 다 챙긴 묶음을 모은 접힌 줄 */
    data class Fold(
        val title: String,
        val detail: String,
        val groups: List<Group>,
    )

    /** 밤 11시 뒤의 내일 새벽 구역 */
    data class Dawn(
        val dateText: String,
        val rows: List<DoseRowItem>,
    )

    /** 다 챙긴 날의 끝 안내 */
    data class Finished(
        val title: String,
        val detail: String?,
    )

    /** 잠깐의 표시 상태. 뷰모델이 먹였어요 뒤에 정한다. */
    data class Display(
        /** 먹였어요를 누른 뒤 5초 동안 cheer(14-components 3절) */
        val cheer: Boolean = false,
        /** 이 복용이 든 묶음은 다 챙겼어도 접지 않는다(H2-DoseDone, 되돌리기 시간과 완료 효과 동안) */
        val heldDoseIds: Set<String> = emptySet(),
        /** 마지막 약의 마스코트(M3c)가 끝날 때까지 다 챙김(M7)을 미룬다 */
        val holdsAllDone: Boolean = false,
    )

    companion object {
        fun of(
            snapshot: TodaySnapshot,
            now: Instant,
            text: TodayText,
            display: Display = Display(),
        ): TodayContent {
            val builder = RowBuilder(snapshot, now, text)
            val doses = snapshot.doses.sortedBy { it.scheduledAt }
            val done = doses.count { it.activeRecord != null }
            val total = doses.size
            val showsAllDone = done == total && !display.holdsAllDone

            // 시각 묶음: 다 챙긴 묶음은 접힌 줄로 모은다(11-ux A-1).
            val folded = mutableListOf<Group>()
            val open = mutableListOf<Group>()
            val missedTimes = mutableListOf<String>()
            var missedCount = 0
            doses.groupBy { it.scheduledAt }.forEach { (scheduledAt, members) ->
                val rows = members.map(builder::row)
                val timeText = KoreanTime.time(scheduledAt)
                val missed = rows.count { it.state == DoseRowState.Miss }
                if (missed > 0) {
                    missedTimes += timeText
                    missedCount += missed
                }
                // 기록하지 않은 복용이 예정 시각과 놓침 사이면 `지금`(App-2-Home). 다 챙긴 묶음은 아니다(H2-DoseDone).
                val isNow =
                    TimeRules.rowTiming(scheduledAt, now) == DoseRowTiming.DUE && members.any { it.activeRecord == null }
                val group =
                    Group(
                        id = scheduledAt,
                        title = if (isNow) text.timeNow(timeText) else timeText,
                        missedNote = if (missed > 0) text.missedNote else null,
                        rows = rows,
                    )
                val handled = members.all { it.activeRecord != null }
                val held = members.any { it.id in display.heldDoseIds }
                if (handled && !held) folded += group else open += group
            }

            val dawnDoses =
                snapshot.tomorrowDoses
                    .filter { TimeRules.isTomorrowDawn(it.scheduledAt, now) }
                    .sortedBy { it.scheduledAt }
            val dawn =
                if (dawnDoses.isEmpty()) {
                    null
                } else {
                    Dawn(KoreanTime.date(snapshot.day.plusDays(1)), dawnDoses.map(builder::row))
                }

            val dateText = KoreanTime.date(snapshot.day)
            val mood =
                when {
                    showsAllDone -> MascotMood.Sleep
                    display.cheer || display.holdsAllDone -> MascotMood.Cheer
                    missedCount > 0 -> MascotMood.Sad
                    else -> MascotMood.Happy
                }
            val header =
                Header(
                    dateText = if (dawn == null) dateText else text.dateWithTime(dateText, KoreanTime.time(now)),
                    countText = text.count(done, total),
                    statusText =
                        when {
                            showsAllDone -> text.status(total, total)
                            display.holdsAllDone -> text.statusSome
                            else -> text.status(done, total)
                        },
                    progress = if (total == 0) 1f else done.toFloat() / total,
                    mood = mood,
                    done = done,
                    total = total,
                )
            return TodayContent(
                header = header,
                missedBanner = if (missedCount > 0) text.missedBanner(missedTimes, missedCount) else null,
                fold =
                    if (folded.isEmpty()) {
                        null
                    } else {
                        Fold(
                            title = text.foldTitle(folded.sumOf { it.rows.size }),
                            detail = text.foldDetail(folded.map { KoreanTime.time(it.id) }),
                            groups = folded,
                        )
                    },
                groups = open,
                dawn = dawn,
                finished =
                    if (total > 0 && showsAllDone && dawn == null) {
                        Finished(
                            title = text.finishedTitle,
                            detail =
                                snapshot.tomorrowDoses
                                    .minOfOrNull { it.scheduledAt }
                                    ?.let { text.finishedNext(KoreanTime.time(it)) },
                        )
                    } else {
                        null
                    },
                isEmpty = total == 0,
            )
        }
    }
}

/** 복용 하나를 줄의 값으로 바꾼다(14-components 2절). */
private class RowBuilder(
    private val snapshot: TodaySnapshot,
    private val now: Instant,
    private val text: TodayText,
) {
    fun row(dose: Dose): DoseRowItem {
        val pet = snapshot.pets.firstOrNull { it.id == dose.petId }
        val medication = snapshot.medications.firstOrNull { it.id == dose.medicationId }
        return DoseRowItem(
            id = dose.id,
            petIcon = PetIcon.entries.firstOrNull { it.name.equals(pet?.icon, ignoreCase = true) } ?: PetIcon.Dog1,
            petName = pet?.name.orEmpty(),
            medicineName = medication?.let { text.doseTitle(it.name, dose.amount, it.unit) }.orEmpty(),
            timeText = KoreanTime.time(dose.scheduledAt),
            state = state(dose),
        )
    }

    private fun state(dose: Dose): DoseRowState {
        val record = dose.activeRecord
        if (record != null) {
            if (record.kind == DoseRecordKind.SKIPPED) return DoseRowState.Skip(record.skipReason)
            // 가족에 없거나 닉네임을 지운 회원은 탈퇴한 회원이다(MEM-15).
            val member = snapshot.members.firstOrNull { it.id == record.memberId }
            val nickname = member?.nickname
            return DoseRowState.Done(
                memberIcon =
                    if (nickname == null) null else MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) },
                memberName =
                    nickname?.let { text.memberName(it, isMe = record.memberId == snapshot.meId) } ?: text.withdrawnMember,
                timeText = KoreanTime.time(record.givenAt ?: record.recordedAt),
            )
        }
        return when (TimeRules.rowTiming(dose.scheduledAt, now)) {
            DoseRowTiming.WAIT -> DoseRowState.Wait(KoreanTime.time(TimeRules.recordableFrom(dose.scheduledAt)))
            DoseRowTiming.READY -> DoseRowState.Ready
            DoseRowTiming.DUE -> DoseRowState.Due
            DoseRowTiming.MISS -> DoseRowState.Miss
            DoseRowTiming.CLOSED -> DoseRowState.Closed
        }
    }
}
