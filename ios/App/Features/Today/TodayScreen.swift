import SwiftUI
import YakDesign

/// 오늘 탭의 화면. 머리 영역과 복용 목록은 #21에서 더한다(docs/05-prompts.md 4단계).
/// 지금은 가족 이름 버튼만 있다. 누르면 가족 바꾸기 시트(B7)가 열린다(04 6절).
struct TodayScreen: View {
    let familyName: String
    let onFamilyTap: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            FamilyNameButton(name: familyName, action: onFamilyTap)
                .padding(.horizontal, Space.screen)
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AppColor.page)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("TodayScreen")
    }
}

/// 가족 이름 + 아래 화살표 (14-components 3절의 가족 이름 19/800)
private struct FamilyNameButton: View {
    let name: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.s4) {
                Text(name)
                    .appFont(AppFont.sheetTitle)
                AppIcon.chevD.image(size: Size.iconButton)
                    .accessibilityHidden(true)
            }
            .foregroundStyle(AppColor.text)
            .frame(minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityHint(Text("family_switch_open_hint"))
        .accessibilityIdentifier("TodayFamilyName")
    }
}

#Preview("화이트") {
    TodayScreen(familyName: "콩이네", onFamilyTap: {})
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TodayScreen(familyName: "콩이네", onFamilyTap: {})
        .preferredColorScheme(.dark)
}
