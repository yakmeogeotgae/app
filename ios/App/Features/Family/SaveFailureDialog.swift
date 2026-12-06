import SwiftUI
import YakDesign

@MainActor
extension AppDialogContent {
    /// `저장하지 못했어요` (10-exceptions 7절)
    static func saveFailure(onClose: @escaping () -> Void, onRetry: @escaping () -> Void) -> AppDialogContent {
        AppDialogContent(
            title: String(localized: "save_failed_title"),
            message: String(localized: "save_failed_message"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_close"), kind: .secondary, action: onClose),
                confirm: AppDialogButton(String(localized: "common_retry"), kind: .primary, action: onRetry)
            )
        )
    }
}
