import SwiftUI

/// 처방 시각 하나의 양 (14-components.md 6절, Z5b).
/// field 바탕 줄 안에 시각 16/700 + surface 칸 [− 수량 +], 오른쪽 지우기 x.
public struct DoseStepper: View {
    private let timeText: String
    private let amountText: String
    private let decrementLabel: String
    private let incrementLabel: String
    private let removeLabel: String
    private let onDecrement: () -> Void
    private let onIncrement: () -> Void
    private let onRemove: () -> Void

    public init(
        timeText: String,
        amountText: String,
        decrementLabel: String,
        incrementLabel: String,
        removeLabel: String,
        onDecrement: @escaping () -> Void,
        onIncrement: @escaping () -> Void,
        onRemove: @escaping () -> Void
    ) {
        self.timeText = timeText
        self.amountText = amountText
        self.decrementLabel = decrementLabel
        self.incrementLabel = incrementLabel
        self.removeLabel = removeLabel
        self.onDecrement = onDecrement
        self.onIncrement = onIncrement
        self.onRemove = onRemove
    }

    public var body: some View {
        HStack(spacing: Space.s8) {
            Text(timeText)
                .appFont(AppFont.button)
                .foregroundStyle(AppColor.text)
            Spacer(minLength: Space.s8)
            HStack(spacing: 0) {
                stepButton(symbol: "−", label: decrementLabel, action: onDecrement)
                Text(amountText)
                    .appFont(AppFont.button)
                    .foregroundStyle(AppColor.text)
                    .frame(minWidth: Size.touch)
                    .accessibilityHidden(true)
                stepButton(symbol: "+", label: incrementLabel, action: onIncrement)
            }
            .background(AppColor.surface, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
            .accessibilityElement(children: .contain)
            .accessibilityValue(amountText)
            Button(action: onRemove) {
                AppIcon.x.image()
                    .foregroundStyle(AppColor.hint)
                    .frame(width: Size.touch, height: Size.touch)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityLabel(removeLabel)
        }
        .padding(.leading, Space.s20)
        .padding(.vertical, Space.s4)
        .background(AppColor.field, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
    }

    private func stepButton(symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(symbol)
                .appFont(AppFont.button)
                .foregroundStyle(AppColor.sub)
                .frame(width: Size.touch, height: Size.touch)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(label)
        .accessibilityValue(amountText)
    }
}

#Preview("화이트") {
    StepperPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    StepperPreview()
        .preferredColorScheme(.dark)
}

private struct StepperPreview: View {
    var body: some View {
        DoseStepper(
            timeText: "오전 8:00",
            amountText: "1정",
            decrementLabel: "양 줄이기",
            incrementLabel: "양 늘리기",
            removeLabel: "오전 8:00 지우기",
            onDecrement: {},
            onIncrement: {},
            onRemove: {}
        )
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
