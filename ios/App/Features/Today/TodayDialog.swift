import Foundation
import YakCore
import YakDesign

/// 오늘 화면의 다이얼로그(10-exceptions 5절, Z1-DoseDialogs, App-6).
enum TodayDialog: Equatable {
    /// 내 기록의 취소 확인(DOSE-7, DOSE-8, DOSE-15)
    case cancel(doseId: String, title: String, message: String, confirm: String)
    /// 다른 사람이 먼저 기록함(DOSE-3, DOSE-4)
    case alreadyRecorded(memberIcon: MemberIcon?, title: String, message: String)
    /// 예정한 날의 밤 12시가 지남(DOSE-14)
    case timePassed
    /// 그사이 바뀜
    case stale
    /// 잔소리를 보내지 못함(#29 AC-13)
    case nudgeFailed

    /// 취소 확인. 건너뜀이면 건너뛰기 취소, 먹임이면 놓침 시각 앞뒤로 다르다(DOSE-8).
    static func cancel(_ dose: Dose, record: DoseRecord, snapshot: TodaySnapshot, now: Date) -> TodayDialog {
        let name = snapshot.petDoseName(dose)
        let time = KoreanTime.time(dose.scheduledAt)
        if record.kind == .skipped {
            return .cancel(
                doseId: dose.id,
                title: TodayText.cancelSkipTitle,
                message: TodayText.cancelSkipMessage(name: name, time: time),
                confirm: TodayText.cancelSkipConfirm
            )
        }
        let becomesMissed = TimeRules.statusAfterCancel(scheduledAt: dose.scheduledAt, canceledAt: now) == .missed
        return .cancel(
            doseId: dose.id,
            title: becomesMissed ? TodayText.cancelMissedTitle : TodayText.cancelTitle,
            message: becomesMissed ? TodayText.cancelMissedMessage
                : TodayText.cancelMessage(name: name, time: time),
            confirm: TodayText.cancelConfirm
        )
    }

    static func alreadyRecorded(_ record: DoseRecord, dose: Dose, snapshot: TodaySnapshot) -> TodayDialog {
        let recorder = snapshot.recorder(record)
        let skipped = record.kind == .skipped
        return .alreadyRecorded(
            memberIcon: recorder.icon,
            title: skipped ? TodayText.alreadySkippedTitle(recorder.nickname)
                : TodayText.alreadyGivenTitle(recorder.nickname),
            message: skipped ? TodayText.alreadySkippedMessage(recorder.nickname)
                : TodayText.alreadyGivenMessage(
                    name: snapshot.petDoseName(dose),
                    time: KoreanTime.time(record.givenAt ?? record.recordedAt)
                )
        )
    }
}
