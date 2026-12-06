import Foundation

/// 이 기기에서 로그인한 수단. 서버의 내 정보에 없어(백엔드 spec 16) 설정(G1)의 `로그아웃` 줄이 이 값을 보인다.
public protocol LoginProviderStore: Sendable {
    func load() async -> SocialProvider?
    func save(_ provider: SocialProvider) async
    func clear() async
}

/// App Group `UserDefaults`에 둔다(ADR-0010). 값은 `KAKAO`나 `APPLE`이다.
public struct UserDefaultsLoginProviderStore: LoginProviderStore {
    public static let key = "loginProvider"
    /// App Group의 이름. nil이면 앱의 기본 저장소다
    private let suiteName: String?

    public init(suiteName: String?) {
        self.suiteName = suiteName
    }

    public func load() async -> SocialProvider? {
        defaults.string(forKey: Self.key).flatMap(SocialProvider.init(rawValue:))
    }

    public func save(_ provider: SocialProvider) async {
        defaults.set(provider.rawValue, forKey: Self.key)
    }

    public func clear() async {
        defaults.removeObject(forKey: Self.key)
    }

    private var defaults: UserDefaults {
        suiteName.flatMap(UserDefaults.init(suiteName:)) ?? .standard
    }
}

/// 테스트와 프리뷰용.
public actor InMemoryLoginProviderStore: LoginProviderStore {
    private var provider: SocialProvider?

    public init(provider: SocialProvider? = nil) {
        self.provider = provider
    }

    public func load() -> SocialProvider? {
        provider
    }

    public func save(_ provider: SocialProvider) {
        self.provider = provider
    }

    public func clear() {
        provider = nil
    }
}
