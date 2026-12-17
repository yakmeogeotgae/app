import YakCore

/// 카카오는 SDK로, 그 밖의 수단은 `others`로 로그인한다(spec #41). Apple은 #42에서 붙인다.
struct KakaoSocialLoginClient: SocialLoginClient {
    let kakao: any KakaoGateway
    let others: any SocialLoginClient

    func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String {
        guard provider == .kakao else { return try await others.signIn(with: provider) }
        do {
            let token = try await kakaoToken()
            await kakao.clearToken()
            return token
        } catch {
            throw await kakao.isCancel(error) ? .canceled : .failed
        }
    }

    /// 카카오톡으로 로그인하고, 취소가 아닌 이유로 실패하면 카카오계정(웹)으로 한다(AC-1, AC-2).
    @MainActor
    private func kakaoToken() async throws -> String {
        do {
            return try await kakao.loginWithTalk()
        } catch {
            guard !kakao.isCancel(error) else { throw error }
            return try await kakao.loginWithAccount()
        }
    }
}
