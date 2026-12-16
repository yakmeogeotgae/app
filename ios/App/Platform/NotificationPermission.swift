import UserNotifications

enum NotificationStatus: Equatable, Sendable {
    case notDetermined
    case denied
    case authorized
}

/// 알림 권한(NOTI-14). 끄고 켜는 것은 휴대폰 설정이다.
protocol NotificationPermission: Sendable {
    func status() async -> NotificationStatus
    /// 시스템 권한 창을 연다
    func request() async
}

struct SystemNotificationPermission: NotificationPermission {
    func status() async -> NotificationStatus {
        switch await UNUserNotificationCenter.current().notificationSettings().authorizationStatus {
        case .notDetermined: .notDetermined
        case .denied: .denied
        default: .authorized
        }
    }

    func request() async {
        // 거절도 결과다. 오류는 권한 상태를 다시 읽으면 드러난다.
        _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])
    }
}

/// 디버그 상황과 테스트용. `set`으로 정하기 전에는 `base`를 따른다
actor SimulatedNotificationPermission: NotificationPermission {
    private var value: NotificationStatus?
    private let base: (any NotificationPermission)?
    private(set) var requestCount = 0
    /// `request()`의 결과
    private let answer: NotificationStatus

    init(_ value: NotificationStatus = .notDetermined, answer: NotificationStatus = .authorized) {
        self.value = value
        self.answer = answer
        base = nil
    }

    init(base: (any NotificationPermission)?) {
        self.base = base
        value = base == nil ? .notDetermined : nil
        answer = .authorized
    }

    func status() async -> NotificationStatus {
        if let value {
            return value
        }
        return await base?.status() ?? .notDetermined
    }

    func request() async {
        requestCount += 1
        if value == nil {
            await base?.request()
        } else {
            value = answer
        }
    }

    func set(_ value: NotificationStatus) {
        self.value = value
    }
}
