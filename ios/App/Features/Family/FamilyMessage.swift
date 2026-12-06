import SwiftUI
import YakDesign

/// 가족 시작(B1)과 내보내짐(B6)의 몸통: 마스코트, 큰 제목, 설명.
/// 화면 전체를 page로 칠하고, 묶음을 남은 높이의 위 3분의 1에 둔다(시안 B1, B6). 글자가 커지면 스크롤한다.
struct FamilyMessage<Message: View>: View {
    let mood: MascotMood
    let title: LocalizedStringKey
    @ViewBuilder let message: Message
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    Spacer(minLength: 0)
                    VStack(spacing: Space.s8) {
                        // 다크 시안은 흰 테두리 마스코트다(DESIGN.md 마스코트 절)
                        Mascot(mood, size: Size.mascotHeader, sticker: colorScheme == .dark)
                            .accessibilityHidden(true)
                            .padding(.bottom, Space.s16)
                        Text(title)
                            .appFont(AppFont.largeTitle)
                            .foregroundStyle(AppColor.text)
                            .accessibilityAddTraits(.isHeader)
                        message
                            .appFont(AppFont.body)
                            .foregroundStyle(AppColor.sub)
                    }
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, Space.screen)
                    Spacer(minLength: 0)
                    Spacer(minLength: 0)
                }
                .frame(maxWidth: .infinity, minHeight: proxy.size.height)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .background(AppColor.page.ignoresSafeArea())
    }
}

#Preview("화이트") {
    FamilyMessage(mood: .happy, title: "family_start_title") {
        Text("family_start_message")
    }
    .preferredColorScheme(.light)
}

#Preview("다크") {
    FamilyMessage(mood: .sad, title: "kicked_title") {
        Text("kicked_message \("콩이네")")
    }
    .preferredColorScheme(.dark)
}
