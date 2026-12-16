import Foundation
import Testing
import YakCore
@testable import Yakmeogeotgae

private let day = LocalDate(year: 2026, month: 12, day: 4)

@MainActor
private struct Harness {
    let api: MockApiClient
    let permission: SimulatedNotificationPermission
    let store = InMemoryAlertStore()
    let network = SimulatedNetworkMonitor()
    let providers = InMemoryLoginProviderStore(provider: .kakao)
    let alerts: AlertsViewModel

    init(
        permission status: NotificationStatus = .notDetermined,
        answer: NotificationStatus = .authorized,
        login: SocialLoginError? = nil,
        signedUp: Bool = true,
        clock: AppClock = FixedClock(day.at(LocalTime(hour: 20, minute: 10)))
    ) {
        api = MockApiClient(clock: clock, socialAccountSignedUp: signedUp)
        permission = SimulatedNotificationPermission(status, answer: answer)
        alerts = AlertsViewModel(
            auth: AuthRepository(api: api, tokenStore: InMemoryTokenStore(), providerStore: providers),
            socialLogin: MockSocialLoginClient(failure: login),
            providers: providers,
            network: network,
            permission: permission,
            store: store,
            clock: clock,
            appVersion: "1.0.0"
        )
    }

    var kind: AlertsViewModel.Dialog? {
        alerts.dialog?.kind
    }

    func logIn() async {
        alerts.loginTapped()
        await alerts.loginTask?.value
    }
}

@MainActor
struct AlertsNoticeTests {
    @Test("최소 버전이 더 높으면 강제 업데이트이고, 업데이트를 눌러도 남는다 [#37 AC-5]")
    func forceUpdate() async {
        let harness = Harness()
        await harness.api.simulateNotice(AppNotice(minimumVersion: "1.0.1"))

        await harness.alerts.checkNotice()
        let first = harness.alerts.dialog
        harness.alerts.updateTapped()

        #expect(harness.kind == .forceUpdate)
        #expect(harness.alerts.dialog != first)
    }

    @Test("최소 버전이 지금 버전이면 업데이트를 요구하지 않는다 [#37 AC-5]")
    func sameVersion() async {
        let harness = Harness()
        await harness.api.simulateNotice(AppNotice(minimumVersion: "1.0.0"))

        await harness.alerts.checkNotice()

        #expect(harness.alerts.dialog == nil)
    }

    @Test("`1.0`은 `1.0.0`과 같다 [#37 AC-5]")
    func missingParts() {
        #expect(!AppNotice(minimumVersion: "1.0.0").requiresUpdate(current: "1.0"))
        #expect(AppNotice(minimumVersion: "1.0.1").requiresUpdate(current: "1.0"))
    }

    @Test("버전은 숫자로 견준다 [#37 AC-5]")
    func numericVersion() {
        #expect(AppNotice(minimumVersion: "1.2.10").requiresUpdate(current: "1.2.9"))
        #expect(!AppNotice(minimumVersion: "1.2.9").requiresUpdate(current: "1.2.10"))
    }

    @Test("약관 변경은 탭 화면에서 보이고, 닫은 날짜는 다시 보이지 않는다 [#37 AC-6]")
    func terms() async {
        let harness = Harness(permission: .authorized)
        let date = day.adding(days: 14)
        await harness.api.simulateNotice(AppNotice(termsChangesOn: date))

        await harness.alerts.checkNotice()
        #expect(harness.alerts.dialog == nil)
        await harness.alerts.mainBecameActive()
        #expect(harness.kind == .termsChanged(date))

        await harness.alerts.closeTerms()
        await harness.alerts.checkNotice()
        #expect(harness.alerts.dialog == nil)
    }
}

@MainActor
struct AlertsSessionTests {
    @Test("만료되면 다시 로그인을 묻고, 성공하면 닫고 다시 불러온다 [#37 AC-3, AC-4]")
    func logInAgain() async {
        let harness = Harness()
        let watching = Task { await harness.alerts.watchSession() }
        defer { watching.cancel() }
        await harness.api.simulateSessionExpiry()
        for _ in 0 ..< 200 where harness.alerts.dialog == nil {
            await Task.yield()
        }
        #expect(harness.kind == .sessionExpired)

        await harness.logIn()

        #expect(harness.alerts.dialog == nil)
        #expect(harness.alerts.reloadCount == 1)
    }

    @Test("로그인을 취소하면 다시 묻는다 [#37 AC-4]")
    func canceled() async {
        let harness = Harness(login: .canceled)
        harness.alerts.sessionExpired()

        await harness.logIn()

        #expect(harness.kind == .sessionExpired)
    }

    @Test("로그인에 실패하면 안내한 뒤 다시 묻는다 [#37 AC-4]")
    func failed() async {
        let harness = Harness(login: .failed)
        harness.alerts.sessionExpired()

        await harness.logIn()
        #expect(harness.kind == .loginFailed(.kakao))

        harness.alerts.closeLoginFailure()
        #expect(harness.kind == .sessionExpired)
    }

    @Test("다시 로그인한 계정이 회원이 아니면 로그인 화면으로 간다 [#37 AC-4]")
    func needsSignup() async {
        let harness = Harness(signedUp: false)
        var signedOut = false
        harness.alerts.onSignedOut = { signedOut = true }
        harness.alerts.sessionExpired()

        await harness.logIn()

        #expect(signedOut)
        #expect(harness.alerts.reloadCount == 0)
    }

