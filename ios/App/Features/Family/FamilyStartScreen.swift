import SwiftUI
import YakDesign

/// B1-FamilyStart. 속한 가족이 없을 때 온다(FAM-19). 내용은 #18에서 더한다.
struct FamilyStartScreen: View {
    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("FamilyStartScreen")
    }
}

#Preview("화이트") {
    FamilyStartScreen()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    FamilyStartScreen()
        .preferredColorScheme(.dark)
}
