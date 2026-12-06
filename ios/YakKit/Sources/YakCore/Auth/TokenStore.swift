/// 서버 토큰의 저장소. 앱은 Keychain 구현(`KeychainStore`)을 쓴다(ADR-0010).
public protocol TokenStore: Sendable {
    func load() async throws -> AuthTokens?
    func save(_ tokens: AuthTokens) async throws
    func clear() async throws
}

/// 메모리에만 두는 저장소. 테스트와 프리뷰가 쓴다.
public actor InMemoryTokenStore: TokenStore {
    private var tokens: AuthTokens?

    public init(tokens: AuthTokens? = nil) {
        self.tokens = tokens
    }

    public func load() -> AuthTokens? {
        tokens
    }

    public func save(_ tokens: AuthTokens) {
        self.tokens = tokens
    }

    public func clear() {
        tokens = nil
    }
}
