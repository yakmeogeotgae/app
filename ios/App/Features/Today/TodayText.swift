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
