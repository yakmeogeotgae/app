import SwiftUI
import YakCore
import YakDesign

/// 회원 아이콘 8개, 4개씩 두 줄. 고른 아이콘은 accent 링(A2, G4). 가입과 내 프로필이 함께 쓴다.
struct ProfileIconGrid: View {
    let icons: [String]
    @Binding var selection: String?

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 4)

    var body: some View {
        LazyVGrid(columns: columns, spacing: Space.s8) {
            ForEach(icons, id: \.self) { code in
                if let icon = MemberIcon(rawValue: code) {
                    ProfileIconButton(icon: icon, isSelected: selection == code) {
                        selection = code
                    }
                }
            }
        }
    }
}

private struct ProfileIconButton: View {
    let icon: MemberIcon
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            MemberAvatar(icon: icon, size: StartLayout.profileIcon)
                .padding((StartLayout.profileIconRing - StartLayout.profileIcon) / 2)
                .overlay {
                    if isSelected {
                        Circle().strokeBorder(AppColor.accent, lineWidth: Stroke.avatarRing)
                    }
                }
                .contentShape(Circle())
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isSelected)
        .accessibilityLabel(Text(icon.accessibilityName))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityIdentifier("ProfileIcon-\(icon.rawValue)")
    }
}

private extension MemberIcon {
    /// 읽어 주는 아이콘 이름
    var accessibilityName: LocalizedStringKey {
        switch self {
        case .sun: "member_icon_sun"
        case .flower: "member_icon_flower"
        case .leaf: "member_icon_leaf"
        case .cloud: "member_icon_cloud"
        case .star: "member_icon_star"
        case .moon: "member_icon_moon"
        case .heart: "member_icon_heart"
        case .drop: "member_icon_drop"
        }
    }
}

#Preview("화이트") {
    ProfileIconGrid(icons: ProfileIcons.all, selection: .constant("cloud"))
        .padding(Space.screen)
        .preferredColorScheme(.light)
}

#Preview("다크") {
    ProfileIconGrid(icons: ProfileIcons.all, selection: .constant("cloud"))
        .padding(Space.screen)
        .background(AppColor.page)
        .preferredColorScheme(.dark)
}
