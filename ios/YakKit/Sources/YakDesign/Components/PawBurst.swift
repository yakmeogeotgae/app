import SwiftUI

/// 발도장 효과 (12-motion-and-interactions.md 3절 M3b). 먹였어요 완료 효과에만 쓴다.
/// 버튼에 `.overlay { PawBurst(trigger:) }`로 얹는다. `trigger`가 바뀔 때마다 버튼 양옆에
/// 발도장 두 개가 0.1초 차이로 찍히고 0.6초에 사라진다. 동작 줄이기가 켜져 있으면 그리지 않는다.
public struct PawBurst<Trigger: Equatable>: View {
    struct Paw: Equatable {
        let alignment: Alignment
        let delay: Double
    }

    private let trigger: Trigger
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init(trigger: Trigger) {
        self.trigger = trigger
    }

    nonisolated static func paws(reduceMotion: Bool) -> [Paw] {
        guard !reduceMotion else { return [] }
        return [
            Paw(alignment: .leading, delay: 0),
            Paw(alignment: .trailing, delay: ComponentMotion.pawStagger),
        ]
    }

    public var body: some View {
        ZStack {
            ForEach(Self.paws(reduceMotion: reduceMotion), id: \.delay) { paw in
                PawStamp(trigger: trigger, delay: paw.delay)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: paw.alignment)
                    .offset(x: paw.alignment == .leading ? -ComponentSize.pawSize : ComponentSize.pawSize)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private struct PawValues {
    var scale: CGFloat = ComponentMotion.pawStartScale
    var opacity: Double = 0
}

private struct PawStamp<Trigger: Equatable>: View {
    let trigger: Trigger
    let delay: Double

    var body: some View {
        Image(EffectImage.paw)
            .resizable()
            .scaledToFit()
            .frame(width: ComponentSize.pawSize, height: ComponentSize.pawSize)
            .keyframeAnimator(initialValue: PawValues(), trigger: trigger) { content, value in
                content
                    .scaleEffect(value.scale)
                    .opacity(value.opacity)
            } keyframes: { _ in
                KeyframeTrack(\.opacity) {
                    LinearKeyframe(0, duration: delay)
                    LinearKeyframe(1, duration: Motion.press)
                    LinearKeyframe(0, duration: ComponentMotion.pawFade)
                }
                KeyframeTrack(\.scale) {
                    LinearKeyframe(ComponentMotion.pawStartScale, duration: delay)
                    SpringKeyframe(1, duration: ComponentMotion.pawFade, spring: .bouncy)
                }
            }
    }
}

#Preview("화이트") {
    PawBurstPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    PawBurstPreview()
        .preferredColorScheme(.dark)
}

private struct PawBurstPreview: View {
    @State private var count = 0
    var body: some View {
        AppButton("먹였어요", size: .small, width: .hug) { count += 1 }
            .overlay { PawBurst(trigger: count) }
            .padding(Space.s28 * 2)
            .background(AppColor.page)
    }
}
