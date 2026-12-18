import SwiftUI

/// 그날 마지막 약의 완료 효과 (12-motion-and-interactions.md 3절 M3c). 먹였어요 완료 효과에만 쓴다.
/// 배지에 `.overlay(alignment: .top) { DoneMascotPop(trigger:) }`로 얹는다. `trigger`가 바뀔 때마다
/// cheer 마스코트가 배지 위로 통통 튀어나와 웃고 내려가며 사라진다(0.6초). 동작 줄이기가 켜져 있으면 그리지 않는다.
public struct DoneMascotPop<Trigger: Equatable>: View {
    private let trigger: Trigger
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init(trigger: Trigger) {
        self.trigger = trigger
    }

    /// 동작 줄이기면 효과를 빼고 배지만 바꾼다(12-motion 3절).
    nonisolated static func plays(reduceMotion: Bool) -> Bool {
        !reduceMotion
    }

    /// 튀어나와 떠 있으므로 바닥 그림자를 끈다.
    static var mascot: Mascot {
        Mascot(.cheer, size: Size.mascotEmpty, shadow: false)
    }

    public var body: some View {
        if Self.plays(reduceMotion: reduceMotion) {
            Self.mascot
                .keyframeAnimator(initialValue: PopValues(), trigger: trigger) { content, value in
                    content
                        .scaleEffect(value.scale, anchor: .bottom)
                        .offset(y: value.rise)
                        .opacity(value.opacity)
                } keyframes: { _ in
                    let half = ComponentMotion.donePop / 2
                    KeyframeTrack(\.opacity) {
                        LinearKeyframe(1, duration: Motion.press)
                        LinearKeyframe(1, duration: half - Motion.press)
                        LinearKeyframe(0, duration: half)
                    }
                    KeyframeTrack(\.scale) {
                        SpringKeyframe(1, duration: half, spring: .bouncy)
                        LinearKeyframe(ComponentMotion.pawStartScale, duration: half)
                    }
                    KeyframeTrack(\.rise) {
                        SpringKeyframe(-Size.mascotEmpty, duration: half, spring: .bouncy)
                        LinearKeyframe(0, duration: half)
                    }
                }
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
    }
}

private struct PopValues {
    var scale: CGFloat = ComponentMotion.pawStartScale
    var rise: CGFloat = 0
    var opacity: Double = 0
}

#Preview("화이트") {
    DoneMascotPopPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    DoneMascotPopPreview()
        .preferredColorScheme(.dark)
}

private struct DoneMascotPopPreview: View {
    @State private var count = 0
    var body: some View {
        StatusBadge("먹임", kind: .done, icon: .check)
            .overlay(alignment: .top) { DoneMascotPop(trigger: count) }
            .onTapGesture { count += 1 }
            .padding(Space.s28 * 4)
            .background(AppColor.page)
    }
}
