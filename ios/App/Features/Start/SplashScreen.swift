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
                SplashMascot(trigger: hasAppeared, steps: SplashPop.steps(reduceMotion: reduceMotion))
                    .padding(.bottom, StartLayout.mascotToTitle)
                VStack(spacing: Space.s8) {
                    Text("app_name")
                        .appFont(StartFont.splashBrand)
                    Text("splash_intro")
                        .appFont(AppFont.bodyStrong)
                }
                .foregroundStyle(AppColor.onAccent)
                .multilineTextAlignment(.center)
                .opacity(hasAppeared ? 1 : 0)
                .offset(y: hasAppeared || reduceMotion ? 0 : StartLayout.fadeUpOffset)
                SplashDots()
                    .padding(.top, Space.s28)
            }
            .padding(.horizontal, Space.screen)
            .accessibilityElement(children: .combine)
        }
        .accessibilityElement(children: .contain)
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

/// 로그인 확인을 기다리는 점 세 개(M13). 차례로 짙어지고, 동작 줄이기면 멈춘다.
struct SplashDots: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: Space.s6) {
            ForEach(0 ..< 3, id: \.self) { index in
                dot(index)
            }
        }
        .accessibilityHidden(true)
    }

    @ViewBuilder
    private func dot(_ index: Int) -> some View {
        let circle = Circle()
            .fill(AppColor.onAccent)
            .frame(width: ComponentSize.splashDot, height: ComponentSize.splashDot)
        if MotionRule.moves(reduceMotion: reduceMotion) {
            circle.phaseAnimator([0, 1, 2]) { view, lit in
                view.opacity(lit == index ? 1 : ComponentMotion.splashDotDim)
            } animation: { _ in
                .easeInOut(duration: ComponentMotion.splashDotPeriod / 3)
            }
        } else {
            circle
        }
    }
}

/// 마스코트 팝 0.6 → 1.05 → 1배 0.5초(M13). 동작 줄이기면 정지한다.
private struct SplashMascot: View {
    let trigger: Bool
    let steps: [SplashPop.Step]

    var body: some View {
        let mascot = Mascot(.happy, size: StartLayout.splashMascot, sticker: true)
        if !steps.isEmpty {
            mascot.keyframeAnimator(initialValue: SplashPop.start, trigger: trigger) { view, scale in
                view.scaleEffect(scale)
            } keyframes: { _ in
                for step in steps {
                    CubicKeyframe(step.scale, duration: step.duration)
                }
            }
        } else {
            mascot
        }
    }
}

/// 마스코트 팝의 단계(M13-Splash). 동작 줄이기면 단계가 없고 1배로 멈춘다.
enum SplashPop {
    struct Step: Equatable {
        let scale: CGFloat
        let duration: Double
    }

    static let start: CGFloat = StartLayout.popFrom

    static func steps(reduceMotion: Bool) -> [Step] {
        guard !reduceMotion else { return [] }
        return [
            Step(scale: StartLayout.popOver, duration: StartLayout.popRise),
            Step(scale: 1, duration: StartLayout.popSettle),
        ]
    }
}

#if DEBUG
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
            SplashViewModel(
                auth: AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore()),
                onFinish: { _ in }
            )
        }
    }
#endif
