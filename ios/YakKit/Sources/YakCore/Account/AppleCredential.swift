/// Apple 로그인이 준 값. 탈퇴할 때 서버가 Apple 토큰을 해지하는 데 쓴다(백엔드 spec 68).
public struct AppleCredential: Sendable, Codable, Equatable {
    /// 5분 안에 한 번만 쓸 수 있다
    public let authorizationCode: String
    public let identityToken: String

    public init(authorizationCode: String, identityToken: String) {
        self.authorizationCode = authorizationCode
        self.identityToken = identityToken
    }
}
