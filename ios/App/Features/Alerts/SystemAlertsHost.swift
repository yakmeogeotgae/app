import SwiftUI
import UIKit
import YakCore
import YakDesign

/// `AlertsViewModel`을 앱의 뿌리에 단다. 구독, 오프라인 값, 알림 권한 시트, 다이얼로그다.
struct SystemAlertsHost: ViewModifier {
    @Bindable var alerts: AlertsViewModel
    let legalLinks: LegalLinks
    let storeURL: URL?
    @Environment(\.scenePhase) private var scenePhase

    func body(content: Content) -> some View {
        content
            .environment(\.recordingDisabled, alerts.isOffline)
            .appSheet(isPresented: $alerts.showsPermissionSheet) {
                NotificationPermissionSheet(
                    onAllow: { Task { await alerts.allowNotifications() } }, // lint: task-ok 시트를 닫아도 권한 요청은 끝나야 한다
                    onLater: { alerts.showsPermissionSheet = false }
                )
            }
            .modifier(SystemDialogHost(alerts: alerts, legalLinks: legalLinks, storeURL: storeURL))
            .task { await alerts.watchNetwork() }
            .task { await alerts.watchSession() }
            .task(id: scenePhase == .active) {
                guard scenePhase == .active else { return }
                await alerts.checkNotice()
            }
    }
}

/// `AlertsViewModel`의 다이얼로그. 덮어 연 화면은 뿌리의 다이얼로그를 가려, 덮개에도 단다.
struct SystemDialogHost: ViewModifier {
    let alerts: AlertsViewModel
    let legalLinks: LegalLinks
    let storeURL: URL?
    @State private var dialog: AppDialogContent?
    @Environment(\.openURL) private var openURL

    func body(content: Content) -> some View {
        content
            .appDialog(item: $dialog)
            .onChange(of: alerts.dialog, initial: true) { _, request in
                dialog = request.map { dialogContent($0.kind) }
            }
    }

    private func dialogContent(_ kind: AlertsViewModel.Dialog) -> AppDialogContent {
        switch kind {
        case .forceUpdate:
            AppDialogContent(
                icon: .accentSymbol(.refresh),
                title: String(localized: "update_title"),
                message: String(localized: "update_message"),
                actions: .single(AppDialogButton(String(localized: "update_action"), kind: .primary) {
                    if let storeURL {
                        openURL(storeURL)
                    }
                    alerts.updateTapped()
                })
            )
        case .sessionExpired:
            AppDialogContent(
                title: String(localized: "session_expired_title"),
                message: String(localized: "session_expired_message"),
                actions: .single(AppDialogButton(
                    String(localized: "session_expired_action"), kind: .primary, action: alerts.loginTapped
                ))
            )
        case let .loginFailed(provider):
            AppDialogContent(
                title: String(localized: "login_failed_title"),
                message: provider == .kakao
                    ? String(localized: "login_failed_message_kakao")
                    : String(localized: "login_failed_message_apple"),
                actions: .single(AppDialogButton(
                    String(localized: "common_ok"), kind: .primary, action: alerts.closeLoginFailure
                ))
            )
        case let .termsChanged(date):
            AppDialogContent(
                title: String(localized: "terms_changed_title"),
                message: String(localized: "terms_changed_message \(MedicationText.monthDay(date))"),
                actions: .pair(
                    cancel: AppDialogButton(String(localized: "common_close"), kind: .secondary) {
                        Task { await alerts.closeTerms() } // lint: task-ok 다이얼로그가 닫혀도 본 날짜를 저장해야 한다
                    },
                    confirm: AppDialogButton(String(localized: "terms_view"), kind: .primary) {
                        if let url = legalLinks.terms {
                            openURL(url)
                        }
                        Task { await alerts.closeTerms() } // lint: task-ok 다이얼로그가 닫혀도 본 날짜를 저장해야 한다
                    }
                )
            )
        case .notificationsOff:
            AppDialogContent(
                icon: .symbol(.bell),
                title: String(localized: "notification_off_title"),
                message: String(localized: "notification_off_message"),
                actions: .pair(
                    cancel: AppDialogButton(
                        String(localized: "common_later"), kind: .secondary, action: alerts.closeNotificationsOff
                    ),
                    confirm: AppDialogButton(String(localized: "notification_off_settings"), kind: .primary) {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            openURL(url)
                        }
                        alerts.closeNotificationsOff()
                    }
                )
            )
        }
    }
}
