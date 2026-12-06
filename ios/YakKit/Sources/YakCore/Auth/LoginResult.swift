/// 로그인의 결과. 그 소셜 계정으로 가입한 회원이 없으면 `needsSignup`이다(백엔드 spec 21 AC-3 `MEMBER_NOT_SIGNED_UP`).
public enum LoginResult: Sendable, Equatable {
    case signedIn(AuthTokens)
    case needsSignup
}

/// 가입의 결과(백엔드 spec 15 AC-1).
public struct SignupResult: Sendable, Equatable {
    public let tokens: AuthTokens
    public let member: Member

    public init(tokens: AuthTokens, member: Member) {
        self.tokens = tokens
        self.member = member
    }
}
