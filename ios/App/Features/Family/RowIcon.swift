import SwiftUI
import YakDesign

/// 줄 왼쪽의 그림 아이콘. 아바타 자리 대신 아이콘만 둔다(App-5-Family 더 보기).
struct RowIcon: View {
    let icon: AppIcon
    let color: Color

    var body: some View {
        icon.image()
            .foregroundStyle(color)
            .accessibilityHidden(true)
    }
}

#if DEBUG
    #Preview("화이트") {
        RowIcon(icon: .trash, color: AppColor.miss)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        RowIcon(icon: .trash, color: AppColor.miss)
            .preferredColorScheme(.dark)
    }
#endif
