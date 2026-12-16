import Foundation

/// 가족 시간대의 달. API의 `month`는 `yyyy-MM`이다.
public struct YearMonth: Sendable, Hashable, CustomStringConvertible {
    public let year: Int
    public let month: Int

    public init(year: Int, month: Int) {
        self.year = year
        self.month = month
    }

    public init(_ day: LocalDate) {
        self.init(year: day.year, month: day.month)
    }

    public var description: String {
        String(format: "%04d-%02d", year, month)
    }

    public func adding(months: Int) -> YearMonth {
        let total = year * 12 + (month - 1) + months
        return YearMonth(year: total / 12, month: total % 12 + 1)
    }

    public var firstDay: LocalDate {
        LocalDate(year: year, month: month, day: 1)
    }

    public var lastDay: LocalDate {
        adding(months: 1).firstDay.adding(days: -1)
    }

    /// 1일 앞의 빈 칸 수. 주는 일요일에 시작한다(App-4-History).
    public var leadingBlanks: Int {
        FamilyCalendar.calendar.component(.weekday, from: firstDay.startOfDay) - 1
    }

    public var days: [LocalDate] {
        (1 ... lastDay.day).map { LocalDate(year: year, month: month, day: $0) }
    }
}
