import SwiftUI
import YakDesign

/// 가족 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md).
struct FamilyScreen: View {
    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("FamilyScreen")
    }
}

#Preview("화이트") {
    FamilyScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    FamilyScreen()
        .preferredColorScheme(.dark)
}
