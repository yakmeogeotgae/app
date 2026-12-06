/// 가입 요청(백엔드 spec 15 `POST /v1/members`). 동의 3개는 MEM-13이다.
public struct SignupRequest: Sendable, Codable, Equatable {
    public let provider: SocialProvider
    public let providerToken: String
    public let nickname: String
    public let profileIcon: String
    public let termsAgreed: Bool
    public let privacyAgreed: Bool
    public let ageConfirmed: Bool

    public init(
        provider: SocialProvider,
        providerToken: String,
        nickname: String,
        profileIcon: String,
        termsAgreed: Bool,
        privacyAgreed: Bool,
        ageConfirmed: Bool
    ) {
        self.provider = provider
        self.providerToken = providerToken
        self.nickname = nickname
        self.profileIcon = profileIcon
        self.termsAgreed = termsAgreed
        self.privacyAgreed = privacyAgreed
        self.ageConfirmed = ageConfirmed
    }
}

extension SignupRequest: CustomStringConvertible {
    /// 소셜 토큰과 닉네임을 로그에 남기지 않는다(architecture.md 보안의 기본).
    public var description: String {
        "SignupRequest(provider: \(provider.rawValue), <redacted>)"
    }
}
