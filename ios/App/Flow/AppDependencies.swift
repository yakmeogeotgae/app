import Foundation
import YakCore
import YakDesign

/// 화면이 쓰는 의존성을 한곳에서 만든다(ADR-0009 생성자 주입).
struct AppDependencies: Sendable {
    let api: any ApiClient
    let tokenStore: any TokenStore
    let socialLogin: any SocialLoginClient
    /// 탈퇴할 때 Apple 로그인을 다시 한다(#42)
    let apple: any AppleAuthorizer
    let launch: LaunchOptions
    let legalLinks: LegalLinks
    let lastFamilyStore: any LastFamilyStore
    let providerStore: any LoginProviderStore
    let clock: AppClock
    /// 로그인 세션의 세대 값. `AppFlow`와 함께 쓴다(#34 AC-15)
    let session: SessionCounter
    let network: any NetworkMonitor
    let permission: any NotificationPermission
    let alertStore: any AlertStore
    let storeURL: URL?
    /// 카카오톡 공유. 앱 키가 없으면 nil이다(#41)
    var kakao: (any KakaoGateway)?
    var pushTokens: any PushTokens = NoPushTokens()
    var pushInbox = PushInbox()
    #if DEBUG
        /// 상황을 일으키는 목. 상황을 고르기 전의 네트워크와 권한은 실제 값이다
        var debugControls: DebugControls?
    #endif

    var auth: AuthRepository {
        AuthRepository(api: api, tokenStore: tokenStore, providerStore: providerStore)
    }

    /// 만들 때의 세션에서만 마지막 가족을 쓴다. 로그아웃 뒤에 늦게 온 결과가 다시 쓰지 않는다(#34 AC-15).
    var family: FamilyRepository {
        FamilyRepository(
            api: api,
            lastFamilyStore: SessionScopedLastFamilyStore(base: lastFamilyStore, session: session)
        )
    }

    var account: AccountRepository {
        AccountRepository(
            api: api,
            tokenStore: tokenStore,
            lastFamilyStore: lastFamilyStore,
            providerStore: providerStore,
            push: pushTokens
        )
    }

    var medications: MedicationRepository {
        MedicationRepository(api: api)
    }

    var pets: PetRepository {
        PetRepository(api: api)
    }

    /// 디버그 빌드의 `-YakCodeOnBackground`. 앱이 뒤로 가면 다른 기기가 새 코드를 만든 것처럼 바꾼다.
    func applyBackgroundSample() async {
        #if DEBUG
            guard launch.changesCodeOnBackground, let mock = api as? MockApiClient else { return }
            await mock.simulateInvite(
                familyId: MockData.ID.family,
                code: Self.backgroundSampleCode,
                expiresAt: clock.now.addingTimeInterval(3 * 3600)
            )
        #endif
    }

    static let backgroundSampleCode = "N3WC0D"

    var today: TodayRepository {
        TodayRepository(api: api)
    }

    var history: HistoryRepository {
        HistoryRepository(api: api)
    }

    /// 디버그 빌드의 `-YakSession`을 따른다. Keychain을 쓰지 못하면 그대로 둔다.
    func applyLaunchSession() async {
        switch launch.session {
        case nil: return
        case .signedOut: try? await tokenStore.clear()
        case .member:
            try? await tokenStore.save(AuthTokens(accessToken: "mock-access", refreshToken: "mock-refresh"))
            await providerStore.save(.kakao)
        }
        // 가족 탭 화면은 늘 콩이네에서 연다. 앞 실행이 다른 가족으로 바꿨어도 같다.
        if launch.screen?.opensFamilyTab == true || launch.screen?.opensMedicationTab == true
            || launch.screen?.opensHistoryTab == true
        {
            await lastFamilyStore.save(MockData.ID.family)
        }
        #if DEBUG
            guard let mock = api as? MockApiClient else { return }
            switch launch.screen {
            case .kicked:
                // 내보내짐 화면(B6)을 찍으려고 지금 회원을 콩이네에서 내보낸다.
                await mock.simulateRemoval(familyId: MockData.ID.family)
            case .familyNew:
                await mock.simulateFreshFamily()
            default:
                break
            }
            // 가족 탭 시안의 코드 KG4A2P와 남은 시간 23시간 12분(App-5-Family).
            if launch.screen?.opensFamilyTab == true, launch.fillsDesignSample, launch.screen != .familyNew {
                await mock.simulateInvite(
                    familyId: MockData.ID.family,
                    code: MockData.Code.parents,
                    expiresAt: clock.now.addingTimeInterval(23 * 3600 + 12 * 60)
                )
            }
        #endif
    }

