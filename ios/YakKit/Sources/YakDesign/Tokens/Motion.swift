// 약먹었개 모션 토큰 (12-motion-and-interactions.md 0절, 성격: 또렷하게)
// 길이·곡선은 이 파일에만 둬요. 화면에서 숫자를 직접 쓰지 않아요.
// 동작 줄이기(@Environment(\.accessibilityReduceMotion))가 켜지면 이동·크기·흔들림을 0.15초 페이드로 바꿔요. 햅틱은 그대로예요.

import SwiftUI

public enum Motion {
    // 길이 (초)
    public static let press: Double = 0.08         // 누름 0.96배
    public static let release: Double = 0.15       // 손 떼면 1배
    public static let swap: Double = 0.12          // 배지·상태 바뀜 (M1)
    public static let fast: Double = 0.20
    public static let normal: Double = 0.30
    public static let sheet: Double = 0.35
    public static let progress: Double = 0.50      // 숫자·진행바
    public static let reducedFade: Double = 0.15
    public static let undoWindow: Double = 5       // 되돌리기 토스트
    public static let skeletonDelay: Double = 0.30 // 이보다 빠르면 뼈대 안 보여 줌
    public static let splashMax: Double = 1.2

    public static let pressScale: CGFloat = 0.96
    /// 흔들림 (M4 충돌, M12 코드 틀림): 0 → -8 → 8 → -6 → 6 → 0, 0.3초
    public static let shakeOffsets: [CGFloat] = [0, -8, 8, -6, 6, 0]

    // 곡선
    /// 들어올 때 cubic-bezier(.2,.8,.2,1)
    public static func enter(_ duration: Double = normal) -> Animation {
        .timingCurve(0.2, 0.8, 0.2, 1, duration: duration)
    }
    /// 바뀔 때 cubic-bezier(.3,0,0,1) (M1 배지)
    public static func swapCurve(_ duration: Double = swap) -> Animation {
        .timingCurve(0.3, 0, 0, 1, duration: duration)
    }
    /// 나갈 때 easeIn
    public static func exit(_ duration: Double = fast) -> Animation {
        .easeIn(duration: duration)
    }
    /// 시트·토스트·당김 복귀 스프링 (mass 1, stiffness 420, damping 30)
    public static let spring: Animation = .interpolatingSpring(mass: 1, stiffness: 420, damping: 30)
    /// 보상 순간(발도장, 마지막 약 마스코트, 다 챙김)만 통통
    public static let bouncy: Animation = .spring(response: 0.42, dampingFraction: 0.55)

    /// 동작 줄이기를 반영한 애니메이션
    public static func resolve(_ animation: Animation, reduceMotion: Bool) -> Animation {
        reduceMotion ? .easeInOut(duration: reducedFade) : animation
    }
}

// MARK: - 누름 효과 (모든 버튼·줄)

/// 누름의 모양과 움직임. 동작 줄이기면 크기 대신 불투명도를 0.15초 페이드로 바꾼다.
struct PressFeedback: Equatable {
    /// 동작 줄이기에서 누른 동안의 불투명도
    static let reducedOpacity: Double = 0.7

    let scale: CGFloat
    let opacity: Double
    let animation: Animation

    static func of(isPressed: Bool, reduceMotion: Bool) -> PressFeedback {
        let animation = isPressed ? Animation.easeOut(duration: Motion.press) : .easeOut(duration: Motion.release)
        return PressFeedback(
            scale: isPressed && !reduceMotion ? Motion.pressScale : 1,
            opacity: isPressed && reduceMotion ? reducedOpacity : 1,
            animation: Motion.resolve(animation, reduceMotion: reduceMotion)
        )
    }
}

public struct PressScaleStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    public init() {}
    public func makeBody(configuration: Configuration) -> some View {
        let feedback = PressFeedback.of(isPressed: configuration.isPressed, reduceMotion: reduceMotion)
        configuration.label
            .scaleEffect(feedback.scale)
            .opacity(feedback.opacity)
            .animation(feedback.animation, value: configuration.isPressed)
    }
}

// MARK: - 흔들림

public struct ShakeEffect: GeometryEffect {
    public var progress: CGFloat
    public init(progress: CGFloat) { self.progress = progress }
    public var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }
    public func effectValue(size: CGSize) -> ProjectionTransform {
        let o = Motion.shakeOffsets
        // progress는 흔들 때마다 1씩 커져요. 소수 부분만 써서 매번 0에서 시작해 0으로 끝나요.
        let frac = progress - progress.rounded(.down)
        let t = frac * CGFloat(o.count - 1)
        let i = min(Int(t), o.count - 2)
        let x = o[i] + (o[i + 1] - o[i]) * (t - CGFloat(i))
        return ProjectionTransform(CGAffineTransform(translationX: x, y: 0))
    }
}

public extension View {
    /// trigger 값이 바뀔 때마다 0.3초 흔들어요. 동작 줄이기가 켜져 있으면 흔들지 않아요.
    func shake<T: Equatable>(trigger: T) -> some View {
        modifier(ShakeModifier(trigger: trigger))
    }
}

/// 흔들지 정한다. 동작 줄이기면 흔들지 않는다(M12).
enum ShakeRule {
    static func plays(reduceMotion: Bool) -> Bool {
        !reduceMotion
    }
}

private struct ShakeModifier<T: Equatable>: ViewModifier {
    let trigger: T
    @State private var progress: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    func body(content: Content) -> some View {
        content
            .modifier(ShakeEffect(progress: progress))
            .onChange(of: trigger) {
                guard ShakeRule.plays(reduceMotion: reduceMotion) else { return }
                withAnimation(.linear(duration: Motion.normal)) { progress += 1 }
            }
    }
}
