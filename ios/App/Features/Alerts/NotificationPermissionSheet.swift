import SwiftUI
import YakDesign

/// Z6c. 처음 처방을 건 뒤의 알림 권한 안내
struct NotificationPermissionSheet: View {
    let onAllow: () -> Void
    let onLater: () -> Void

    var body: some View {
        VStack(spacing: Space.s10) {
            Mascot(.happy, size: Size.mascotError)
                .padding(.bottom, Space.s8)
                .accessibilityHidden(true)
            Text("notification_ask_title")
                .appFont(AppFont.errorTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
            Text("notification_ask_message")
                .appFont(AppFont.dialogBody)
                .foregroundStyle(AppColor.sub)
            AppButton(String(localized: "notification_ask_allow"), kind: .primary, action: onAllow)
                .padding(.top, Space.s10)
            AppButton(String(localized: "common_later"), kind: .ghost, action: onLater)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
    }
}

#Preview("화이트") {
    NotificationPermissionSheet(onAllow: {}, onLater: {})
        .preferredColorScheme(.light)
}

#Preview("다크") {
    NotificationPermissionSheet(onAllow: {}, onLater: {})
        .preferredColorScheme(.dark)
}
