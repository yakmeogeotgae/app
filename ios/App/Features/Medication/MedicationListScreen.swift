import SwiftUI
import YakDesign

/// 약 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md).
struct MedicationListScreen: View {
    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("MedicationListScreen")
    }
}

#Preview("화이트") {
    MedicationListScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    MedicationListScreen()
        .preferredColorScheme(.dark)
}
