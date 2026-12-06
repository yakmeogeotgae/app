import Foundation
import os
@testable import YakCore

/// 테스트에서 시간을 앞으로 보내는 시계. 기다리지 않고 시각만 바꾼다.
final class MutableClock: AppClock {
    private let current: OSAllocatedUnfairLock<Date>

    init(_ now: Date) {
        current = OSAllocatedUnfairLock(initialState: now)
    }

    var now: Date {
        current.withLock { $0 }
    }

    func advance(seconds: TimeInterval) {
        current.withLock { $0 = $0.addingTimeInterval(seconds) }
    }

    func set(_ date: Date) {
        current.withLock { $0 = date }
    }
}

/// 시안(App-2-Home)의 날과 시각
enum DesignTime {
    static let day = LocalDate(year: 2026, month: 12, day: 4)

    static func at(_ hour: Int, _ minute: Int, _ second: Int = 0) -> Date {
        day.at(LocalTime(hour: hour, minute: minute)).addingTimeInterval(TimeInterval(second))
    }

    /// 오후 8:10
    static let now = at(20, 10)
}
