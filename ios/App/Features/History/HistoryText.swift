import Foundation
import YakCore

/// 기록 화면의 글자. 키는 Android `strings.xml`과 같다.
enum HistoryText {
    static var all: String {
        String(localized: "history_all")
    }

    static func month(_ month: YearMonth) -> String {
        String(localized: "history_month \(String(month.year)) \(month.month)")
    }

    static func summaryTitle(pet: String, month: Int) -> String {
        String(localized: "history_pet_month \(pet) \(month)")
    }

    static func summaryDetail(missed: Int, completed: Int) -> String {
        String(localized: "history_pet_counts \(missed) \(completed)")
    }

    static func late(_ time: String) -> String {
        String(localized: "history_late \(time)")
    }

    static func dayLabel(_ date: LocalDate, mark: DoseMark?) -> String {
        let day = KoreanTime.date(date)
        switch mark {
        case .missed: return "\(day), \(String(localized: "history_legend_missed"))"
        case .completed: return "\(day), \(String(localized: "history_legend_completed"))"
        case nil: return day
        }
    }
}
