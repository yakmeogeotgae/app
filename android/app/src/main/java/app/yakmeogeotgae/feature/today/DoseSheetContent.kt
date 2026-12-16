package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.domain.DoseRowTiming
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.time.KoreanTime
import java.time.Instant

/** 복용 시트(R0), 건너뛰기 시트(R2), 기록 시트, 잔소리 시트(C2)에 그릴 값. 시간 판정은 `TimeRules`가 한다. iOS `DoseSheetContent`와 같다. */
@Immutable
data class DoseSheetContent(
    val doseId: String,
    val petIcon: PetIcon,
    val title: String,
    val subtitle: String,
    val isMissed: Boolean,
    val body: Body,
) {
    /** 어느 시트를 열었는지 */
    enum class Kind { ACTIONS, SKIP, RECORD, NUDGE }

    sealed interface Body {
        data class Actions(
            val give: Give,
            val canSkip: Boolean,
            val canNudge: Boolean,
        ) : Body

        /** `콩이 심장약 0.5정 · 오후 8:00` */
        data class Skip(
            val summary: String,
        ) : Body

        /** `콩이 심장약 0.5정 · 오후 8:00`. 시트의 나머지 값은 `TodayUiState.nudge`다 */
        data class Nudge(
            val summary: String,
        ) : Body

        data class Record(
            val isSkip: Boolean,
            val recorderIcon: MemberIcon?,
            val recorderName: String,
            val timeText: String,
            /** `태풍 (나) · 오후 8:10` */
            val recorderLine: String,
            val reason: String?,
            val canCancel: Boolean,
            /** 남의 기록이면 누가 취소할 수 있는지(DOSE-7) */
            val othersNote: String?,
        ) : Body
    }

    sealed interface Give {
        data object Available : Give

        /** `오후 9:00부터 기록할 수 있어요` */
        data class From(
            val text: String,
        ) : Give

        data object None : Give
    }

    companion object {
        /** 그 복용이 없거나 시트의 종류가 지금 기록 여부와 맞지 않으면 null이다. 뷰모델이 시트를 닫는다. */
        fun of(
            kind: Kind,
            doseId: String,
            snapshot: TodaySnapshot,
            now: Instant,
            text: TodayText,
        ): DoseSheetContent? {
            val dose = (snapshot.doses + snapshot.tomorrowDoses).firstOrNull { it.id == doseId } ?: return null
            val record = dose.activeRecord
            if ((record != null) != (kind == Kind.RECORD)) return null
            val pet = snapshot.pets.firstOrNull { it.id == dose.petId }
            val time = KoreanTime.time(dose.scheduledAt)
            val timing = TimeRules.rowTiming(dose.scheduledAt, now)
            val isMissed = record == null && timing == DoseRowTiming.MISS
            val plain = text.sheetSubtitle(pet?.name.orEmpty(), time)
            if (kind == Kind.NUDGE && !TimeRules.canNudge(dose.scheduledAt, now)) return null
            val body =
                when {
                    record != null -> recordBody(dose, record, snapshot, now, text)
                    kind == Kind.NUDGE -> Body.Nudge(text.skipSummary(snapshot.petDoseName(dose, text), time))
                    kind == Kind.SKIP -> Body.Skip(text.skipSummary(snapshot.petDoseName(dose, text), time))
                    else ->
                        Body.Actions(
                            give =
                                when {
                                    TimeRules.canRecord(dose.scheduledAt, now) -> Give.Available
                                    timing == DoseRowTiming.WAIT ->
                                        Give.From(text.sheetWait(KoreanTime.time(TimeRules.recordableFrom(dose.scheduledAt))))
                                    else -> Give.None
                                },
                            canSkip = TimeRules.canSkip(dose.scheduledAt, now),
                            canNudge = TimeRules.canNudge(dose.scheduledAt, now),
                        )
                }
            return DoseSheetContent(
                doseId = doseId,
                petIcon = petIcon(pet?.icon),
                title = snapshot.doseTitle(dose, text),
                subtitle = if (isMissed) text.sheetMissed(plain) else plain,
                isMissed = isMissed,
                body = body,
            )
        }

        private fun recordBody(
            dose: Dose,
            record: DoseRecord,
            snapshot: TodaySnapshot,
            now: Instant,
            text: TodayText,
        ): Body.Record {
            val recorder = snapshot.recorder(record, text)
            val isMine = record.memberId == snapshot.meId
            val recordTime = KoreanTime.time(record.givenAt ?: record.recordedAt)
            return Body.Record(
                isSkip = record.kind == DoseRecordKind.SKIPPED,
                recorderIcon = recorder.icon,
                recorderName = recorder.name,
                timeText = recordTime,
                recorderLine = text.sheetSubtitle(recorder.name, recordTime),
                reason = record.skipReason,
                canCancel = TimeRules.canCancel(dose.scheduledAt, now, isRecorder = isMine),
                othersNote = if (isMine) null else text.recordOthers(recorder.nickname),
            )
        }
    }
}

fun petIcon(name: String?): PetIcon = PetIcon.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PetIcon.Dog1

/** `심장약 0.5정` */
fun TodaySnapshot.doseTitle(
    dose: Dose,
    text: TodayText,
): String = medications.firstOrNull { it.id == dose.medicationId }?.let { text.doseTitle(it.name, dose.amount, it.unit) }.orEmpty()

/** `콩이 심장약 0.5정` */
fun TodaySnapshot.petDoseName(
    dose: Dose,
    text: TodayText,
): String = "${pets.firstOrNull { it.id == dose.petId }?.name.orEmpty()} ${doseTitle(dose, text)}"

/** 기록한 사람. [name]은 나면 ` (나)`를 붙이고 [nickname]은 붙이지 않는다. */
data class DoseRecorder(
    val icon: MemberIcon?,
    val name: String,
    val nickname: String,
)

/** 가족에 없거나 닉네임을 지운 회원은 탈퇴한 회원이다(MEM-15). */
fun TodaySnapshot.recorder(
    record: DoseRecord,
    text: TodayText,
): DoseRecorder {
    val member = members.firstOrNull { it.id == record.memberId }
    val nickname = member?.nickname ?: return DoseRecorder(null, text.withdrawnMember, text.withdrawnMember)
    return DoseRecorder(
        icon = MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) },
        name = text.memberName(nickname, isMe = record.memberId == meId),
        nickname = nickname,
    )
}
