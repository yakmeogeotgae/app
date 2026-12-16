import SwiftUI

/// 처방 시각 하나의 양 (14-components.md 6절, Z5b).
/// field 바탕 줄 안에 시각 16/700 + surface 칸 [− 수량 +], 오른쪽 지우기 x.
public struct DoseStepper: View {
    private let timeText: String
    private let amountText: String
    private let decrementLabel: String
    private let incrementLabel: String
    private let removeLabel: String
    private let warning: String?
    private let onTimeTap: (() -> Void)?
    private let onAmountTap: (() -> Void)?
    private let onDecrement: () -> Void
    private let onIncrement: () -> Void
    private let onRemove: () -> Void

    public init(
        timeText: String,
        amountText: String,
        warning: String? = nil,
        decrementLabel: String,
        incrementLabel: String,
        removeLabel: String,
        onTimeTap: (() -> Void)? = nil,
        onAmountTap: (() -> Void)? = nil,
        onDecrement: @escaping () -> Void,
        onIncrement: @escaping () -> Void,
        onRemove: @escaping () -> Void
    ) {
        self.timeText = timeText
        self.amountText = amountText
        self.decrementLabel = decrementLabel
        self.incrementLabel = incrementLabel
        self.removeLabel = removeLabel
        self.warning = warning
        self.onTimeTap = onTimeTap
        self.onAmountTap = onAmountTap
        self.onDecrement = onDecrement
        self.onIncrement = onIncrement
        self.onRemove = onRemove
    }

    public var body: some View {
        HStack(spacing: Space.s8) {
            VStack(alignment: .leading, spacing: Space.s4) {
                Button {
                    onTimeTap?()
                } label: {
                    Text(timeText)
                        .appFont(AppFont.button)
                        .foregroundStyle(AppColor.text)
                        .frame(minHeight: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .disabled(onTimeTap == nil)
                if let warning {
                    HStack(alignment: .top, spacing: Space.s4) {
                        AppIcon.info.image(size: Size.iconButton)
                            .accessibilityHidden(true)
                        Text(warning)
                    }
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.warn)
                }
            }
            Spacer(minLength: Space.s8)
            HStack(spacing: 0) {
                stepButton(symbol: "−", label: decrementLabel, action: onDecrement)
                Button {
                    onAmountTap?()
                } label: {
                    Text(amountText)
                        .appFont(AppFont.button)
                        .foregroundStyle(AppColor.text)
                        .frame(minWidth: Size.touch, minHeight: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .disabled(onAmountTap == nil)
                .accessibilityLabel(amountText)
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
