import Foundation
import Observation
import YakCore

/// 화면에 상관없이 뜨는 것: 오프라인 띠, 로그인 만료, 강제 업데이트, 약관 변경, 알림 권한(#37).
@Observable
@MainActor
final class AlertsViewModel {
    enum Dialog: Equatable {
        case forceUpdate
        case sessionExpired
        case loginFailed(SocialProvider)
        case termsChanged(LocalDate)
        case notificationsOff
    }

    /// 같은 다이얼로그를 다시 띄울 때도 값이 바뀌게 한다
    struct DialogRequest: Equatable {
        let id: Int
        let kind: Dialog
    }

    private(set) var isOffline = false
    private(set) var dialog: DialogRequest?
    var showsPermissionSheet = false
    /// 다시 로그인했거나 다시 연결됐다. 화면이 값이 바뀌면 다시 불러온다
    private(set) var reloadCount = 0

    @ObservationIgnored private let auth: AuthRepository
    @ObservationIgnored private let socialLogin: any SocialLoginClient
    @ObservationIgnored private let providers: any LoginProviderStore
    @ObservationIgnored private let network: any NetworkMonitor
    @ObservationIgnored let permission: any NotificationPermission
    @ObservationIgnored private let store: any AlertStore
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let appVersion: String
    /// 로그인이 만료돼 다시 로그인한 결과가 회원이 아니거나 저장한 수단이 없으면 로그인 화면으로 간다
    @ObservationIgnored var onSignedOut: @MainActor () -> Void = {}

    @ObservationIgnored private var needsUpdate = false
    @ObservationIgnored private var isExpired = false
    @ObservationIgnored private var failedProvider: SocialProvider?
    @ObservationIgnored private var isLoggingIn = false
    @ObservationIgnored private var termsDate: LocalDate?
    @ObservationIgnored private var showsOff = false
    /// 탭 화면에서만 약관과 알림 안내를 띄운다
    @ObservationIgnored private var isInMain = false
    @ObservationIgnored private var dialogId = 0
    @ObservationIgnored private(set) var loginTask: Task<Void, Never>?

    init(
        auth: AuthRepository,
        socialLogin: any SocialLoginClient,
        providers: any LoginProviderStore,
        network: any NetworkMonitor,
        permission: any NotificationPermission,
        store: any AlertStore,
        clock: AppClock,
        appVersion: String
    ) {
        self.auth = auth
        self.socialLogin = socialLogin
        self.providers = providers
        self.network = network
        self.permission = permission
        self.store = store
        self.clock = clock
        self.appVersion = appVersion
    }

    // MARK: - 구독

    func watchNetwork() async {
        for await isConnected in network.connections() {
            let wasOffline = isOffline
            isOffline = !isConnected
            if wasOffline, isConnected {
                reloadCount += 1
                await checkNotice()
            }
        }
    }

    func watchSession() async {
        for await _ in await auth.sessionExpirations() {
            sessionExpired()
        }
    }

    func sessionExpired() {
        guard !isExpired else { return }
        isExpired = true
        present()
    }

    /// 앱을 열 때와 앞으로 올 때. 읽지 못하면 다음에 다시 읽는다
    func checkNotice() async {
        guard let notice = try? await auth.appNotice() else { return }
        needsUpdate = notice.requiresUpdate(current: appVersion)
        if let date = notice.termsChangesOn, await store.seenTermsDate() != date {
            termsDate = date
        } else {
            termsDate = nil
        }
        present()
    }

    // MARK: - 탭 화면

    /// 탭 화면에 들어왔거나 앱이 앞으로 왔다. 권한을 거절했으면 하루에 한 번 알린다(10-exceptions 6절)
    func mainBecameActive() async {
        isInMain = true
        let today = LocalDate(clock.now)
        if await permission.status() == .denied, await store.offDialogDay() != today {
            await store.saveOffDialogDay(today)
            showsOff = true
        }
        present()
    }

    func leftMain() {
        isInMain = false
        showsOff = false
        showsPermissionSheet = false
        present()
    }

    /// 처방을 걸었다. 이 기기에서 처음이고 아직 묻지 않았으면 시트를 연다(Z6c)
    func prescriptionCreated() async {
        guard await !store.askedPermission(), await permission.status() == .notDetermined else { return }
        await store.saveAskedPermission()
        showsPermissionSheet = true
    }

    func allowNotifications() async {
        showsPermissionSheet = false
        await permission.request()
        // 방금 거절했으면 오늘은 다시 알리지 않는다
        if await permission.status() == .denied {
            await store.saveOffDialogDay(LocalDate(clock.now))
        }
    }

    // MARK: - 다이얼로그의 버튼

    /// 스토어를 연 뒤에도 다이얼로그는 남는다
    func updateTapped() {
        present(reshows: true)
    }

    func loginTapped() {
        guard !isLoggingIn else { return }
        isLoggingIn = true
        present(reshows: true)
        loginTask = Task { [weak self] in
            await self?.logInAgain()
        }
    }

    func closeLoginFailure() {
        failedProvider = nil
        present(reshows: true)
    }

    func closeTerms() async {
        if let date = termsDate {
            termsDate = nil
            present(reshows: true)
            await store.saveSeenTermsDate(date)
        }
    }

    func closeNotificationsOff() {
        showsOff = false
        present(reshows: true)
    }

    private func logInAgain() async {
        defer {
            isLoggingIn = false
            present()
        }
        guard let provider = await providers.load() else {
            signOut()
            return
        }
        do {
            let token = try await socialLogin.signIn(with: provider)
            switch try await auth.login(provider: provider, providerToken: token) {
            case .signedIn:
                isExpired = false
                reloadCount += 1
            case .needsSignup:
                signOut()
            }
        } catch SocialLoginError.canceled {
            return // 취소하면 `다시 로그인해 주세요`가 다시 보인다
        } catch {
            failedProvider = provider
        }
    }

    private func signOut() {
        isExpired = false
        onSignedOut()
    }

    /// `reshows`면 같은 다이얼로그도 새로 띄운다. 버튼을 누르면 다이얼로그가 닫히기 때문이다
    private func present(reshows: Bool = false) {
        let kind: Dialog? = if needsUpdate {
            .forceUpdate
        } else if let failedProvider {
            .loginFailed(failedProvider)
        } else if isExpired {
            isLoggingIn ? nil : .sessionExpired
        } else if isInMain, let termsDate {
            .termsChanged(termsDate)
        } else if isInMain, showsOff {
            .notificationsOff
        } else {
            nil
        }
        guard reshows || kind != dialog?.kind else { return }
        dialogId += 1
        dialog = kind.map { DialogRequest(id: dialogId, kind: $0) }
    }
}