    /// 서버 주소(`YakAPIBaseURL`). 비었거나 임시 값이거나 https가 아니면 nil이다
    static func serverURL(_ infoDictionary: [String: Any]) -> URL? {
        LegalLinks.url(infoDictionary["YakAPIBaseURL"])
    }

    /// 앱이 쓰는 의존성. Release는 실제 서버와 실제 SDK만 쓴다. Debug는 서버 주소(`API_BASE_URL`)가 있으면
    /// 실제 서버를, 없으면 목 API를 쓴다(#44). 카카오 앱 키가 있으면 카카오만 실제 SDK를 쓴다(#41).
    /// 시작 인자(`-Yak…`)를 준 실행은 화면 테스트와 스크린샷이라 목만 쓴다.
    /// Team ID가 있으면 Apple은 AuthenticationServices를 쓴다(#42).
    static func live(
        arguments: [String] = ProcessInfo.processInfo.arguments,
        infoDictionary: [String: Any] = Bundle.main.infoDictionary ?? [:]
    ) -> AppDependencies {
        let launch = LaunchOptions(arguments: arguments)
        let container = SharedContainer(infoDictionary: infoDictionary)
        let automated = arguments.contains { $0.hasPrefix("-Yak") }
        let usesKakao = KakaoAppKey.value(infoDictionary["YakKakaoAppKey"]) != nil && !automated
        let kakao: (any KakaoGateway)? = usesKakao ? LiveKakaoGateway() : nil
        #if DEBUG
            let usesApple = AppleTeamID.value(infoDictionary["YakAppleTeamID"]) != nil && !automated
            let apple: any AppleAuthorizer = usesApple ? LiveAppleAuthorizer() : MockAppleAuthorizer()
            let server = automated ? nil : serverURL(infoDictionary)
            // 실제 서버에는 목 로그인의 가짜 토큰을 보내지 않는다. 키가 없는 수단은 실패한다
            let fallback: any SocialLoginClient = server == nil
                ? MockSocialLoginClient()
                : UnavailableSocialLoginClient()
            let others: any SocialLoginClient = usesApple
                ? AppleSocialLoginClient(apple: apple, others: fallback)
                : fallback
            // `-YakSituation`은 매번 같은 화면이 나오게 실제 네트워크, 권한, 저장 값을 쓰지 않는다.
            let isolated = launch.situation != nil
            let network = SimulatedNetworkMonitor(base: isolated ? nil : PathNetworkMonitor())
            let permission = SimulatedNotificationPermission(base: isolated ? nil : SystemNotificationPermission())
            let member = launch.member.map { "member-\($0)" } ?? MockData.ID.taepung
            let clock = launch.clock()
            let tokenStore = KeychainStore(accessGroup: container?.keychainAccessGroup)
            let mock: MockApiClient? = server == nil ? MockApiClient(
                clock: clock,
                currentMemberId: member,
                socialAccountSignedUp: launch.socialAccountSignedUp,
                failure: launch.failsRequests ? ApiError.server : nil,
                scenario: launch.scenario ?? .design
            ) : nil
            let api: any ApiClient = mock
                ?? LiveApiClient(baseURL: server ?? URL(fileURLWithPath: "/"), tokenStore: tokenStore, clock: clock)
            // 시작 인자(`-Yak…`)를 준 실행은 실제 FCM을 쓰지 않는다
            let usesPush = PushSetup.isConfigured && !automated
            let pushInbox = launch.push.map { PushInbox(pending: $0) } ?? .shared
            return AppDependencies(
                api: api,
                tokenStore: tokenStore,
                socialLogin: kakao.map { KakaoSocialLoginClient(kakao: $0, others: others) } ?? others,
                apple: apple,
                launch: launch,
                legalLinks: LegalLinks(infoDictionary: infoDictionary),
                lastFamilyStore: launch.lastFamilyStore(appGroup: container?.appGroupID),
                providerStore: UserDefaultsLoginProviderStore(suiteName: container?.appGroupID),
                clock: clock,
                session: SessionCounter(),
                network: network,
                permission: permission,
                alertStore: isolated ? InMemoryAlertStore() : UserDefaultsAlertStore(suiteName: container?.appGroupID),
                storeURL: LegalLinks.url(infoDictionary["YakStoreURL"]),
                kakao: kakao,
                pushTokens: usesPush ? FirebasePushTokens() : NoPushTokens(),
                pushInbox: pushInbox,
                debugControls: mock.map { DebugControls(api: $0, network: network, permission: permission) }
            )
        #else
            // 값이 없으면 빌드의 `Check release team`이 먼저 실패한다(docs/credentials.md)
            let tokenStore = KeychainStore(accessGroup: container?.keychainAccessGroup)
            let apple = LiveAppleAuthorizer()
            let releaseKakao: any KakaoGateway = LiveKakaoGateway()
            return AppDependencies(
                api: LiveApiClient(
                    baseURL: serverURL(infoDictionary) ?? URL(fileURLWithPath: "/"),
                    tokenStore: tokenStore
                ),
                tokenStore: tokenStore,
                socialLogin: AppleSocialLoginClient(
                    apple: apple,
                    others: KakaoSocialLoginClient(kakao: releaseKakao, others: UnavailableSocialLoginClient())
                ),
                apple: apple,
                launch: launch,
                legalLinks: LegalLinks(infoDictionary: infoDictionary),
                lastFamilyStore: launch.lastFamilyStore(appGroup: container?.appGroupID),
                providerStore: UserDefaultsLoginProviderStore(suiteName: container?.appGroupID),
                clock: SystemClock(),
                session: SessionCounter(),
                network: PathNetworkMonitor(),
                permission: SystemNotificationPermission(),
                alertStore: UserDefaultsAlertStore(suiteName: container?.appGroupID),
                storeURL: LegalLinks.url(infoDictionary["YakStoreURL"]),
                kakao: releaseKakao,
                pushTokens: FirebasePushTokens(),
                pushInbox: .shared
            )
        #endif
    }
}

