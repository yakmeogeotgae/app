import Foundation

/// 마지막으로 본 가족의 ID(05-prompts 3-iOS). 앱을 다시 열면 이 가족을 먼저 연다.
public protocol LastFamilyStore: Sendable {
    func load() async -> String?
    func save(_ familyId: String) async
    /// 로그아웃하거나 탈퇴하면 지운다(spec #34 AC-14)
    func clear() async
}

/// App Group `UserDefaults`에 둔다. 나중에 위젯과 워치가 같은 값을 읽는다(04 11절, ADR-0010).
/// 값은 가족 ID 하나다. 가족 이름은 남기지 않는다.
public struct UserDefaultsLastFamilyStore: LastFamilyStore {
    public static let key = "lastFamilyId"
    /// App Group의 이름. nil이면 앱의 기본 저장소다(테스트, App Group 설정이 없는 빌드)
    private let suiteName: String?

    public init(suiteName: String?) {
        self.suiteName = suiteName
    }

    public func load() async -> String? {
        defaults.string(forKey: Self.key)
    }

    public func save(_ familyId: String) async {
        defaults.set(familyId, forKey: Self.key)
    }

    public func clear() async {
        defaults.removeObject(forKey: Self.key)
    }

    private var defaults: UserDefaults {
        suiteName.flatMap(UserDefaults.init(suiteName:)) ?? .standard
    }
}

/// 테스트와 프리뷰용.
public actor InMemoryLastFamilyStore: LastFamilyStore {
    private var familyId: String?

    public init(familyId: String? = nil) {
        self.familyId = familyId
    }

    public func load() -> String? {
        familyId
    }

    public func save(_ familyId: String) {
        self.familyId = familyId
    }

    public func clear() {
        familyId = nil
    }
}
