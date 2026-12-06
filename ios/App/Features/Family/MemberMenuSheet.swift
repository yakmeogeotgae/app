import SwiftUI
import YakCore
import YakDesign

/// G9-MemberMenu. 가족장이 구성원의 `⋯`를 누르면 열린다(FAM-14).
struct MemberMenuSheet: View {
    let item: MemberMenuItem
    let onKick: () -> Void
    let onClose: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: Space.s14) {
                MemberAvatar(icon: item.member.icon.flatMap(MemberIcon.init(rawValue:)), size: FamilyLayout.menuAvatar)
                VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                    Text(item.name)
                        .appFont(AppFont.sheetTitle)
                        .foregroundStyle(AppColor.text)
                        .accessibilityAddTraits(.isHeader)
                    if let joined = item.joined {
                        Text(joined)
                            .appFont(AppFont.sub14)
                            .foregroundStyle(AppColor.sub)
                    }
                }
            }
            .padding(.bottom, Space.s16)
            ListRow(
                title: item.kickTitle,
                titleColor: AppColor.miss,
                subtitle: String(localized: "member_menu_kick_note"),
                showsChevron: false,
                showsDivider: false,
                action: onKick,
                leading: { RowIcon(icon: .logout, color: AppColor.miss) }
            )
            .accessibilityIdentifier("MemberMenuKick")
            .padding(.bottom, Space.s16)
            AppButton(String(localized: "common_close"), kind: .secondary, action: onClose)
                .accessibilityIdentifier("MemberMenuClose")
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("MemberMenuSheet")
    }
}

#Preview("화이트") {
    Color.clear
        .appSheet(isPresented: .constant(true)) {
            MemberMenuSheet(item: .previewDad, onKick: {}, onClose: {})
        }
        .preferredColorScheme(.light)
}

#Preview("다크") {
    Color.clear
        .appSheet(isPresented: .constant(true)) {
            MemberMenuSheet(item: .previewDad, onKick: {}, onClose: {})
        }
        .preferredColorScheme(.dark)
}

private extension MemberMenuItem {
    static let previewDad = MemberMenuItem(
        member: FamilyMember(id: MockData.ID.dad, nickname: "아빠", icon: "leaf", leader: false, joinedAt: nil),
        name: "아빠",
        joined: "11월 20일에 참여했어요",
        kickTitle: "콩이네에서 내보내기"
    )
}
