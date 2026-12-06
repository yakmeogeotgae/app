import Foundation

/// 정한 시각에서 시작해 기기 시계와 같은 빠르기로 흐르는 시계. 디버그 빌드에서 시안의 시각으로 열고
/// 경계 시각의 다시 불러오기(M8)를 보려고 쓴다.
public struct ShiftedClock: AppClock {
    private let offset: TimeInterval
    private let base: AppClock

    public init(startingAt start: Date, base: AppClock = SystemClock()) {
        self.base = base
        offset = start.timeIntervalSince(base.now)
    }

    public var now: Date {
        base.now.addingTimeInterval(offset)
    }
}