    @Test("서버 로그인이 실패하면 로그인하지 못했다고 알린다 [#37 AC-4]")
    func serverFails() async {
        let harness = Harness()
        harness.alerts.sessionExpired()
        await harness.api.simulateFailure(ApiError.server)

        await harness.logIn()

        #expect(harness.kind == .loginFailed(.kakao))
        #expect(harness.alerts.reloadCount == 0)
    }

    @Test("저장한 로그인 수단이 없으면 로그인 화면으로 간다 [#37 AC-4]")
    func noProvider() async {
        let harness = Harness()
        await harness.providers.clear()
        var signedOut = false
        harness.alerts.onSignedOut = { signedOut = true }
        harness.alerts.sessionExpired()

        await harness.logIn()

        #expect(signedOut)
        #expect(harness.alerts.dialog == nil)
    }
}

@MainActor
struct AlertsPermissionTests {
    @Test("첫 처방 뒤에 시트를 한 번만 연다 [#37 AC-7]")
    func sheetOnce() async {
        let harness = Harness()

        await harness.alerts.prescriptionCreated()
        #expect(harness.alerts.showsPermissionSheet)
        harness.alerts.showsPermissionSheet = false
        await harness.alerts.prescriptionCreated()

        #expect(!harness.alerts.showsPermissionSheet)
    }

    @Test("`알림 받기`는 권한을 요청하고 시트를 닫는다 [#37 AC-7]")
    func allow() async {
        let harness = Harness()
        await harness.alerts.prescriptionCreated()

        await harness.alerts.allowNotifications()

        #expect(!harness.alerts.showsPermissionSheet)
        #expect(await harness.permission.requestCount == 1)
    }

    @Test("거절했으면 하루에 한 번만 알린다 [#37 AC-8]")
    func offOncePerDay() async {
        let harness = Harness(permission: .denied)

        await harness.alerts.mainBecameActive()
        #expect(harness.kind == .notificationsOff)
        harness.alerts.closeNotificationsOff()
        await harness.alerts.mainBecameActive()

        #expect(harness.alerts.dialog == nil)
    }

    @Test("권한이 이미 정해졌으면 시트를 열지 않는다 [#37 AC-7]", arguments: [
        NotificationStatus.authorized, .denied,
    ])
    func noSheet(status: NotificationStatus) async {
        let harness = Harness(permission: status)

        await harness.alerts.prescriptionCreated()

        #expect(!harness.alerts.showsPermissionSheet)
    }

    @Test("시트에서 거절하면 그날은 알림 꺼짐을 알리지 않는다 [#37 AC-8]")
    func deniedNow() async {
        let harness = Harness(answer: .denied)
        await harness.alerts.prescriptionCreated()
        await harness.alerts.allowNotifications()

        await harness.alerts.mainBecameActive()

        #expect(harness.alerts.dialog == nil)
    }

    @Test("다음 날에는 알림 꺼짐을 다시 알린다 [#37 AC-8]")
    func offNextDay() async {
        let harness = Harness(permission: .denied)
        await harness.store.saveOffDialogDay(day.adding(days: -1))

        await harness.alerts.mainBecameActive()

        #expect(harness.kind == .notificationsOff)
    }

    @Test("보여 준 안내는 기기에 남는다 [#37 AC-6, AC-7, AC-8]")
    func stored() async {
        let suite = "alerts-\(UUID().uuidString)"
        defer { UserDefaults.standard.removePersistentDomain(forName: suite) }
        let first = UserDefaultsAlertStore(suiteName: suite)
        await first.saveSeenTermsDate(day)
        await first.saveAskedPermission()
        await first.saveOffDialogDay(day.adding(days: 1))

        let second = UserDefaultsAlertStore(suiteName: suite)

        #expect(await second.seenTermsDate() == day)
        #expect(await second.askedPermission())
        #expect(await second.offDialogDay() == day.adding(days: 1))
    }

    @Test("끊기면 오프라인이고, 다시 이어지면 다시 불러온다 [#37 AC-1, AC-2]")
    func network() async {
        let harness = Harness()
        let watching = Task { await harness.alerts.watchNetwork() }
        defer { watching.cancel() }

        harness.network.set(isConnected: false)
        for _ in 0 ..< 100 where !harness.alerts.isOffline {
            await Task.yield()
        }
        #expect(harness.alerts.isOffline)

        harness.network.set(isConnected: true)
        for _ in 0 ..< 100 where harness.alerts.reloadCount == 0 {
            await Task.yield()
        }
        #expect(!harness.alerts.isOffline)
        #expect(harness.alerts.reloadCount == 1)
    }
}

@MainActor
struct FamilyLoadErrorTests {
    @Test("가족을 못 불러오면 오류가 있고, 다시 불러오면 지워진다 [#37 AC-13]")
    func retry() async {
        let api = MockApiClient()
        await api.simulateFailure(ApiError.server)
        var loaded = false
        let viewModel = FamilyLoadViewModel(
            family: FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore()),
            onLoaded: { _ in loaded = true }
        )

        await viewModel.load()
        #expect(viewModel.error == .server)

        await api.simulateFailure(nil)
        await viewModel.load()
        #expect(viewModel.error == nil)
        #expect(loaded)
    }
}
