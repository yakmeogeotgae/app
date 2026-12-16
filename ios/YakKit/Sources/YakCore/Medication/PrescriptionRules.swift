import Foundation

/// 처방을 걸거나 고칠 때 보내는 값. 고칠 때 `startDate`는 바뀌지 않는다(RX-3, RX-14).
public struct PrescriptionDraft: Sendable, Codable, Equatable {
    public let `repeat`: RepeatRule
    public let times: [DoseTime]
    public let startDate: LocalDate
    public let endDate: LocalDate?

    public init(repeat: RepeatRule, times: [DoseTime], startDate: LocalDate, endDate: LocalDate?) {
        self.repeat = `repeat`
        self.times = times
        self.startDate = startDate
        self.endDate = endDate
    }
}

/// 처방의 입력 규칙(RX-11, RX-15).
public enum PrescriptionRules {
    public static let amountStep = 0.5
    public static let amountMax = 999.9
    public static let intervalMin = 2

    /// 밤 11시 이후의 약은 늦게 기록할 수 없다(DOSE-14). 처방 화면의 경고이고 시간 판정은 아니다.
    public static func isLateDoseTime(_ time: LocalTime) -> Bool {
        time.hour >= 23
    }

    public static let intervalMax = 365

    public enum AmountError: Sendable, Equatable {
        /// 0이거나 숫자가 아니다
        case notPositive
        case tooLarge
        /// 소수 둘째 자리 이상
        case tooPrecise
    }

    public static func validate(amountText: String) -> Result<Double, AmountFailure> {
        let text = amountText.trimmingCharacters(in: .whitespaces)
        guard let value = Double(text), value.isFinite, value > 0 else { return .failure(.init(.notPositive)) }
        guard value <= amountMax else { return .failure(.init(.tooLarge)) }
        if let dot = text.firstIndex(of: "."), text[text.index(after: dot)...].count > 1 {
            return .failure(.init(.tooPrecise))
        }
        return .success(value)
    }

    public struct AmountFailure: Error, Sendable, Equatable {
        public let reason: AmountError

        public init(_ reason: AmountError) {
            self.reason = reason
        }
    }

    /// `+`와 `−`. 0.5씩 바꾸고, 0 아래나 상한 위로는 가지 않는다(05-prompts 5단계).
    public static func stepped(_ amount: Double, up: Bool) -> Double {
        let next = ((amount + (up ? amountStep : -amountStep)) * 10).rounded() / 10
        return next > 0 && next <= amountMax ? next : amount
    }
}

public extension RepeatRule {
    /// 그날이 먹이는 날인지(RX-11). `anchor`는 며칠마다를 세는 기준일이고, 그 앞의 날은 아니다.
    /// 매달 같은 날에서 그 날짜가 없는 달은 마지막 날이다.
    func occurs(on day: LocalDate, anchor: LocalDate) -> Bool {
        let calendar = FamilyCalendar.calendar
        switch self {
        case .daily:
            return true
        case let .weekdays(days):
            let index = (calendar.component(.weekday, from: day.startOfDay) + 5) % 7
            return days.contains(Weekday.allCases[index])
        case let .everyNDays(interval):
            let passed = calendar.dateComponents([.day], from: anchor.startOfDay, to: day.startOfDay).day ?? 0
            return interval > 0 && passed >= 0 && passed % interval == 0
        case let .monthlyDay(dayOfMonth):
            let length = calendar.range(of: .day, in: .month, for: day.startOfDay)?.count ?? 31
            return day.day == min(dayOfMonth, length)
        }
    }

    /// `from` 이후의 첫 먹이는 날. 400일 안에 없으면 nil이다.
    func nextDate(from: LocalDate, anchor: LocalDate) -> LocalDate? {
        (0 ..< 400).lazy.map { from.adding(days: $0) }.first { occurs(on: $0, anchor: anchor) }
    }
}
