import SwiftUI

/// 체크 (14-components.md 6절). 22, 켜짐 accent 채움 + 흰 체크, 꺼짐 line 2 테두리.
public struct AppCheck: View {
    private let title: String
    @Binding private var isOn: Bool

    public init(_ title: String, isOn: Binding<Bool>) {
        self.title = title
        _isOn = isOn
    }

    public var body: some View {
        Button {
            isOn.toggle()
        } label: {
            ChoiceLabel(title: title) {
                let shape = RoundedRectangle(cornerRadius: Space.s6, style: .continuous)
                ZStack {
                    if isOn {
                        shape.fill(AppColor.accent)
                        AppIcon.check.image(size: ComponentSize.fieldErrorIcon)
                            .foregroundStyle(AppColor.onAccent)
                    } else {
                        shape.strokeBorder(AppColor.line, lineWidth: Stroke.checkOff)
                    }
                }
            }
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isOn)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

/// 라디오 (14-components.md 6절). 22, 켜짐 accent 링 + 가운데 점, 꺼짐 line 2 테두리.
public struct AppRadio: View {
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
            ChoiceLabel(title: title) {
                ZStack {
                    Circle().strokeBorder(isSelected ? AppColor.accent : AppColor.line, lineWidth: Stroke.checkOff)
                    if isSelected {
                        Circle().fill(AppColor.accent).padding(Space.s6)
                    }
                }
            }
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct ChoiceLabel<Mark: View>: View {
    let title: String
    @ViewBuilder let mark: () -> Mark

    var body: some View {
        HStack(spacing: Space.s10) {
            mark()
                .frame(width: Size.check, height: Size.check)
                .accessibilityHidden(true)
            Text(title)
                .appFont(AppFont.bodyStrong)
                .foregroundStyle(AppColor.text)
                .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
        }
        .frame(minHeight: Size.touch)
        .contentShape(Rectangle())
    }
}

#Preview("화이트") {
    CheckPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    CheckPreview()
        .preferredColorScheme(.dark)
}

private struct CheckPreview: View {
    @State private var agreed = true
    @State private var choice = 0
    var body: some View {
        VStack {
            AppCheck("위 내용을 확인했어요", isOn: $agreed)
            AppRadio("강아지", isSelected: choice == 0) { choice = 0 }
            AppRadio("고양이", isSelected: choice == 1) { choice = 1 }
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
