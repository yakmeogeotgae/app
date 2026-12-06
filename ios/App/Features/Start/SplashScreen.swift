import SwiftUI
import YakCore
import YakDesign

/// H1-Splash. 로그인 상태를 확인하는 동안 보인다. 확인이 끝나면 바로 넘어간다(M13-Splash).
struct SplashScreen: View {
    @State private var viewModel: SplashViewModel
    /// 스크린샷용. 참이면 확인하지 않고 머문다
    private let holds: Bool
    @State private var hasAppeared = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    init(viewModel: SplashViewModel, holds: Bool = false) {
        _viewModel = State(initialValue: viewModel)
        self.holds = holds
    }

    var body: some View {
        ZStack {
            IntroBackground(hillHeight: StartLayout.splashHillTop)
            VStack(spacing: 0) {
                Mascot(.happy, size: StartLayout.splashMascot, sticker: true)
                    .keyframeAnimator(initialValue: reduceMotion ? 1 : StartLayout.popFrom, trigger: hasAppeared) { view, scale in
                        view.scaleEffect(scale)
                    } keyframes: { _ in
                        if !reduceMotion {
                            CubicKeyframe(StartLayout.popOver, duration: StartLayout.popRise)
                            CubicKeyframe(1, duration: StartLayout.popSettle)
                        }
                    }
                    .padding(.bottom, StartLayout.mascotToTitle)
                VStack(spacing: Space.s8) {
                    Text("app_name")
                        .appFont(StartFont.brand)
                    Text("splash_intro")
                        .appFont(StartFont.intro)
                }
                .foregroundStyle(AppColor.onAccent)
                .multilineTextAlignment(.center)
                .opacity(hasAppeared ? 1 : 0)
                .offset(y: hasAppeared || reduceMotion ? 0 : StartLayout.fadeUpOffset)
            }
            .padding(.horizontal, Space.screen)
            .accessibilityElement(children: .combine)
        }
        .accessibilityIdentifier("SplashScreen")
        .task {
            withAnimation(Motion.resolve(Motion.enter(Motion.normal), reduceMotion: reduceMotion)) {
                hasAppeared = true
            }
            guard !holds else { return }
            await viewModel.start()
        }
    }
}

#Preview("화이트") {
    SplashScreen(viewModel: .preview, holds: true)
        .preferredColorScheme(.light)
}

#Preview("다크") {
    SplashScreen(viewModel: .preview, holds: true)
        .preferredColorScheme(.dark)
}

extension SplashViewModel {
    static var preview: SplashViewModel {
        SplashViewModel(auth: AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore()), onFinish: { _ in })
    }
}
