import SwiftUI

/// 다 챙긴 시각을 접은 줄 (14-components.md 4절). soft 면, 모서리 16, 안쪽 12×14.
/// 왼쪽 doneBg 원 26에 체크, 제목 14/700, 시각 12 sub, 오른쪽 `펼치기` + 아래 화살표.
/// 누르면 `content`를 아래에 펼친다. `DisclosureGroup` 대신 직접 만든 접힘이다(12절).
public struct DoneFold<Content: View>: View {
    private let title: String
    private let detail: String
    private let content: Content
    @State private var isExpanded = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init(title: String, detail: String, @ViewBuilder content: () -> Content) {
        self.title = title
        self.detail = detail
        self.content = content()
    }

    public var body: some View {
        VStack(spacing: 0) {
            Button {
                withAnimation(Motion.resolve(Motion.enter(Motion.normal), reduceMotion: reduceMotion)) {
                    isExpanded.toggle()
                }
            } label: {
                header
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityElement(children: .combine)
            .accessibilityValue(isExpanded ? DesignText.foldCollapse : DesignText.foldExpand)

            if isExpanded {
                content
                    .transition(.opacity)
            }
        }
    }

    private var header: some View {
        HStack(spacing: Space.s12) {
            AppIcon.check.image(size: Size.iconButton)
                .foregroundStyle(AppColor.done)
                .frame(width: ComponentSize.foldCheck, height: ComponentSize.foldCheck)
                .background(AppColor.doneBg, in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(title)
                    .appFont(AppFont.timeHeader)
                    .foregroundStyle(AppColor.text)
                Text(detail)
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.sub)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: Space.s8)
            HStack(spacing: Space.s4) {
                Text(isExpanded ? DesignText.foldCollapse : DesignText.foldExpand)
                    .appFont(AppFont.timeHeader)
                AppIcon.chevD.image(size: Size.iconButton)
                    .rotationEffect(.degrees(isExpanded ? ComponentSize.halfTurn : 0))
                    .accessibilityHidden(true)
            }
            .foregroundStyle(AppColor.sub)
            .accessibilityHidden(true)
        }
        .padding(ComponentInset.fold)
        .frame(minHeight: Size.touch)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.button, style: .continuous))
        .contentShape(Rectangle())
    }
}

#Preview("화이트") {
    DoneFoldPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    DoneFoldPreview()
        .preferredColorScheme(.dark)
}

private struct DoneFoldPreview: View {
    var body: some View {
        DoneFold(title: "3개 모두 챙겼어요", detail: "오전 8:00 · 오후 1:00") {
            Text("펼친 내용")
                .appFont(AppFont.body)
                .foregroundStyle(AppColor.text)
                .padding(Space.s12)
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
