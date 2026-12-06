import Foundation

/// 화면에 보일 시각과 날짜의 글자. 가족 시간대(Asia/Seoul)로 계산한다(04 7절).
/// 시각은 `오전 8:00`, `낮 12:00`, `오후 7:00`이다. 0시대는 `오전 0:30`이다(C1-HomeMissed, H5-LateNight).
public enum KoreanTime {
    private static let weekdays = ["일", "월", "화", "수", "목", "금", "토"]

    /// `오전 h:mm`, `낮 12:mm`, `오후 h:mm`
    public static func time(_ date: Date) -> String {
        let parts = FamilyCalendar.calendar.dateComponents([.hour, .minute], from: date)
        let hour = parts.hour ?? 0
        let minute = String(format: "%02d", parts.minute ?? 0)
        switch hour {
        case 0 ..< 12: return "오전 \(hour):\(minute)"
        case 12: return "낮 12:\(minute)"
        default: return "오후 \(hour - 12):\(minute)"
        }
    }

    /// `12월 4일 금요일`
    public static func date(_ day: LocalDate) -> String {
        let weekday = FamilyCalendar.calendar.component(.weekday, from: day.startOfDay)
        return "\(day.month)월 \(day.day)일 \(weekdays[(weekday - 1) % weekdays.count])요일"
    }
}
