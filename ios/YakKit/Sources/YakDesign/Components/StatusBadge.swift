import SwiftUI

/// 배지 종류 (14-components.md 5절)
public enum StatusBadgeKind: CaseIterable, Sendable {
    case done, miss, skip, neutral, accent, info, warn

    var foreground: Color {
        switch self {
        case .done: AppColor.done
        case .miss: AppColor.miss
        case .skip: AppColor.skip
        case .neutral: AppColor.sub
        case .accent: AppColor.accent
        case .info: AppColor.info
        case .warn: AppColor.warn
        }
    }

    var background: Color {
        switch self {
        case .done: AppColor.doneBg
        case .miss: AppColor.missBg
        case .skip: AppColor.skipBg
        case .neutral: AppColor.soft
        case .accent: AppColor.tint
        case .info: AppColor.infoBg
        case .warn: AppColor.warnBg
        }
    }
}

/// 상태 배지. 모서리 999, 위아래 4 좌우 9, 12/700, 앞 아이콘 12.
public struct StatusBadge: View {
    private let text: String
    private let kind: StatusBadgeKind
    private let icon: AppIcon?
    @Environment(\.badgeCheckProgress) private var checkProgress

    public init(_ text: String, kind: StatusBadgeKind, icon: AppIcon? = nil) {
        self.text = text
        self.kind = kind
        self.icon = icon
    }

    public var body: some View {
        HStack(spacing: Space.s4) {
            if let icon {
                icon.image(size: ComponentSize.badgeIcon)
                    // M1 ③: 왼쪽부터 드러내 체크 선을 긋는 것처럼 보인다
                    .mask(alignment: .leading) { Rectangle().scaleEffect(x: checkProgress, anchor: .leading) }
                    .accessibilityHidden(true)
            }
            Text(text)
                .appFont(AppFont.badge)
        }
        .foregroundStyle(kind.foreground)
        .padding(ComponentInset.badge)
        .background(kind.background, in: Capsule())
    }
}

extension EnvironmentValues {
    /// 배지 아이콘이 드러난 정도(0~1). 방금 기록한 줄만 0에서 1로 바꾼다
    @Entry var badgeCheckProgress: CGFloat = 1
}

#Preview("화이트") {
    BadgePreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    BadgePreview()
        .preferredColorScheme(.dark)
}

private struct BadgePreview: View {
    var body: some View {
        VStack(spacing: Space.s8) {
            StatusBadge("먹임", kind: .done, icon: .check)
            StatusBadge("건너뜀", kind: .skip, icon: .skip)
            StatusBadge("놓침", kind: .miss)
            StatusBadge("가족장", kind: .accent, icon: .crown)
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