/// 디버그 빌드의 시작 상태(spec #17 "AI가 정한 것"). 릴리스 빌드는 인자를 읽지 않고 기본값을 쓴다.
struct LaunchOptions: Equatable, Sendable {
    enum Session: String {
        /// 저장된 토큰을 지운다
        case signedOut = "none"
        /// 목 토큰을 저장한다
        case member
    }

    enum Screen: String {
        /// 넘어가지 않는 스플래시
        case splash
        case login
        case terms
        case signupProfile
        // 가족 시작 (#18)
        case familyStart
        case familyName
        case petRegister
        case joinCode
        case joinConfirm
        /// 스플래시 뒤 내보내짐 안내. 지금 회원을 콩이네에서 내보낸다
        case kicked
        /// 탭 화면에서 가족 바꾸기 시트를 연 채로 시작한다
        case familySwitch
        // 기록 탭 (#31)
        /// App-4-History
        case history
        /// 콩이를 고르고 어제를 연 기록 탭(App-4-HistoryPet)
        case historyPet
        // 가족 탭 (#33)
        /// 가족 탭(App-5-Family). `-YakMember mom`이면 App-5-FamilyMember다
        case family
        /// 태풍 혼자, 반려동물과 코드가 없는 콩이네(App-5-FamilyNew)
        case familyNew
        /// 가족 탭에서 아빠의 구성원 메뉴(G9)를 연다
        case memberMenu
        /// 내보낸 사람(G8)
        case blocked
        /// 콩이 프로필(G3, #64)
        case petProfile
        /// 별이 된 아이들(G7, #64)
        case starPets
        /// 가족 이름 바꾸기(#65)
        case familyRename
        // 설정 (#34). 가족 탭 위에 쌓아 연다
        /// G1-Settings
        case settings
        /// G4-MyProfile
        case myProfile
        /// 콩이네의 G5-NextLeader
        case nextLeader
        /// G6-Withdraw. `-YakFillSample YES`면 체크한 채다
        case withdraw

