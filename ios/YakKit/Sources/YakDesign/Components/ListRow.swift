import SwiftUI

/// 목록 줄 (14-components.md 8절).
/// [왼쪽 아이콘·아바타] 12 [제목 16/700, 보조 13.5 sub] [오른쪽] [›], 위아래 13, 아래 line.
/// 지우는 일의 줄(가족 삭제)은 제목을 miss 색으로 둔다(App-5-Family).
public struct ListRow<Leading: View, Trailing: View>: View {
    private let title: String
    private let titleColor: Color
    private let subtitle: String?
    private let showsChevron: Bool
    private let showsDivider: Bool
    private let action: () -> Void
    private let leading: Leading
    private let trailing: Trailing

    public init(
        title: String,
        titleColor: Color = AppColor.text,
        subtitle: String? = nil,
        showsChevron: Bool = true,
        showsDivider: Bool = true,
        action: @escaping () -> Void,
        @ViewBuilder leading: () -> Leading = { EmptyView() },
        @ViewBuilder trailing: () -> Trailing = { EmptyView() }
    ) {
        self.title = title
        self.titleColor = titleColor
        self.subtitle = subtitle
        self.showsChevron = showsChevron
        self.showsDivider = showsDivider
        self.action = action
        self.leading = leading()
        self.trailing = trailing()
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: Space.s12) {
                leading
                VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                    Text(title)
                        .appFont(AppFont.rowTitle)
                        .foregroundStyle(titleColor)
                    if let subtitle {
                        Text(subtitle)
                            .appFont(AppFont.sub13_5)
                            .foregroundStyle(AppColor.sub)
                    }
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                trailing
                if showsChevron {
                    AppIcon.chevR.image(size: Size.iconButton)
                        .foregroundStyle(AppColor.hint)
                        .accessibilityHidden(true)
                }
            }
            .padding(.vertical, Space.rowVertical)
            .frame(minHeight: Size.touch)
            .overlay(alignment: .bottom) {
                if showsDivider {
                    Rectangle()
                        .fill(AppColor.line)
                        .frame(height: Stroke.card)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
    }
}

#Preview("화이트") {
    ListRowPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    ListRowPreview()
        .preferredColorScheme(.dark)
}

private struct ListRowPreview: View {
    var body: some View {
        VStack(spacing: 0) {
            ListRow(title: "콩이", subtitle: "강아지 · 약 2개", action: {}) {
                PetAvatar(icon: .dog1)
            }
            ListRow(title: "누나", subtitle: "가족장", action: {}) {
                MemberAvatar(icon: .sun, size: Size.petAvatarRow)
            } trailing: {
                StatusBadge("가족장", kind: .accent, icon: .crown)
            }
        }
        .padding(.horizontal, Space.screen)
        .background(AppColor.page)
    }
}
