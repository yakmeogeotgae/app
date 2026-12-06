import YakCore

/// 시작 흐름에서 로그인 화면 위에 쌓이는 화면(04 6절).
enum OnboardingRoute: Hashable {
    case terms
    case signupProfile
}

/// 앱이 지금 보여 주는 큰 단계.
enum AppPhase: Equatable {
    case splash
    /// 로그인 화면과 그 위의 약관, 가입 프로필
    case onboarding
    /// 내보내짐 안내(B6, NOTI-6)
    case kicked
    case familyStart
    case main
}

/// 가입에 쓸 소셜 로그인 결과. 메모리에만 두고 가입이 끝나면 지운다(MEM-3).
struct SignupDraft: Equatable {
    let provider: SocialProvider
    let providerToken: String
}

extension SignupDraft: CustomStringConvertible {
    /// 소셜 토큰을 로그에 남기지 않는다.
    var description: String {
        "SignupDraft(provider: \(provider.rawValue), <redacted>)"
    }
}