        /// 약 탭 (#25)
        /// D1-MedList
        case medications
        /// App-3-AddMedication
        case addMedication
        /// 심장약의 D2-MedDetail
        case medicationDetail

        /// 기록 탭에서 시작하는 화면
        var opensHistoryTab: Bool {
            [.history, .historyPet].contains(self)
        }

        /// 약 탭에서 시작하는 화면
        var opensMedicationTab: Bool {
            [.medications, .addMedication, .medicationDetail].contains(self)
        }

        /// 가족 탭에서 시작하는 화면
        var opensFamilyTab: Bool {
            [.family, .familyNew, .memberMenu, .blocked, .petProfile, .starPets, .familyRename]
                .contains(self) || opensSettings
        }

        /// 설정에서 시작하는 화면
        var opensSettings: Bool {
            [.settings, .myProfile, .nextLeader, .withdraw].contains(self)
        }
    }

    /// 화면을 연 뒤 띄울 다이얼로그(Z3)
    enum Dialog: String {
        case kick
        case unban
        case newCode
        case deleteFamily
    }

    var session: Session?
    #if DEBUG
        /// 화면을 연 뒤 일으킬 상황(#37)
        var situation: DebugSituation?
        /// 누른 푸시처럼 연다(#43). `type=NUDGE&familyId=..&doseId=..`
        var push: PushPayload?
    #endif
    var socialAccountSignedUp = false
    var screen: Screen?
    /// 시안처럼 채워 연다: 약관 모두 체크, 구름 아이콘과 닉네임 `태풍`
    var fillsDesignSample = false
    /// 가입 프로필의 닉네임 칸에 넣어 연다. 오류 상태를 스크린샷으로 보려고 쓴다
    var sampleNickname: String?
    /// 목의 지금 회원(`sister`, `mom`, `dad`). 없으면 태풍이다
    var member: String?
    /// 목의 요청이 모두 5xx로 실패한다. 저장 실패 다이얼로그를 스크린샷으로 보려고 쓴다
    var failsRequests = false
    /// 화면을 연 뒤 띄울 다이얼로그
    var dialog: Dialog?
    /// 오늘 화면의 토스트가 시간이 지나도 남는다. 화면 테스트가 5초 안에 되돌리기를 누르지 못하는 느린 실행기가 있다(#146)
    var holdsToast = false
    /// 앱이 뒤로 가면 목의 콩이네 초대 코드를 `N3WC0D`로 바꾼다. 앞으로 올 때 다시 불러오는지 UI 테스트가 본다(#33 AC-24)
    var changesCodeOnBackground = false
    /// 목의 오늘 복용의 시작 상태(#21). 정하면 그 시나리오의 시각에서 흘러가는 시계로 연다
    var scenario: MockScenario?
    /// 오늘의 이 시각(`HH:mm`, 서울)에서 흘러가는 시계로 연다. 경계 시각의 다시 불러오기를 보려고 쓴다
    var startTime: LocalTime?

    init(
        session: Session? = nil,
        socialAccountSignedUp: Bool = false,
        screen: Screen? = nil,
        fillsDesignSample: Bool = false,
        sampleNickname: String? = nil,
        member: String? = nil
    ) {
        self.session = session
        self.socialAccountSignedUp = socialAccountSignedUp
        self.screen = screen
        self.fillsDesignSample = fillsDesignSample
        self.sampleNickname = sampleNickname
        self.member = member
    }

