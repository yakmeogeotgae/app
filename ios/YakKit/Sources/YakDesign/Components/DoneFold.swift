import SwiftUI

/// `DoneFold`의 펼침. 버튼과 테스트가 같은 `toggle`을 부른다.
@MainActor
@Observable
final class DoneFoldExpansion {
    private(set) var isExpanded = false

    /// 동작 줄이기면 곡선을 두지 않아 아랫줄이 바로 옮겨 간다. 페이드는 펼친 내용의 전환이 가진다(#154).
    func toggle(reduceMotion: Bool) {
        withAnimation(reduceMotion ? nil : Motion.enter(Motion.normal)) {
            isExpanded.toggle()
        }
    }
}

/// 다 챙긴 시각을 접은 줄 (14-components.md 4절). soft 면, 모서리 16, 안쪽 12×14.
/// 왼쪽 doneBg 원 26에 체크, 제목 14/700, 시각 12 sub, 오른쪽 `펼치기` + 아래 화살표.
/// 누르면 `content`를 아래에 펼친다. `DisclosureGroup` 대신 직접 만든 접힘이다(12절).
public struct DoneFold<Content: View>: View {
    private let title: String
    private let detail: String
    private let content: Content
    @State private var expansion: DoneFoldExpansion
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init(title: String, detail: String, @ViewBuilder content: () -> Content) {
        self.init(title: title, detail: detail, expansion: DoneFoldExpansion(), content: content)
    }

    init(title: String, detail: String, expansion: DoneFoldExpansion, @ViewBuilder content: () -> Content) {
        _expansion = State(initialValue: expansion)
        self.title = title
        self.detail = detail
        self.content = content()
    }

    public var body: some View {
        VStack(spacing: 0) {
            Button {
                expansion.toggle(reduceMotion: reduceMotion)
            } label: {
                header
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityElement(children: .combine)
            .accessibilityValue(expansion.isExpanded ? DesignText.foldCollapse : DesignText.foldExpand)

            if expansion.isExpanded {
                content
                    .transition(.opacity.animation(
                        Motion.resolve(Motion.enter(Motion.normal), reduceMotion: reduceMotion)
                    ))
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
                Text(expansion.isExpanded ? DesignText.foldCollapse : DesignText.foldExpand)
                    .appFont(AppFont.timeHeader)
                AppIcon.chevD.image(size: Size.iconButton)
                    .rotationEffect(.degrees(expansion.isExpanded ? ComponentSize.halfTurn : 0))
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
