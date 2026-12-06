import SwiftUI

/// 고르는 칩 (14-components.md 5절). 꺼짐 soft/text, 켜짐 tint/accent + accent 1.5 테두리.
public struct ChoiceChip: View {
    private let title: String
    private let isSelected: Bool
    private let action: () -> Void

    public init(_ title: String, isSelected: Bool, action: @escaping () -> Void) {
        self.title = title
        self.isSelected = isSelected
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            Text(title)
                .appFont(AppFont.banner)
                .foregroundStyle(isSelected ? AppColor.accent : AppColor.text)
                .padding(ComponentInset.chip)
                .background(isSelected ? AppColor.tint : AppColor.soft, in: Capsule())
                .overlay {
                    if isSelected {
                        Capsule().strokeBorder(AppColor.accent, lineWidth: Stroke.outline)
                    }
                }
                .frame(minHeight: Size.touch)
                .contentShape(Capsule())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview("화이트") {
    ChipPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    ChipPreview()
        .preferredColorScheme(.dark)
}

private struct ChipPreview: View {
    @State private var selected = 0
    private let titles = ["병원에서 쉬래요", "토해서 못 먹였어요", "약이 떨어졌어요"]

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            ForEach(titles.indices, id: \.self) { index in
                ChoiceChip(titles[index], isSelected: selected == index) { selected = index }
            }
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