    init(arguments: [String]) {
        #if DEBUG
            session = Self.value(after: "-YakSession", in: arguments).flatMap(Session.init(rawValue:))
            socialAccountSignedUp = Self.value(after: "-YakSocialSignedUp", in: arguments) == "YES"
            screen = Self.value(after: "-YakScreen", in: arguments).flatMap(Screen.init(rawValue:))
            fillsDesignSample = Self.value(after: "-YakFillSample", in: arguments) == "YES"
            sampleNickname = Self.value(after: "-YakNickname", in: arguments)
            member = Self.value(after: "-YakMember", in: arguments)
            failsRequests = Self.value(after: "-YakFail", in: arguments) == "YES"
            dialog = Self.value(after: "-YakDialog", in: arguments).flatMap(Dialog.init(rawValue:))
            changesCodeOnBackground = Self.value(after: "-YakCodeOnBackground", in: arguments) == "YES"
            holdsToast = Self.value(after: "-YakHoldToast", in: arguments) == "YES"
            scenario = Self.value(after: "-YakScenario", in: arguments).flatMap(MockScenario.init(rawValue:))
            startTime = Self.value(after: "-YakNow", in: arguments).flatMap(Self.time)
            situation = Self.value(after: "-YakSituation", in: arguments).flatMap(DebugSituation.init(rawValue:))
            push = Self.value(after: "-YakPush", in: arguments).flatMap(Self.push)
        #else
            self.init()
        #endif
    }

    /// 토스트 하나를 드는 곳. `holdsToast`면 닫기 전까지 남는다.
    @MainActor
    func toastCenter() -> ToastCenter {
        guard holdsToast else { return ToastCenter() }
        return ToastCenter(sleep: { _ in try await Task.sleep(for: .seconds(3600)) })
    }

    /// 앱의 시계. 시나리오나 시작 시각이 있으면 오늘(서울) 그 시각에서 흘러가는 시계다.
    func clock(base: AppClock = SystemClock()) -> AppClock {
        guard let time = startTime ?? scenario?.startTime else { return base }
        return ShiftedClock(startingAt: LocalDate(base.now).at(time), base: base)
    }

    /// 시나리오로 열면 그 시나리오의 가족(콩이네)에서 시작하고, 기기에 남은 마지막 가족을 쓰지도 바꾸지도 않는다.
    func lastFamilyStore(appGroup: String?) -> any LastFamilyStore {
        if scenario != nil {
            return InMemoryLastFamilyStore(familyId: MockData.ID.family)
        }
        return UserDefaultsLastFamilyStore(suiteName: appGroup)
    }

    /// `HH:mm`
    private static func time(_ text: String) -> LocalTime? {
        let parts = text.split(separator: ":").compactMap { Int($0) }
        guard parts.count == 2, (0 ..< 24).contains(parts[0]), (0 ..< 60).contains(parts[1]) else { return nil }
        return LocalTime(hour: parts[0], minute: parts[1])
    }

    #if DEBUG
        private static func push(_ text: String) -> PushPayload? {
            var data: [String: String] = [:]
            for pair in text.split(separator: "&") {
                let parts = pair.split(separator: "=", maxSplits: 1).map(String.init)
                if parts.count == 2 {
                    data[parts[0]] = parts[1]
                }
            }
            return PushPayload(data: data)
        }
    #endif

    private static func value(after flag: String, in arguments: [String]) -> String? {
        guard let index = arguments.firstIndex(of: flag), arguments.indices.contains(index + 1) else { return nil }
        return arguments[index + 1]
    }
}

/// 약관 `보기`가 여는 주소(A1-Terms). Info.plist의 `YakTermsURL`, `YakPrivacyURL`이다.
/// 비었거나 임시 값(`PLACEHOLDER_`)이거나 https가 아니면 nil이고, `보기`를 눌러도 아무것도 열지 않는다.
struct LegalLinks: Equatable, Sendable {
    let terms: URL?
    let privacy: URL?

    init(terms: URL?, privacy: URL?) {
        self.terms = terms
        self.privacy = privacy
    }

    init(infoDictionary: [String: Any]) {
        terms = Self.url(infoDictionary["YakTermsURL"])
        privacy = Self.url(infoDictionary["YakPrivacyURL"])
    }

    static func url(_ value: Any?) -> URL? {
        guard let text = value as? String, !text.hasPrefix("PLACEHOLDER_"),
              let url = URL(string: text), url.scheme == "https", url.host()?.isEmpty == false
        else { return nil }
        return url
    }
}
