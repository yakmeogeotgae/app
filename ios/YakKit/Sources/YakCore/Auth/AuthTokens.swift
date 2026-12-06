/// 서버가 준 토큰. Keychain에만 둔다(ADR-0010). 로그에 남기지 않는다.
public struct AuthTokens: Sendable, Codable, Equatable {
    public let accessToken: String
    public let refreshToken: String

    public init(accessToken: String, refreshToken: String) {
        self.accessToken = accessToken
        self.refreshToken = refreshToken
    }
}

extension AuthTokens: CustomStringConvertible {
    /// 실수로 로그에 찍혀도 원문이 나오지 않게 한다.
    public var description: String {
        "AuthTokens(<redacted>)"
    }
}
