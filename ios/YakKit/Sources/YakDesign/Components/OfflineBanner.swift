import SwiftUI

/// 탭 바 위의 검은 띠 (10-exceptions 7절, Z6).
public struct OfflineBanner: View {
    private let message: String

    public init(_ message: String) {
        self.message = message
    }

    public var body: some View {
        HStack(spacing: Space.s10) {
            AppIcon.cloudOff.image(size: Size.iconBadge)
                .accessibilityHidden(true)
            Text(message)
                .appFont(AppFont.label)
            Spacer(minLength: 0)
        }
        .foregroundStyle(AppColor.page)
        .padding(.horizontal, Space.s16)
        .padding(.vertical, Space.s12)
        .background(AppColor.text, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
        .padding(.horizontal, Space.s12)
        .padding(.bottom, Space.s12)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("OfflineBanner")
    }
}

public extension EnvironmentValues {
    /// 오프라인이면 기록 버튼을 끈다(DOSE-3: 기록을 쌓아 두지 않는다)
    @Entry var recordingDisabled = false
}

#Preview("화이트") {
    OfflineBanner("인터넷 연결이 끊겼어요. 기록하려면 연결해 주세요")
        .preferredColorScheme(.light)
}

#Preview("다크") {
    OfflineBanner("인터넷 연결이 끊겼어요. 기록하려면 연결해 주세요")
        .preferredColorScheme(.dark)
}
