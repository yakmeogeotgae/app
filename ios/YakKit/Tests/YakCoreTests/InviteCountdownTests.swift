import Foundation
import Testing
@testable import YakCore

struct InviteCountdownTests {
    private let expiresAt = DesignTime.now

    private func remaining(seconds: TimeInterval) -> InviteRemaining {
        InviteCountdown.remaining(expiresAt: expiresAt, now: expiresAt.addingTimeInterval(-seconds))
    }

    @Test("시안의 23시간 12분이 남으면 23시간 12분이다 [#33 AC-3, App-5-Family]")
    func designSample() {
        #expect(remaining(seconds: 23 * 3600 + 12 * 60) == .hoursAndMinutes(hours: 23, minutes: 12))
    }

    @Test(
        "남은 분은 올림하고, 올림한 분이 60분 이상이면 시간과 분이다 [#33 AC-3, FAM-5]",
        arguments: [
            (3601.0, InviteRemaining.hoursAndMinutes(hours: 1, minutes: 1)),
            (3600, .hoursAndMinutes(hours: 1, minutes: 0)),
            (3541, .hoursAndMinutes(hours: 1, minutes: 0)),
            (3540, .minutes(59)),
            (3539, .minutes(59)),
        ]
    )
    func hourBoundary(seconds: TimeInterval, expected: InviteRemaining) {
        #expect(remaining(seconds: seconds) == expected)
    }

    @Test(
        "1초라도 남으면 1분이고, 만료 시각부터는 만료다 [#33 AC-4, FAM-5]",
        arguments: [(1.0, InviteRemaining.minutes(1)), (0, .expired), (-1, .expired)]
    )
    func expiry(seconds: TimeInterval, expected: InviteRemaining) {
        #expect(remaining(seconds: seconds) == expected)
    }

    @Test("글자는 올림한 분이 하나 줄어드는 시각에 바뀌고, 마지막 1분은 만료 시각에 바뀐다 [#33 AC-3·AC-4]")
    func nextChange() {
        let now = expiresAt.addingTimeInterval(-(3 * 60 + 20))

        #expect(InviteCountdown.nextChange(expiresAt: expiresAt, now: now) == expiresAt.addingTimeInterval(-3 * 60))
        #expect(InviteCountdown.nextChange(expiresAt: expiresAt, now: expiresAt.addingTimeInterval(-30)) == expiresAt)
        #expect(InviteCountdown.nextChange(expiresAt: expiresAt, now: expiresAt) == nil)
    }
}
