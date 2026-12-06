import SwiftUI

/// 세그먼트 칸 하나의 값
public struct SegmentedItem<ID: Hashable & Sendable>: Identifiable, Sendable {
    public let id: ID
    public let title: String

    public init(id: ID, title: String) {
        self.id = id
        self.title = title
    }
}

/// 세그먼트 (14-components.md 5절). 시스템 `Picker(.segmented)` 대신 직접 그린다.
/// soft 바탕, 모서리 14, 안쪽 4. 고른 칸은 surface + 옅은 그림자, 13.5.
public struct Segmented<ID: Hashable & Sendable>: View {
    private let items: [SegmentedItem<ID>]
    @Binding private var selection: ID

    public init(items: [SegmentedItem<ID>], selection: Binding<ID>) {
        self.items = items
        _selection = selection
    }

    public var body: some View {
        HStack(spacing: 0) {
            ForEach(items) { item in
                let isSelected = item.id == selection
                Button {
                    selection = item.id
                } label: {
                    Text(item.title)
                        .appFont(AppFont.banner)
                        .foregroundStyle(isSelected ? AppColor.text : AppColor.sub)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity, minHeight: Size.touch - ComponentSize.segmentedInset * 2)
                        .background {
                            if isSelected {
                                RoundedRectangle(cornerRadius: Radius.doseButton, style: .continuous)
                                    .fill(AppColor.surface)
                                    .appShadowSoft()
                            }
                        }
                        .touchArea(visibleHeight: Size.touch - ComponentSize.segmentedInset * 2)
                }
                .buttonStyle(PressScaleStyle())
                .accessibilityAddTraits(isSelected ? .isSelected : [])
                .accessibilityIdentifier("Segmented-\(item.title)")
            }
        }
        .padding(ComponentSize.segmentedInset)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
        .sensoryFeedback(Haptic.selection.feedback, trigger: selection)
    }
}

#Preview("화이트") {
    SegmentedPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    SegmentedPreview()
        .preferredColorScheme(.dark)
}

private struct SegmentedPreview: View {
    @State private var selection = 0
    var body: some View {
        Segmented(
            items: [
                SegmentedItem(id: 0, title: "매일"),
                SegmentedItem(id: 1, title: "요일마다"),
                SegmentedItem(id: 2, title: "며칠마다"),
            ],
            selection: $selection
        )
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
