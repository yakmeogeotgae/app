import Foundation
import Observation
import YakCore

/// 디버그 시작 화면이 설정을 불러온 뒤 갈 곳.
enum SettingsLaunchAction {
    case editProfile
    case withdraw
}

/// G1-Settings. 내 프로필, 휴대폰 알림 설정, 약관, 앱 버전, 로그아웃, 탈퇴(MEM-5, MEM-14, MEM-17).
@Observable
@MainActor
final class SettingsViewModel {
    private(set) var loadState: LoadState = .loading
    private(set) var member: Member?
    private(set) var provider: SocialProvider?
    /// 로그아웃 다이얼로그(10-exceptions 1절)
    private(set) var showsLogoutDialog = false
    /// 탈퇴 준비 중. 이동안 다시 눌러도 요청하지 않는다(AC-18)
    private(set) var isPreparingWithdraw = false
    private(set) var isSigningOut = false
    private(set) var toast: FamilyToast?

    let appVersion: String
    @ObservationIgnored private let termsURL: URL?
    @ObservationIgnored private let privacyURL: URL?
    /// 휴대폰 설정의 이 앱 알림 화면(AC-4)
    @ObservationIgnored private let notificationSettingsURL: URL?
    @ObservationIgnored private let openURL: @MainActor (URL) -> Void
    @ObservationIgnored private(set) var reloadTask: Task<Void, Never>?

    @ObservationIgnored private let account: AccountRepository
    @ObservationIgnored private let onEditProfile: @MainActor (Member) -> Void
    @ObservationIgnored private let onWithdraw: @MainActor (WithdrawalPlan) -> Void
    @ObservationIgnored private let onSignedOut: @MainActor () -> Void
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?
    /// 디버그 시작 화면(`-YakScreen myProfile|nextLeader|withdraw`)이면 처음 불러온 뒤 그 화면으로 간다
    @ObservationIgnored var launchAction: SettingsLaunchAction?

    init(
        account: AccountRepository,
        appVersion: String,
        links: LegalLinks,
        notificationSettingsURL: URL?,
        openURL: @escaping @MainActor (URL) -> Void,
        onEditProfile: @escaping @MainActor (Member) -> Void,
        onWithdraw: @escaping @MainActor (WithdrawalPlan) -> Void,
        onSignedOut: @escaping @MainActor () -> Void
    ) {
        self.account = account
        self.appVersion = appVersion
        termsURL = links.terms
        privacyURL = links.privacy
        self.notificationSettingsURL = notificationSettingsURL
        self.openURL = openURL
        self.onEditProfile = onEditProfile
        self.onWithdraw = onWithdraw
        self.onSignedOut = onSignedOut
    }

    /// `카카오로 로그인했어요`. 로그인 수단을 모르면 nil이다(AC-3)
    var providerText: String? {
        switch provider {
        case .kakao: String(localized: "settings_provider_kakao")
        case .apple: String(localized: "settings_provider_apple")
        case nil: nil
        }
    }

    func load() async {
        if member == nil {
            loadState = .loading
        }
        do {
            let loaded = try await account.me()
            let provider = await account.loginProvider()
            guard !Task.isCancelled else { return }
            member = loaded
            self.provider = provider
            loadState = .loaded
            runLaunchAction()
        } catch {
            guard !Task.isCancelled else { return }
            if member == nil {
                loadState = .failed
            }
        }
    }

    func editProfile() {
        guard let member else { return }
        onEditProfile(member)
    }

    func requestLogout() {
        showsLogoutDialog = true
    }

    func dismissLogout() {
        showsLogoutDialog = false
    }

    /// 서버의 결과와 상관없이 이 기기는 로그아웃된다(AC-14).
    func confirmLogout() {
        showsLogoutDialog = false
        guard !isSigningOut else { return }
        isSigningOut = true
        // 먼저 세션을 끝내고 로그인 화면으로 간다(AC-15). 기기 값 지우기와 서버 로그아웃은
        // 화면의 수명과 상관없이 끝까지 한다. 작업이 저장소만 잡고 뷰모델은 잡지 않는다.
        onSignedOut()
        // 진행 중인 탈퇴 준비는 버린다
        actionTask?.cancel()
        actionTask = Task { [account] in
            await account.signOut()
        }
    }

    /// 다음 가족장이 필요한 가족을 불러와 G5나 G6으로 간다(AC-16, AC-17).
    func startWithdraw() {
        guard !isPreparingWithdraw else { return }
        isPreparingWithdraw = true
        actionTask = Task { [weak self] in
            await self?.prepareWithdraw()
        }
    }

    /// 관리 실패 토스트의 `다시 시도`(AC-18).
    func retryLastAction() {
        startWithdraw()
    }

    func consumeToast() -> FamilyToast? {
        defer { toast = nil }
        return toast
    }

    /// 알림 줄. 휴대폰 설정의 이 앱 알림 화면을 연다(AC-4).
    func openNotificationSettings() {
        open(notificationSettingsURL)
    }

    /// 약관(A1)의 `보기`와 같은 주소. 임시 값이면 주소가 없어 아무것도 하지 않는다(AC-5).
    func openTerms() {
        open(termsURL)
    }

    func openPrivacy() {
        open(privacyURL)
    }

    /// 불러오기 오류의 `다시 시도`(AC-6).
    func retryLoad() {
        reloadTask?.cancel()
        reloadTask = Task { [weak self] in
            await self?.load()
        }
    }

    private func open(_ url: URL?) {
        guard let url else { return }
        openURL(url)
    }

    /// 불러오기와 탈퇴 준비를 멈춘다. 로그아웃은 끝까지 간다.
    func cancel() {
        reloadTask?.cancel()
        if isPreparingWithdraw, !isSigningOut {
            actionTask?.cancel()
        }
    }

    private func runLaunchAction() {
        guard let action = launchAction else { return }
        launchAction = nil
        switch action {
        case .editProfile: editProfile()
        case .withdraw: startWithdraw()
        }
    }

    private func prepareWithdraw() async {
        defer { isPreparingWithdraw = false }
        do {
            let plan = try await account.withdrawalPlan()
            guard !Task.isCancelled else { return }
            onWithdraw(plan)
        } catch {
            guard !Task.isCancelled else { return }
            toast = FamilyToast(message: String(localized: "error_offline_toast"), retry: true)
        }
    }
}
