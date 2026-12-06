import SwiftUI
import YakDesign

/// 기록 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md).
struct HistoryScreen: View {
    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("HistoryScreen")
    }
}

#Preview("화이트") {
    HistoryScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    HistoryScreen()
        .preferredColorScheme(.dark)
}
