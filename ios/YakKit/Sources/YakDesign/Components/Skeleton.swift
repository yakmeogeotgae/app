import SwiftUI

/// 처음 불러오기의 뼈대(12-motion M11). 0.3초 안에 오면 아무것도 보이지 않는다.
/// 넘으면 soft 면이 1.2초 주기로 옅어졌다 짙어진다. 동작 줄이기면 멈춘 뼈대다.
public struct SkeletonList: View {
    private let rows = 4
    @State private var isVisible = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init() {}

    public var body: some View {
        Group {
            if isVisible {
                if !MotionRule.moves(reduceMotion: reduceMotion) {
                    content
                } else {
                    content.phaseAnimator([1, ComponentMotion.skeletonDim]) { view, opacity in
                        view.opacity(opacity)
                    } animation: { _ in
                        .easeInOut(duration: ComponentMotion.skeletonPulse / 2)
                    }
                }
            } else {
                Color.clear
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .accessibilityHidden(true)
        .task {
            do {
                try await Task.sleep(for: .seconds(Motion.skeletonDelay))
            } catch {
                return
            }
            isVisible = true
        }
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 0) {
            bar(ComponentSize.skeletonSubtitle)
                .padding(.vertical, Space.s10)
            ForEach(0 ..< rows, id: \.self) { _ in
                HStack(spacing: Space.s12) {
                    Circle()
                        .fill(AppColor.soft)
                        .frame(width: ComponentSize.skeletonAvatar, height: ComponentSize.skeletonAvatar)
                    VStack(alignment: .leading, spacing: Space.s6) {
                        bar(ComponentSize.skeletonTitle)
                        bar(ComponentSize.skeletonSubtitle)
                    }
                    Spacer(minLength: 0)
                    RoundedRectangle(cornerRadius: Radius.doseButton, style: .continuous)
                        .fill(AppColor.soft)
                        .frame(width: ComponentSize.skeletonButton.width, height: ComponentSize.skeletonButton.height)
                }
                .padding(.vertical, Space.rowVertical)
            }
        }
        .padding(.horizontal, Space.screen)
        .padding(.top, Space.s8)
    }

    private func bar(_ size: CGSize) -> some View {
        Capsule()
            .fill(AppColor.soft)
            .frame(width: size.width, height: size.height)
    }
}

#Preview("화이트") {
    SkeletonList()
        .background(AppColor.page)
        .preferredColorScheme(.light)
}

#Preview("다크") {
    SkeletonList()
        .background(AppColor.page)
        .preferredColorScheme(.dark)
}
