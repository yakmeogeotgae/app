import YakCore

/// 소셜 로그인이 끝나지 않은 이유(MEM-1, 10-exceptions 1절).
enum SocialLoginError: Error, Equatable {
    /// 사용자가 취소함. 아무것도 보여 주지 않는다
    case canceled
    /// 네트워크, SDK 오류. 로그인하지 못했어요 다이얼로그를 보여 준다
    case failed
}

/// 카카오·Apple SDK의 로그인. 성공하면 서버에 넘길 소셜 토큰을 준다.
/// 카카오는 `KakaoSocialLoginClient`, Apple은 `AppleSocialLoginClient`다.
protocol SocialLoginClient: Sendable {
    func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String
}

#if DEBUG
    /// SDK를 연결하기 전의 목. 정한 결과를 그대로 준다. 기본은 성공이다.
    struct MockSocialLoginClient: SocialLoginClient {
        var failure: SocialLoginError?

        init(failure: SocialLoginError? = nil) {
            self.failure = failure
        }

        func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String {
            if let failure {
                throw failure
            }
            return "PLACEHOLDER_\(provider.rawValue)_TOKEN"
        }
    }
#endif

/// 실제 SDK가 없는 수단. Release의 끝에 두고, 부르면 실패로 알린다
struct UnavailableSocialLoginClient: SocialLoginClient {
    func signIn(with _: SocialProvider) async throws(SocialLoginError) -> String {
        throw .failed
    }
}
