import Foundation

/// 가족의 시간대(Asia/Seoul)의 달력. 기기의 시간대는 쓰지 않는다(04 7절).
public enum FamilyCalendar {
    /// Asia/Seoul. 이름으로 찾지 못하는 기기에서는 같은 오프셋(+9시간, 일광 절약 없음)을 쓴다.
    public static let timeZone: TimeZone = .init(identifier: "Asia/Seoul")
        ?? TimeZone(secondsFromGMT: 9 * 3600)
        ?? TimeZone.current

    public static let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        calendar.locale = Locale(identifier: "ko_KR")
        return calendar
    }()
}
