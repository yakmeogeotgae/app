import SwiftUI
import YakDesign

/// 가족 그림 칸: 둥근 네모 안의 사람들 아이콘 (B5, B7). 지금 가족이면 tint, 아니면 soft.
struct FamilyIconTile: View {
    let size: CGFloat
    let isAccent: Bool

    var body: some View {
        AppIcon.users.image()
            .foregroundStyle(isAccent ? AppColor.accent : AppColor.sub)
            .frame(width: size, height: size)
            .background(
                isAccent ? AppColor.tint : AppColor.soft,
                in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous)
            )
            .accessibilityHidden(true)
    }
}

#Preview("화이트") {
    HStack {
        FamilyIconTile(size: FamilyLayout.familyIcon, isAccent: true)
        FamilyIconTile(size: FamilyLayout.switchIcon, isAccent: false)
    }
    .preferredColorScheme(.light)
}

#Preview("다크") {
    HStack {
        FamilyIconTile(size: FamilyLayout.familyIcon, isAccent: true)
        FamilyIconTile(size: FamilyLayout.switchIcon, isAccent: false)
    }
    .preferredColorScheme(.dark)
}
