#if DEBUG
    import SwiftUI
    import YakCore
    import YakDesign

    struct SituationRunner {
        let run: (String) -> Void
    }

    extension EnvironmentValues {
        /// 갤러리의 `상황` 쪽에서 고른 것을 일으킨다
        @Entry var situationRunner = SituationRunner { _ in }
    }

    /// 갤러리의 `상황` 쪽과 실행 인자 `-YakSituation`이 일으키는 상황(#37 AC-12). 디버그 빌드에만 있다.
    enum DebugSituation: String, CaseIterable {
        case offline
        case serverError
        case sessionExpired
        case forceUpdate
        case termsChanged
        case permissionSheet
        case notificationsOff

        var title: String {
            switch self {
            case .offline: "오프라인"
            case .serverError: "서버 오류"
            case .sessionExpired: "로그인 만료 (401)"
            case .forceUpdate: "강제 업데이트"
            case .termsChanged: "약관 변경"
            case .permissionSheet: "알림 권한 시트"
            case .notificationsOff: "알림 꺼짐"
            }
        }

        var gallery: GallerySituation {
            GallerySituation(id: rawValue, title: title)
        }
    }

    /// 상황을 일으키는 데 필요한 목
    struct DebugControls: Sendable {
        let api: MockApiClient
        let network: SimulatedNetworkMonitor
        let permission: SimulatedNotificationPermission

        @MainActor
        func run(_ situation: DebugSituation, alerts: AlertsViewModel, clock: AppClock) async {
            switch situation {
            case .offline:
                // 보던 화면은 그대로 두고 연결만 끊는다(Z6)
                network.set(isConnected: false)
            case .serverError:
                await api.simulateFailure(ApiError.server)
            case .sessionExpired:
                // `로그인하기`가 성공하게 목의 계정을 회원으로 둔다
                await api.simulateSignedUpAccount()
                await api.simulateSessionExpiry()
            case .forceUpdate:
                await api.simulateNotice(AppNotice(minimumVersion: "999.0"))
                await alerts.checkNotice()
            case .termsChanged:
                await api.simulateNotice(AppNotice(termsChangesOn: LocalDate(clock.now).adding(days: 14)))
                await alerts.checkNotice()
            case .permissionSheet:
                alerts.showsPermissionSheet = true
            case .notificationsOff:
                await permission.set(.denied)
                await alerts.mainBecameActive()
            }
        }
    }
#endif
