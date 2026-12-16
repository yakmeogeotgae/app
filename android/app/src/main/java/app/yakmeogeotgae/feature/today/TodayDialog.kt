package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.time.KoreanTime
import app.yakmeogeotgae.recorder
import java.time.Instant

/** 오늘 화면의 다이얼로그(10-exceptions 5절, Z1-DoseDialogs, App-6). iOS `TodayDialog`와 같다. */
sealed interface TodayDialog {
    /** 내 기록의 취소 확인(DOSE-7, DOSE-8, DOSE-15) */
    data class Cancel(
        val doseId: String,
        val title: String,
        val message: String,
        val confirm: String,
    ) : TodayDialog

    /** 다른 사람이 먼저 기록함(DOSE-3, DOSE-4) */
    data class AlreadyRecorded(
        val memberIcon: MemberIcon?,
        val title: String,
        val message: String,
    ) : TodayDialog

    /** 예정한 날의 밤 12시가 지남(DOSE-14) */
    data object TimePassed : TodayDialog

    /** 잔소리를 보내지 못함(#30) */
    data object NudgeFailed : TodayDialog

    /** 그사이 바뀜 */
    data object Stale : TodayDialog

    companion object {
        /** 취소 확인. 건너뜀이면 건너뛰기 취소, 먹임이면 놓침 시각 앞뒤로 다르다(DOSE-8). */
        fun cancel(
            dose: Dose,
            record: DoseRecord,
            snapshot: TodaySnapshot,
            now: Instant,
            text: TodayText,
        ): Cancel {
            val name = snapshot.petDoseName(dose, text)
            val time = KoreanTime.time(dose.scheduledAt)
            if (record.kind == DoseRecordKind.SKIPPED) {
                return Cancel(dose.id, text.cancelSkipTitle, text.cancelSkipMessage(name, time), text.cancelSkipConfirm)
            }
            val becomesMissed = TimeRules.statusAfterCancel(dose.scheduledAt, now) == DoseStatus.MISSED
            return Cancel(
                doseId = dose.id,
                title = if (becomesMissed) text.cancelMissedTitle else text.cancelTitle,
                message = if (becomesMissed) text.cancelMissedMessage else text.cancelMessage(name, time),
                confirm = text.cancelConfirm,
            )
        }

        fun alreadyRecorded(
            record: DoseRecord,
            dose: Dose,
            snapshot: TodaySnapshot,
            text: TodayText,
        ): AlreadyRecorded {
            val recorder = snapshot.recorder(record, text)
            val skipped = record.kind == DoseRecordKind.SKIPPED
            return AlreadyRecorded(
                memberIcon = recorder.icon,
                title = if (skipped) text.alreadySkippedTitle(recorder.nickname) else text.alreadyGivenTitle(recorder.nickname),
                message =
                    if (skipped) {
                        text.alreadySkippedMessage(recorder.nickname)
                    } else {
                        text.alreadyGivenMessage(
                            snapshot.petDoseName(dose, text),
                            KoreanTime.time(record.givenAt ?: record.recordedAt),
                        )
                    },
            )
        }
    }
}

@Immutable
data class TodayDialogRequest(
    val id: Int,
    val kind: TodayDialog,
)
