import Foundation
import YakCore

/// 이 기기에서 이미 보여 준 안내
protocol AlertStore: Sendable {
    func seenTermsDate() async -> LocalDate?
    func saveSeenTermsDate(_ date: LocalDate) async
    func askedPermission() async -> Bool
    func saveAskedPermission() async
    func offDialogDay() async -> LocalDate?
    func saveOffDialogDay(_ day: LocalDate) async
}

struct UserDefaultsAlertStore: AlertStore {
    /// App Group의 이름. nil이면 앱의 기본 저장소다
    let suiteName: String?

    private enum Key {
        static let terms = "seenTermsDate"
        static let asked = "askedNotification"
        static let offDay = "notificationOffDialogDay"
    }

    private var defaults: UserDefaults {
        suiteName.flatMap(UserDefaults.init(suiteName:)) ?? .standard
    }

    func seenTermsDate() async -> LocalDate? {
        date(Key.terms)
    }

    func saveSeenTermsDate(_ date: LocalDate) async {
        save(date, Key.terms)
    }

    func askedPermission() async -> Bool {
        defaults.bool(forKey: Key.asked)
    }

    func saveAskedPermission() async {
        defaults.set(true, forKey: Key.asked)
    }

    func offDialogDay() async -> LocalDate? {
        date(Key.offDay)
    }

    func saveOffDialogDay(_ day: LocalDate) async {
        save(day, Key.offDay)
    }

    private func date(_ key: String) -> LocalDate? {
        defaults.data(forKey: key).flatMap { try? JSONDecoder().decode(LocalDate.self, from: $0) }
    }

    private func save(_ date: LocalDate, _ key: String) {
        defaults.set(try? JSONEncoder().encode(date), forKey: key)
    }
}

/// 테스트와 디버그 상황용. 매번 처음이다
actor InMemoryAlertStore: AlertStore {
    private var terms: LocalDate?
    private var asked = false
    private var offDay: LocalDate?

    func seenTermsDate() -> LocalDate? {
        terms
    }

    func saveSeenTermsDate(_ date: LocalDate) {
        terms = date
    }

    func askedPermission() -> Bool {
        asked
    }

    func saveAskedPermission() {
        asked = true
    }

    func offDialogDay() -> LocalDate? {
        offDay
    }

    func saveOffDialogDay(_ day: LocalDate) {
        offDay = day
    }
}
