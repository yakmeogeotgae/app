import Foundation

/// 현재 시각. 시간을 판정하는 코드는 `Date()`를 직접 부르지 않고 이것을 주입받는다.
public protocol AppClock: Sendable {
    var now: Date { get }
}

/// 기기의 시계.
public struct SystemClock: AppClock {
    public init() {}

    public var now: Date {
        Date() // lint-ui: allow 기기 시계의 유일한 구현. 다른 코드는 AppClock으로 읽는다
    }
}

/// 멈춘 시계. 테스트와 시안 재현에 쓴다.
public struct FixedClock: AppClock {
    public let now: Date

    public init(_ now: Date) {
        self.now = now
    }
}
