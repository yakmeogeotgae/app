import SwiftUI

/// 반려동물 아바타 (14-components.md 9절). 원, 크기 16~64(줄 44). 고르면 accent 2.5 링.
public struct PetAvatar: View {
    private let icon: PetIcon
    private let size: CGFloat
    private let selected: Bool

    public init(icon: PetIcon, size: CGFloat = Size.petAvatarRow, selected: Bool = false) {
        self.icon = icon
        self.size = size
        self.selected = selected
    }

    public var body: some View {
        Image(icon.assetName)
            .resizable()
            .scaledToFill()
            .frame(width: size, height: size)
            .clipShape(Circle())
            .padding(selected ? Stroke.avatarRing * 2 : 0)
            .overlay {
                if selected {
                    Circle().strokeBorder(AppColor.accent, lineWidth: Stroke.avatarRing)
                }
            }
            .accessibilityHidden(true)
    }
}

/// 회원 아바타 (14-components.md 9절). 원, 크기 16~48. 탈퇴한 회원(`icon == nil`)은 점선 원이다.
public struct MemberAvatar: View {
    private let icon: MemberIcon?
    private let size: CGFloat

    public init(icon: MemberIcon?, size: CGFloat) {
        self.icon = icon
        self.size = size
    }

    public var body: some View {
        Group {
            if let icon {
                Image(icon.assetName)
                    .resizable()
                    .scaledToFill()
                    .clipShape(Circle())
            } else {
                Circle()
                    .strokeBorder(
                        AppColor.hint,
                        style: StrokeStyle(
                            lineWidth: Stroke.card,
                            dash: [ComponentSize.hairlineGap, ComponentSize.hairlineGap]
                        )
                    )
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    AvatarPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    AvatarPreview()
        .preferredColorScheme(.dark)
}

private struct AvatarPreview: View {
    var body: some View {
        VStack(spacing: Space.s12) {
            HStack(spacing: Space.s8) {
                PetAvatar(icon: .dog1)
                PetAvatar(icon: .cat1, selected: true)
            }
            HStack(spacing: Space.s8) {
                MemberAvatar(icon: .sun, size: Size.icon)
                MemberAvatar(icon: nil, size: Size.icon)
            }
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
