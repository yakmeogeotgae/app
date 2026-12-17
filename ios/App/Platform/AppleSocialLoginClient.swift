import YakCore

/// Apple은 AuthenticationServices로, 그 밖의 수단은 `others`로 로그인한다(spec #42).
struct AppleSocialLoginClient: SocialLoginClient {
    let apple: any AppleAuthorizer
    let others: any SocialLoginClient

    func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String {
        guard provider == .apple else { return try await others.signIn(with: provider) }
        return try await apple.authorize().identityToken
    }
}
