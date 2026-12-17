/// 앱을 열 때 서버가 알려 주는 것(10-exceptions 7절). 백엔드에 이 API가 없어 실제 서버에서는 비어 있다(spec #44).
public struct AppNotice: Sendable, Codable, Equatable {
    /// 이 버전보다 낮으면 업데이트해야 쓸 수 있다
    public let minimumVersion: String?
    /// 이 날부터 이용약관이 바뀐다(NOTI-9)
    public let termsChangesOn: LocalDate?

    public init(minimumVersion: String? = nil, termsChangesOn: LocalDate? = nil) {
        self.minimumVersion = minimumVersion
        self.termsChangesOn = termsChangesOn
    }

    /// `1.2.10`은 `1.2.9`보다 새것이다. 최소 버전이 없으면 업데이트를 요구하지 않는다
    public func requiresUpdate(current: String) -> Bool {
        guard let minimumVersion else { return false }
        var lhs = Self.parts(current)
        var rhs = Self.parts(minimumVersion)
        let count = max(lhs.count, rhs.count)
        lhs += Array(repeating: 0, count: count - lhs.count)
        rhs += Array(repeating: 0, count: count - rhs.count)
        return lhs.lexicographicallyPrecedes(rhs)
    }

    /// `1.0`과 `1.0.0`은 같은 버전이다. 없는 자리는 0이다
    private static func parts(_ version: String) -> [Int] {
        version.split(separator: ".").map { Int($0) ?? 0 }
    }
}
