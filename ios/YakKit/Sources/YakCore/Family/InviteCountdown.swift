import Foundation

/// 초대 코드의 남은 시간(FAM-5, 10-exceptions 2절).
public enum InviteRemaining: Sendable, Equatable {
    /// 올림한 분이 60분 이상. `{h}시간 {m}분 남았어요`
    case hoursAndMinutes(hours: Int, minutes: Int)
    /// 올림한 분이 59분 이하. `{m}분 남았어요`(warn 색)
    case minutes(Int)
    /// 만료. 카드가 코드 만들기 전 모양이 된다
    case expired
}

/// 초대 코드의 남은 시간을 센다. 남은 분은 올림한다(spec #33 "AI가 정한 것"). 순수 함수다.
public enum InviteCountdown {
    public static func remaining(expiresAt: Date, now: Date) -> InviteRemaining {
        let minutes = remainingMinutes(expiresAt: expiresAt, now: now)
        guard minutes > 0 else { return .expired }
        guard minutes >= 60 else { return .minutes(minutes) }
        return .hoursAndMinutes(hours: minutes / 60, minutes: minutes % 60)
    }

    /// 보여 줄 글자가 다음에 바뀌는 시각. 만료됐으면 nil이다.
    public static func nextChange(expiresAt: Date, now: Date) -> Date? {
        let minutes = remainingMinutes(expiresAt: expiresAt, now: now)
        guard minutes > 0 else { return nil }
        return expiresAt.addingTimeInterval(-Double((minutes - 1) * 60))
    }

    private static func remainingMinutes(expiresAt: Date, now: Date) -> Int {
        let seconds = expiresAt.timeIntervalSince(now)
        guard seconds > 0 else { return 0 }
        return Int((seconds / 60).rounded(.up))
    }
}
