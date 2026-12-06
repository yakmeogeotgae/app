/// 요일. JSON은 `MON` … `SUN`이다.
public enum Weekday: String, Sendable, Codable, CaseIterable {
    case monday = "MON"
    case tuesday = "TUE"
    case wednesday = "WED"
    case thursday = "THU"
    case friday = "FRI"
    case saturday = "SAT"
    case sunday = "SUN"
}

/// 처방의 반복 일정(RX-11).
/// JSON: `{"type": "DAILY" | "WEEKDAYS" | "EVERY_N_DAYS" | "MONTHLY_DAY", "weekdays"?, "intervalDays"?, "dayOfMonth"?}`
public enum RepeatRule: Sendable, Codable, Equatable, Hashable {
    /// 매일
    case daily
    /// 요일 지정
    case weekdays([Weekday])
    /// 며칠마다
    case everyNDays(Int)
    /// 매달 같은 날. 그 날짜가 없는 달은 마지막 날이다
    case monthlyDay(Int)

    private enum CodingKeys: String, CodingKey {
        case type, weekdays, intervalDays, dayOfMonth
    }

    private enum Kind: String, Codable {
        case daily = "DAILY"
        case weekdays = "WEEKDAYS"
        case everyNDays = "EVERY_N_DAYS"
        case monthlyDay = "MONTHLY_DAY"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        switch try container.decode(Kind.self, forKey: .type) {
        case .daily: self = .daily
        case .weekdays: self = try .weekdays(container.decode([Weekday].self, forKey: .weekdays))
        case .everyNDays: self = try .everyNDays(container.decode(Int.self, forKey: .intervalDays))
        case .monthlyDay: self = try .monthlyDay(container.decode(Int.self, forKey: .dayOfMonth))
        }
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        switch self {
        case .daily:
            try container.encode(Kind.daily, forKey: .type)
        case let .weekdays(days):
            try container.encode(Kind.weekdays, forKey: .type)
            try container.encode(days, forKey: .weekdays)
        case let .everyNDays(interval):
            try container.encode(Kind.everyNDays, forKey: .type)
            try container.encode(interval, forKey: .intervalDays)
        case let .monthlyDay(day):
            try container.encode(Kind.monthlyDay, forKey: .type)
            try container.encode(day, forKey: .dayOfMonth)
        }
    }
}
