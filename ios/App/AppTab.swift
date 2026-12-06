import YakDesign

/// 하단 탭 4개 (docs/04-native-spec.md 6절). 순서는 왼쪽부터다.
enum AppTab: CaseIterable, Hashable, Sendable {
    case today
    case medication
    case history
    case family

    var title: String {
        switch self {
        case .today: String(localized: "tab_today")
        case .medication: String(localized: "tab_medication")
        case .history: String(localized: "tab_history")
        case .family: String(localized: "tab_family")
        }
    }

    var icon: AppIcon {
        switch self {
        case .today: .clock
        case .medication: .pill
        case .history: .cal
        case .family: .users
        }
    }

    static let items: [AppTabBarItem<AppTab>] = allCases.map {
        AppTabBarItem(id: $0, title: $0.title, icon: $0.icon)
    }
}
