import Foundation
import YakCore

/// 오늘 화면의 글자. 문구는 10-exceptions 5절·7절·8절이고 키는 Android `strings.xml`과 같다.
enum TodayText {
    static func count(done: Int, total: Int) -> String {
        String(localized: "today_count \(done) \(total)")
    }

    static func status(done: Int, total: Int) -> String {
        if done == total {
            return String(localized: "today_status_all")
        }
        return done == 0 ? String(localized: "today_status_none") : String(localized: "today_status_some")
    }

    static var statusSome: String {
        String(localized: "today_status_some")
    }

    static func dateWithTime(_ date: String, _ time: String) -> String {
        String(localized: "today_date_with_time \(date) \(time)")
    }

    static func timeNow(_ time: String) -> String {
        String(localized: "today_time_now \(time)")
    }

    static var missedNote: String {
        String(localized: "today_missed_note")
    }

    static func missedBanner(times: [String], count: Int) -> String {
        String(localized: "today_missed_banner \(times.joined(separator: ", ")) \(count)")
    }

    static func foldTitle(_ count: Int) -> String {
        String(localized: "today_fold_title \(count)")
    }

    /// 모인 시각이 둘 이하면 ` · `로 잇고, 셋 이상이면 `{첫 시각}부터 {끝 시각}까지`(App-2-Home, H4-AllDone)
    static func foldDetail(_ times: [String]) -> String {
        guard times.count >= 3, let first = times.first, let last = times.last else {
            return times.joined(separator: " · ")
        }
        return String(localized: "today_fold_range \(first) \(last)")
    }

    static var dawnTitle: String {
        String(localized: "today_dawn_title")
    }

    static var dawnNote: String {
        String(localized: "today_dawn_note")
    }

    static var finishedTitle: String {
        String(localized: "today_finished_title")
    }

    static func finishedNext(_ time: String) -> String {
        String(localized: "today_finished_next \(Josa.attach(time, .ieyoYeyo))")
    }

    static var emptyTitle: String {
        String(localized: "today_empty_title")
    }

    static var emptyAction: String {
        String(localized: "today_empty_action")
    }

    static var emptyNoPetTitle: String {
        String(localized: "today_empty_no_pet_title")
    }

    static var emptyNoPetMessage: String {
        String(localized: "today_empty_no_pet_message")
    }

    static var emptyNoPetAction: String {
        String(localized: "today_empty_no_pet_action")
    }

    static var emptyMessage: String {
        String(localized: "today_empty_message")
    }

    static var errorTitle: String {
        String(localized: "today_error_title")
    }

    static var errorMessage: String {
        String(localized: "today_error_message")
    }

    static func memberName(_ nickname: String, isMe: Bool) -> String {
        isMe ? nickname + String(localized: "today_me_suffix") : nickname
    }

    static var withdrawnMember: String {
        String(localized: "today_withdrawn_member")
    }

    /// `심장약 0.5정`
    static func doseTitle(medication: String, amount: Double, unit: DoseUnit) -> String {
        String(localized: "today_dose_title \(medication) \(DoseAmount.text(amount)) \(unitText(unit))")
    }

    /// `콩이 심장약을 먹였어요. 가족에게 알렸어요`
    static func givenToast(pet: String, medication: String) -> String {
        String(localized: "today_given_toast \(pet) \(Josa.attach(medication, .eulReul))")
    }

    /// `오후 7:00 약을 늦게 기록했어요`
    static func lateToast(time: String) -> String {
        String(localized: "today_late_toast \(time)")
    }

    static var undo: String {
        String(localized: "today_undo")
    }

    static var canceledToast: String {
        String(localized: "today_canceled_toast")
    }

    static var recordFailedToast: String {
        String(localized: "today_record_failed_toast")
    }

    static var retry: String {
        String(localized: "common_retry")
    }

    // MARK: - 시트와 다이얼로그(#22)

    static func sheetSubtitle(pet: String, time: String) -> String {
        String(localized: "dose_sheet_subtitle \(pet) \(time)")
    }

    static func sheetMissed(_ subtitle: String) -> String {
        String(localized: "dose_sheet_missed \(subtitle)")
    }

    static func sheetWait(_ time: String) -> String {
        String(localized: "dose_sheet_wait \(time)")
    }

    static func skipSummary(name: String, time: String) -> String {
        String(localized: "dose_sheet_subtitle \(name) \(time)")
    }

    static func recordOthers(_ nickname: String) -> String {
        String(localized: "record_sheet_others \(nickname)")
    }

    static var cancelTitle: String {
        String(localized: "dose_cancel_title")
    }

    static func cancelMessage(name: String, time: String) -> String {
        String(localized: "dose_cancel_message \(name) \(time)")
    }

    static var cancelMissedTitle: String {
        String(localized: "dose_cancel_missed_title")
    }

    static var cancelMissedMessage: String {
        String(localized: "dose_cancel_missed_message")
    }

    static var cancelConfirm: String {
        String(localized: "dose_cancel_confirm")
    }

    static var cancelSkipTitle: String {
        String(localized: "dose_cancel_skip_title")
    }

    /// `콩이 관절 영양제 (오후 1:00)를 …`. 조사는 괄호 앞의 말을 따른다.
    static func cancelSkipMessage(name: String, time: String) -> String {
        let particle = String(Josa.attach(name, .eulReul).dropFirst(name.count))
        return String(localized: "dose_cancel_skip_message \(name) \(time) \(particle)")
    }

    static var cancelSkipConfirm: String {
        String(localized: "dose_cancel_skip_confirm")
    }

    static func alreadyGivenTitle(_ nickname: String) -> String {
        String(localized: "dose_conflict_given_title \(Josa.attach(nickname, .iGa))")
    }

    static func alreadyGivenMessage(name: String, time: String) -> String {
        String(localized: "dose_conflict_given_message \(Josa.attach(name, .eulReul)) \(time)")
    }

    static func alreadySkippedTitle(_ nickname: String) -> String {
        String(localized: "dose_conflict_skipped_title \(Josa.attach(nickname, .iGa))")
    }

    static func alreadySkippedMessage(_ nickname: String) -> String {
        String(localized: "dose_conflict_skipped_message \(nickname)")
    }

    // MARK: - 잔소리(#29)

    static var nudgeMessageTime: String {
        String(localized: "nudge_message_time")
    }

    static func nudgeMessagePet(_ pet: String) -> String {
        String(localized: "nudge_message_pet \(pet)")
    }

    static var nudgeMessageRecord: String {
        String(localized: "nudge_message_record")
    }

    static var nudgeBannerAll: String {
        String(localized: "nudge_banner_all")
    }

    static func nudgeBannerWait(_ nickname: String, minutes: Int) -> String {
        String(localized: "nudge_banner_wait \(Josa.attach(nickname, .eunNeun)) \(minutes)")
    }

    static func nudgedToast(_ nicknames: [String]) -> String {
        String(localized: "nudge_sent_toast \(nicknames.joined(separator: ", "))")
    }

    static func unitText(_ unit: DoseUnit) -> String {
        switch unit {
        case .tablet: String(localized: "unit_tablet")
        case .ml: String(localized: "unit_ml")
        case .mg: String(localized: "unit_mg")
        case .packet: String(localized: "unit_packet")
        case .capsule: String(localized: "unit_capsule")
        case .drop: String(localized: "unit_drop")
        case .piece: String(localized: "unit_piece")
        case .spoon: String(localized: "unit_spoon")
        case .times: String(localized: "unit_times")
        }
    }
}
