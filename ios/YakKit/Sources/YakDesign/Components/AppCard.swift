import SwiftUI

/// 카드 (14-components.md 8절). surface, line 1 테두리, 모서리 20, 안쪽 16. 그림자는 없다.
public struct AppCard<Content: View>: View {
    private let content: Content

    public init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    public var body: some View {
        content
            .padding(Space.s16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(AppColor.surface, in: shape)
            .overlay { shape.strokeBorder(AppColor.line, lineWidth: Stroke.card) }
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: Radius.card, style: .continuous)
    }
}

/// 아래 고정 행동 (14-components.md 8절). 좌우 20, 아래 34, 버튼 사이 10.
/// 아래 34는 홈 인디케이터의 안전 영역(34)이 맡고, 부품은 그 위에 8을 더 둔다. 위쪽은 page로 자연스럽게 덮는다. 화면에서 `.safeAreaInset(edge: .bottom) {
/// BottomCTA { … } }`로 단다.
public struct BottomCTA<Content: View>: View {
    private let content: Content

    public init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    public var body: some View {
        VStack(spacing: Space.s10) {
            content
        }
        .padding(.horizontal, Space.screen)
        .padding(.top, Space.s20)
        .padding(.bottom, Space.s8)
        .background {
            LinearGradient(
                stops: [
                    .init(color: AppColor.page.opacity(0), location: 0),
                    .init(color: AppColor.page, location: Space.s20 / (Space.s20 + Size.buttonLarge)),
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea(edges: .bottom)
        }
    }
}

#Preview("화이트") {
    CardPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    CardPreview()
        .preferredColorScheme(.dark)
}

private struct CardPreview: View {
    var body: some View {
        VStack {
            AppCard {
                Text("가족을 초대해요")
                    .appFont(AppFont.sectionTitle)
                    .foregroundStyle(AppColor.text)
            }
            .padding(Space.screen)
            Spacer()
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom) {
            BottomCTA {
                AppButton("등록하기") {}
                AppButton("나중에 할게요", kind: .ghost) {}
            }
        }
    }
}
