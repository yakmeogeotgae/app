import SwiftUI

/// 배너 종류 (14-components.md 5절)
public enum InfoBannerKind: CaseIterable, Sendable {
    case info, warn, miss, accent, neutral

    var iconColor: Color {
        switch self {
        case .info: AppColor.info
        case .warn: AppColor.warn
        case .miss: AppColor.miss
        case .accent: AppColor.accent
        case .neutral: AppColor.sub
        }
    }

    var background: Color {
        switch self {
        case .info: AppColor.infoBg
        case .warn: AppColor.warnBg
        case .miss: AppColor.missBg
        case .accent: AppColor.tint
        case .neutral: AppColor.soft
        }
    }
}

/// 안내 배너. 모서리 14, 안쪽 12×14, 아이콘 18 + 본문 13.5/600(text), 오른쪽 행동 글자(선택).
public struct InfoBanner: View {
    private let text: String
    private let kind: InfoBannerKind
    private let icon: AppIcon
    private let actionTitle: String?
    private let action: (() -> Void)?

    public init(
        _ text: String,
        kind: InfoBannerKind,
        icon: AppIcon,
        actionTitle: String? = nil,
        action: (() -> Void)? = nil
    ) {
        self.text = text
        self.kind = kind
        self.icon = icon
        self.actionTitle = actionTitle
        self.action = action
    }

    public var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: Space.s10) {
            icon.image(size: Size.iconButton)
                .foregroundStyle(kind.iconColor)
                .alignmentGuide(.firstTextBaseline) { $0[VerticalAlignment.center] + Space.s4 }
                .accessibilityHidden(true)
            Text(text)
                .appFont(AppFont.banner)
                .foregroundStyle(AppColor.text)
                .frame(maxWidth: .infinity, alignment: .leading)
                .fixedSize(horizontal: false, vertical: true)
            if let actionTitle, let action {
                Button(action: action) {
                    Text(actionTitle)
                        .appFont(AppFont.label)
                        .foregroundStyle(AppColor.accent)
                        .frame(minWidth: Size.touch, minHeight: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
            }
        }
        .padding(actionTitle == nil ? ComponentInset.banner : bannerWithAction)
        .background(kind.background, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
    }

    /// 행동 글자가 있으면 누를 곳 44가 위아래 여백을 대신한다.
    private var bannerWithAction: EdgeInsets {
        EdgeInsets(top: 0, leading: ComponentInset.banner.leading, bottom: 0, trailing: ComponentInset.banner.trailing)
    }
}

#Preview("화이트") {
    BannerPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    BannerPreview()
        .preferredColorScheme(.dark)
}

private struct BannerPreview: View {
    var body: some View {
        VStack(spacing: Space.s8) {
            InfoBanner("고른 사람이 모두 10분 안에 이미 잔소리를 받았어요.", kind: .warn, icon: .hourglass)
            InfoBanner("오후 7:00 약 1개를 놓쳤어요.", kind: .miss, icon: .warn, actionTitle: "보기") {}
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
