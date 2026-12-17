import FirebaseCore
import FirebaseMessaging
import UIKit
import UserNotifications
import YakCore

/// Firebase 설정 파일이 있을 때만 FCM을 쓴다. 파일은 Git 밖에 둔다(docs/credentials.md).
enum PushSetup {
    static var isConfigured: Bool {
        Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil
    }
}

/// FCM의 토큰(#43). `FirebaseApp.configure()` 뒤에만 쓴다.
struct FirebasePushTokens: PushTokens {
    func currentToken() async -> String? {
        // APNs 토큰을 아직 받지 못하면 실패한다. 받으면 `didReceiveRegistrationToken`이 다시 등록하게 한다
        try? await Messaging.messaging().token()
    }

    func deleteToken() async {
        try? await Messaging.messaging().deleteToken()
    }
}

/// APNs 등록, FCM 토큰 갱신, 푸시의 표시와 누름을 받는다.
final class PushAppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions _: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // 꺼진 앱을 연 누름도 받으려면 여기서 대리자를 둔다(AC-10)
        UNUserNotificationCenter.current().delegate = self
        if PushSetup.isConfigured {
            FirebaseApp.configure()
            Messaging.messaging().delegate = self
            application.registerForRemoteNotifications()
        }
        return true
    }

    func application(_: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
    }
}

extension PushAppDelegate: MessagingDelegate {
    nonisolated func messaging(_: Messaging, didReceiveRegistrationToken _: String?) {
        Task { @MainActor in // lint: task-ok 토큰이 바뀐 것은 화면과 상관없이 알려야 한다
            PushInbox.shared.tokenChanged()
        }
    }
}

/// 누름의 완료 처리가 메인 스레드에서 불리게 두 메서드를 메인 actor에 둔다.
extension PushAppDelegate: @preconcurrency UNUserNotificationCenterDelegate {
    /// 앱이 앞에 있어도 알림을 보인다(AC-11)
    func userNotificationCenter(
        _: UNUserNotificationCenter,
        willPresent _: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    func userNotificationCenter(
        _: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        guard response.actionIdentifier == UNNotificationDefaultActionIdentifier else { return }
        var data: [String: String] = [:]
        for (key, value) in response.notification.request.content.userInfo {
            if let key = key as? String, let value = value as? String {
                data[key] = value
            }
        }
        guard let payload = PushPayload(data: data) else { return }
        PushInbox.shared.receive(payload)
    }
}
