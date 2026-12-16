import SwiftUI
import YakCore
import YakDesign

/// App-1-Login. 카카오로 시작하기, Apple로 시작하기(MEM-1).
struct LoginScreen: View {
    @State private var viewModel: LoginViewModel
    @State private var dialog: AppDialogContent?

    init(viewModel: LoginViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        ZStack {
            IntroBackground(hillHeight: StartLayout.loginHillHeight)
            GeometryReader { proxy in
                ScrollView {
                    VStack(spacing: 0) {
                        Spacer(minLength: Space.s24)
                        LoginIntro()
                        Spacer(minLength: Space.s24)
                        Spacer(minLength: Space.s24)
                        LoginActions(isSigningIn: viewModel.isSigningIn) { provider in
                            viewModel.signIn(with: provider)
                        }
                    }
                    .padding(.horizontal, Space.screen)
                    .padding(.bottom, Space.s8)
                    // 화면 높이는 최소 높이다. 큰 글자에서 내용이 더 길면 스크롤된다(AC-27).
                    .frame(minHeight: proxy.size.height)
                }
                .scrollBounceBehavior(.basedOnSize)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("LoginScreen")
        .onChange(of: viewModel.failedProvider) { _, provider in
            dialog = provider.map(failureDialog)
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }

    private func failureDialog(for provider: SocialProvider) -> AppDialogContent {
        AppDialogContent(
            title: String(localized: "login_failed_title"),
            message: provider == .kakao
                ? String(localized: "login_failed_message_kakao")
                : String(localized: "login_failed_message_apple"),
            actions: .single(AppDialogButton(String(localized: "common_ok"), kind: .primary) { [viewModel] in
                viewModel.dismissFailure()
            })
        )
    }
}

/// 마스코트, 앱 이름, 소개 두 줄
private struct LoginIntro: View {
    var body: some View {
        VStack(spacing: 0) {
            Mascot(.happy, size: StartLayout.loginMascot, sticker: true)
                .padding(.bottom, StartLayout.mascotToTitle)
            VStack(spacing: Space.s8) {
                Text("app_name")
                    .appFont(StartFont.loginBrand)
                    .accessibilityAddTraits(.isHeader)
                Text("login_intro")
                    .appFont(AppFont.bodyStrong)
            }
            .foregroundStyle(AppColor.onAccent)
            .multilineTextAlignment(.center)
        }
    }
}

/// 시작 버튼 두 개와 아래 안내
private struct LoginActions: View {
    let isSigningIn: Bool
    let onSignIn: (SocialProvider) -> Void

    var body: some View {
        VStack(spacing: Space.s10) {
            AppButton(String(localized: "login_kakao"), kind: .kakao, icon: .kakao) {
                onSignIn(.kakao)
            }
            .accessibilityIdentifier("LoginKakao")
            AppButton(String(localized: "login_apple"), kind: .apple, icon: .apple) {
                onSignIn(.apple)
            }
            .accessibilityIdentifier("LoginApple")
            Text("login_note")
                .appFont(AppFont.sub13)
                .foregroundStyle(AppColor.onAccent.opacity(StartLayout.introNoteOpacity))
                .multilineTextAlignment(.center)
                .padding(.top, Space.s8)
        }
        .allowsHitTesting(!isSigningIn)
    }
}

#if DEBUG
    #Preview("화이트") {
        LoginScreen(viewModel: .preview)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        LoginScreen(viewModel: .preview)
            .preferredColorScheme(.dark)
    }

    extension LoginViewModel {
        static var preview: LoginViewModel {
            LoginViewModel(
                socialLogin: MockSocialLoginClient(),
                auth: AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore()),
                onSignedIn: { _ in },
                onNeedsSignup: { _, _ in }
            )
        }
    }
#endif
