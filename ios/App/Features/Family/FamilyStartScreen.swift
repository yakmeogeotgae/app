import SwiftUI
import YakDesign

/// B1-FamilyStart. 속한 가족이 없을 때 온다(FAM-19). 새 가족 만들기와 초대 코드로 참여하기가 있다.
struct FamilyStartScreen: View {
    let onCreate: () -> Void
    let onJoin: () -> Void
    /// 오른쪽 위 설정. 설정 화면은 #34에서 연결한다
    let onSettings: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Spacer()
                Button(action: onSettings) {
                    AppIcon.gear.image()
                        .foregroundStyle(AppColor.sub)
                        .frame(width: Size.touch, height: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .accessibilityLabel(Text("family_start_settings"))
            }
            .padding(.horizontal, Space.s8)
            .frame(minHeight: Size.topBar)
            FamilyMessage(mood: .happy, title: "family_start_title") {
                Text("family_start_message")
            }
        }
        .background(AppColor.page.ignoresSafeArea())
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "family_start_create"), action: onCreate)
                    .accessibilityIdentifier("FamilyStartCreate")
                AppButton(String(localized: "family_start_join"), kind: .secondary, action: onJoin)
                    .accessibilityIdentifier("FamilyStartJoin")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilyStartScreen")
    }
}

#Preview("화이트") {
    FamilyStartScreen(onCreate: {}, onJoin: {}, onSettings: {})
        .preferredColorScheme(.light)
}

#Preview("다크") {
    FamilyStartScreen(onCreate: {}, onJoin: {}, onSettings: {})
        .preferredColorScheme(.dark)
}
