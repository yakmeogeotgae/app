import SwiftUI

/// 앱 바 왼쪽 버튼
public enum AppTopBarLeading: Sendable {
    case back
    case close

    var icon: AppIcon {
        self == .back ? .chevL : .x
    }

    var label: String {
        self == .back ? DesignText.back : DesignText.close
    }
}

/// 앱 바 오른쪽 글자 행동의 색. 건너뛰기처럼 약한 행동은 sub다(B3-PetRegister `나중에 할게요`).
public enum AppTopBarActionStyle: Sendable {
    case accent
    case sub

    var color: Color {
        self == .accent ? AppColor.accent : AppColor.sub
    }
}

/// 앱 바 (14-components.md 8절). 시스템 내비게이션 바 대신 직접 그린다.
/// 높이 48, 왼쪽 뒤로·닫기 아이콘 24, 가운데 제목 16.5/700(+부제 11.5), 오른쪽 accent 글자 행동.
public struct AppTopBar: View {
    private let title: String
    private let subtitle: String?
    private let leading: AppTopBarLeading?
    private let onLeading: () -> Void
    private let actionTitle: String?
    private let actionStyle: AppTopBarActionStyle
    private let onAction: () -> Void
    private let isActionEnabled: Bool

    public init(
        title: String,
        subtitle: String? = nil,
        leading: AppTopBarLeading? = .back,
        onLeading: @escaping () -> Void = {},
        actionTitle: String? = nil,
        actionStyle: AppTopBarActionStyle = .accent,
        isActionEnabled: Bool = true,
        onAction: @escaping () -> Void = {}
    ) {
        self.title = title
        self.subtitle = subtitle
        self.leading = leading
        self.onLeading = onLeading
        self.actionTitle = actionTitle
        self.actionStyle = actionStyle
        self.isActionEnabled = isActionEnabled
        self.onAction = onAction
    }

    public var body: some View {
        ZStack {
            VStack(spacing: 0) {
                Text(title)
                    .appFont(AppFont.topBarTitle)
                    .foregroundStyle(AppColor.text)
                if let subtitle {
                    Text(subtitle)
                        .appFont(AppFont.topBarSub)
                        .foregroundStyle(AppColor.sub)
                }
            }
            .multilineTextAlignment(.center)
            .padding(.horizontal, Size.touch + Space.s16)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)

            HStack(spacing: 0) {
                if let leading {
                    Button(action: onLeading) {
                        leading.icon.image()
                            .foregroundStyle(AppColor.text)
                            .frame(width: Size.touch, height: Size.touch)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityLabel(leading.label)
                }
                Spacer(minLength: 0)
                if let actionTitle {
                    Button(action: onAction) {
                        Text(actionTitle)
                            .appFont(AppFont.buttonInline)
                            .foregroundStyle(isActionEnabled || actionStyle == .sub ? actionStyle.color : AppColor.hint)
                            // 글자 끝을 화면 여백 20에 맞춘다(바의 안쪽 8 + 12). 시안 B3
                            .padding(.horizontal, Space.s12)
                            .frame(minWidth: Size.touch, minHeight: Size.touch)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .disabled(!isActionEnabled)
                }
            }
        }
        .padding(.horizontal, Space.s8)
        .frame(minHeight: Size.topBar)
        .background(AppColor.page)
    }
}

#Preview("화이트") {
    TopBarPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TopBarPreview()
        .preferredColorScheme(.dark)
}

private struct TopBarPreview: View {
    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "약 등록", actionTitle: "저장")
            AppTopBar(title: "콩이 심장약", subtitle: "매일 오전 8:00", leading: .close)
            Spacer()
        }
        .background(AppColor.page)
    }
}
