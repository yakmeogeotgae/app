import Observation
import YakCore

/// 시작 흐름의 화면 이동(04 6절). 뷰모델은 이동을 요청만 한다(architecture.md 화면 이동).
@Observable
@MainActor
final class AppFlow {
    private(set) var phase: AppPhase
    /// 로그인 화면으로 돌아오면(빈 경로) 가입 초안의 소셜 토큰을 지운다.
    var onboardingPath: [OnboardingRoute] {
        didSet {
            if onboardingPath.isEmpty {
                signupDraft = nil
            }
        }
    }

    private(set) var signupDraft: SignupDraft?

    init(phase: AppPhase = .splash, onboardingPath: [OnboardingRoute] = [], signupDraft: SignupDraft? = nil) {
        self.phase = phase
        self.onboardingPath = onboardingPath
        self.signupDraft = signupDraft
    }

    /// 디버그 시작 화면(`-YakScreen`)으로 연다. 없으면 스플래시다.
    convenience init(start screen: LaunchOptions.Screen?) {
        let draft = SignupDraft(provider: .kakao, providerToken: "PLACEHOLDER_KAKAO_TOKEN")
        switch screen {
        case nil, .splash: self.init()
        case .login: self.init(phase: .onboarding)
        case .terms: self.init(phase: .onboarding, onboardingPath: [.terms], signupDraft: draft)
        case .signupProfile: self.init(phase: .onboarding, onboardingPath: [.terms, .signupProfile], signupDraft: draft)
        }
    }

    /// 로그인 상태 확인, 로그인, 가입이 정한 곳으로 간다. 가입 초안은 지운다.
    func go(to destination: LaunchDestination) {
        signupDraft = nil
        onboardingPath = []
        switch destination {
        case .login: phase = .onboarding
        case .familyStart: phase = .familyStart
        case .main: phase = .main
        }
    }

    /// 회원이 아닌 소셜 계정이다. 약관부터 가입한다(MEM-3).
    func startSignup(provider: SocialProvider, providerToken: String) {
        signupDraft = SignupDraft(provider: provider, providerToken: providerToken)
        onboardingPath = [.terms]
    }

    /// 필수 3개에 동의했다(MEM-13).
    func agreeToTerms() {
        guard signupDraft != nil, onboardingPath.last == .terms else { return }
        onboardingPath.append(.signupProfile)
    }
}
