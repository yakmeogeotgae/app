import SwiftUI

/// 버튼 종류 (14-components.md 1절, DESIGN.md 버튼 종류)
public enum ButtonKind: CaseIterable, Sendable {
    case primary, secondary, tint, dark, danger, dangerSolid, outline, ghost, kakao, apple

    var background: Color {
        switch self {
        case .primary: AppColor.accent
        case .secondary: AppColor.soft
        case .tint: AppColor.tint
        case .dark: AppColor.text
        case .danger: AppColor.missBg
        case .dangerSolid: AppColor.miss
        case .outline, .ghost: .clear
        case .kakao: AppColor.kakao
        case .apple: AppColor.apple
        }
    }

    var foreground: Color {
        switch self {
        case .primary: AppColor.onAccent
        case .secondary, .outline: AppColor.text
        case .tint: AppColor.accent
        case .dark: AppColor.page
        case .danger: AppColor.miss
        case .dangerSolid: AppColor.onAccent
        case .ghost: AppColor.sub
        case .kakao: AppColor.kakaoText
        case .apple: AppColor.appleText
        }
    }

    var border: Color? {
        self == .outline ? AppColor.line : nil
    }
}

public enum ButtonSize: Sendable {
    /// 높이 54, 모서리 16, 16/700
    case large
    /// 높이 40, 모서리 14, 14/700
    case small

    var height: CGFloat {
        self == .large ? Size.buttonLarge : Size.buttonSmall
    }

    var radius: CGFloat {
        self == .large ? Radius.button : Radius.field
    }

    var font: AppTextStyle {
        self == .large ? AppFont.button : AppFont.buttonSmall
    }
}

public enum ButtonWidth: Sendable {
    /// 꽉 참 (기본)
    case fill
    /// 글자에 맞춤 (좌우 16)
    case hug
}

/// 버튼 (14-components.md 1절). 누름은 0.96배(PressScaleStyle)다.
public struct AppButton: View {
    private let title: String
    private let kind: ButtonKind
    private let size: ButtonSize
    private let width: ButtonWidth
    private let icon: AppIcon?
    private let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    public init(
        _ title: String,
        kind: ButtonKind = .primary,
        size: ButtonSize = .large,
        width: ButtonWidth = .fill,
        icon: AppIcon? = nil,
        action: @escaping () -> Void
    ) {
        self.title = title
        self.kind = kind
        self.size = size
        self.width = width
        self.icon = icon
        self.action = action
    }

    public var body: some View {
        Button(action: action) {
            HStack(spacing: ComponentSize.iconButtonGap) {
                if let icon {
                    icon.image(size: Size.iconButton)
                        .accessibilityHidden(true)
                }
                Text(title)
                    .appFont(size.font)
                    .multilineTextAlignment(.center)
            }
            .foregroundStyle(isEnabled ? kind.foreground : AppColor.disabledText)
            // 좌우 16은 버튼의 값이다(14-components 1절). 꽉 찬 작은 버튼은 둘이 나란히 놓이므로
            // 긴 글자가 줄을 덜 바꾸게 8만 둔다(App-5-Family의 `카카오톡으로 보내기`).
            .padding(.horizontal, size == .small && width == .fill ? Space.s8 : Space.s16)
            .padding(.vertical, Space.s8)
            .frame(maxWidth: width == .fill ? .infinity : nil, minHeight: size.height)
            .background(isEnabled ? kind.background : AppColor.disabled, in: shape)
            .overlay {
                if let border = kind.border, isEnabled {
                    shape.strokeBorder(border, lineWidth: Stroke.outline)
                }
            }
            .touchArea(visibleHeight: size.height)
        }
        .buttonStyle(PressScaleStyle())
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: size.radius, style: .continuous)
    }
}

#Preview("화이트") {
    ButtonPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    ButtonPreview()
        .preferredColorScheme(.dark)
}

private struct ButtonPreview: View {
    var body: some View {
        ScrollView {
            VStack(spacing: Space.s10) {
                ForEach(ButtonKind.allCases, id: \.self) { kind in
                    AppButton("먹였어요", kind: kind) {}
                }
                AppButton("다시 시도", kind: .secondary, size: .small, width: .hug, icon: .refresh) {}
                AppButton("꺼짐", kind: .primary) {}
                    .disabled(true)
            }
            .padding(Space.screen)
        }
        .background(AppColor.page)
    }
}
