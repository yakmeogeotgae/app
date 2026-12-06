import SwiftUI
import YakDesign

/// 오늘 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md).
struct TodayScreen: View {
    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("TodayScreen")
    }
}

#Preview("화이트") {
    TodayScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TodayScreen()
        .preferredColorScheme(.dark)
}
