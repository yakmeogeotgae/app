import Foundation

/// 가족 시간대의 날짜. JSON은 `yyyy-MM-dd`다.
public struct LocalDate: Sendable, Hashable, Comparable, Codable, CustomStringConvertible {
    public let year: Int
    public let month: Int
    public let day: Int

    public init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    /// 그 시각이 속한 가족 시간대의 날짜.
    public init(_ date: Date) {
        let parts = FamilyCalendar.calendar.dateComponents([.year, .month, .day], from: date)
        self.init(year: parts.year ?? 0, month: parts.month ?? 0, day: parts.day ?? 0)
    }

    /// `yyyy-MM-dd`. 형식이 다르거나 없는 날짜면 nil이다.
    public init?(string: String) {
        let parts = string.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[0].count == 4, parts[1].count == 2, parts[2].count == 2,
              let year = Int(parts[0]), let month = Int(parts[1]), let day = Int(parts[2])
        else { return nil }
        let candidate = LocalDate(year: year, month: month, day: day)
        guard let start = candidate.makeStartOfDay(), LocalDate(start) == candidate else { return nil }
        self = candidate
    }

    /// 그날 0시 (가족 시간대).
    public var startOfDay: Date {
        makeStartOfDay() ?? Date(timeIntervalSince1970: 0)
    }

    /// 그날의 하루 중 시각 (가족 시간대).
    public func at(_ time: LocalTime) -> Date {
        startOfDay.addingTimeInterval(TimeInterval(time.hour * 3600 + time.minute * 60))
    }

    public func adding(days: Int) -> LocalDate {
        LocalDate(startOfDay.addingTimeInterval(TimeInterval(days * 86400) + 3600))
    }

    public var description: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    public static func < (lhs: LocalDate, rhs: LocalDate) -> Bool {
        (lhs.year, lhs.month, lhs.day) < (rhs.year, rhs.month, rhs.day)
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let text = try container.decode(String.self)
        guard let value = LocalDate(string: text) else {
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "yyyy-MM-dd가 아니다")
        }
        self = value
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(description)
    }

    private func makeStartOfDay() -> Date? {
        FamilyCalendar.calendar.date(from: DateComponents(year: year, month: month, day: day))
    }
}
