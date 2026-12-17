import SwiftUI
import YakCore
import YakDesign

/// 앱의 뿌리. 시작 흐름(04 6절)의 단계마다 화면을 바꾼다.
// lint-ui: allow 화면 이동만 하는 앱의 뿌리라 혼자 그릴 모양이 없다
struct AppRootView: View {
    @State private var flow: AppFlow
    @State private var alerts: AlertsViewModel
    private let dependencies: AppDependencies

    init(dependencies: AppDependencies) {
        self.dependencies = dependencies
        _flow = State(initialValue: AppFlow(start: dependencies.launch.screen, session: dependencies.session))
        _alerts = State(initialValue: AlertsViewModel(
            auth: dependencies.auth,
            socialLogin: dependencies.socialLogin,
            providers: dependencies.providerStore,
            network: dependencies.network,
            permission: dependencies.permission,
            store: dependencies.alertStore,
            clock: dependencies.clock,
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0"
        ))
    }

    var body: some View {
        phaseView
            // 로그인한 채 탭이나 가족 시작에 들어가거나, 다시 로그인하거나, FCM 토큰이 바뀌면 이 기기를 등록한다(#43 AC-1).
            .task(id: RegisterKey(
                isSignedIn: isSignedIn,
                revision: dependencies.pushInbox.tokenRevision,
                reloadCount: alerts.reloadCount
            )) {
                guard isSignedIn, let token = await dependencies.pushTokens.currentToken() else { return }
                await dependencies.auth.registerDevice(deviceToken: token)
            }
            .modifier(SystemAlertsHost(
                alerts: alerts,
                legalLinks: dependencies.legalLinks,
                storeURL: dependencies.storeURL
            ))
            .onAppear {
                // 로그인 만료 뒤 다시 로그인하지 못하면 로그아웃처럼 로그인 화면으로 간다.
                alerts.onSignedOut = { [flow, dependencies] in
                    Task { // lint: task-ok 토큰을 지우는 일은 화면이 바뀌어도 끝나야 한다
                        try? await dependencies.tokenStore.clear()
                        await dependencies.providerStore.clear()
                        flow.signOut(toast: nil)
                    }
                }
            }
    }

    private struct RegisterKey: Equatable {
        let isSignedIn: Bool
        let revision: Int
        let reloadCount: Int
    }

    private var isSignedIn: Bool {
        flow.phase == .main || flow.phase == .familyStart
    }

    @ViewBuilder
    private var phaseView: some View {
        switch flow.phase {
        case .splash:
            SplashScreen(
                viewModel: SplashViewModel(
                    auth: dependencies.auth,
                    family: dependencies.family,
                    prepare: dependencies.applyLaunchSession,
                    onFinish: { [flow] in flow.go(to: $0) },
                    onRemoved: { [flow] in flow.showRemovalNotices($0) }
                ),
                holds: dependencies.launch.screen == .splash
            )
        case .onboarding:
            OnboardingStack(flow: flow, dependencies: dependencies)
        case .kicked:
            KickedScreen(viewModel: KickedViewModel(
                notices: flow.removalNotices,
                family: dependencies.family,
                onFinished: { [flow] in flow.finishRemovalNotices(next: $0) }
            ))
        case .familyStart:
            if let family = flow.petSetupFamily {
                PetSetup(flow: flow, dependencies: dependencies, family: family)
            } else {
                FamilyStartStack(flow: flow, dependencies: dependencies)
            }
        case .main:
            MainView(flow: flow, dependencies: dependencies, alerts: alerts)
        }
    }
}

/// 로그인 화면 위에 약관과 가입 프로필이 쌓인다. 뒤로 밀기 제스처를 살린다.
private struct OnboardingStack: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies
    /// 탈퇴한 뒤 `탈퇴했어요` 토스트(#34 AC-25)
    @State private var toast = ToastCenter()

    var body: some View {
        NavigationStack(path: $flow.onboardingPath) {
            LoginScreen(viewModel: LoginViewModel(
                socialLogin: dependencies.socialLogin,
                auth: dependencies.auth,
                onSignedIn: { [flow] in flow.go(to: $0) },
                onNeedsSignup: { [flow] in flow.startSignup(provider: $0, providerToken: $1) }
            ))
            .navigationDestination(for: OnboardingRoute.self) { route in
                switch route {
                case .terms:
                    TermsScreen(viewModel: makeTermsViewModel(), links: dependencies.legalLinks)
                case .signupProfile:
                    if let draft = flow.signupDraft {
                        SignupProfileScreen(viewModel: makeSignupProfileViewModel(draft: draft))
                    }
                }
            }
        }
        .toastHost(toast, bottomOffset: Space.s24)
        .onAppear {
            if let message = flow.consumeToast() {
                toast.show(AppToastItem(icon: .check, message: message))
            }
        }
    }
}

private extension OnboardingStack {
    func makeTermsViewModel() -> TermsViewModel {
        let viewModel = TermsViewModel(onContinue: { [flow] in flow.agreeToTerms() })
        if dependencies.launch.fillsDesignSample {
            viewModel.toggleAll()
        }
        return viewModel
    }

    func makeSignupProfileViewModel(draft: SignupDraft) -> SignupProfileViewModel {
        let viewModel = SignupProfileViewModel(
            draft: draft,
            auth: dependencies.auth,
            errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
            onSignedUp: { [flow] in flow.go(to: $0) }
        )
        if dependencies.launch.fillsDesignSample {
            viewModel.selectedIcon = "cloud"
            viewModel.nickname = "태풍"
        }
        if let nickname = dependencies.launch.sampleNickname {
            viewModel.nickname = nickname
        }
        return viewModel
    }
}

/// 입력 오류를 보여 주기 전에 기다리는 시간(10-exceptions 0절 "입력을 멈추고 0.4초 뒤")
enum StartTiming {
    static let errorDelay: Duration = .milliseconds(400)
}
