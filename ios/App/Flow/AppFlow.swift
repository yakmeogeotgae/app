import Observation
import YakCore

/// 시작 흐름의 화면 이동(04 6절). 뷰모델은 이동을 요청만 한다(architecture.md 화면 이동).
@Observable
@MainActor
final class AppFlow {
    private(set) var phase: AppPhase
    /// 로그인 화면으로 돌아오면(빈 경로) 가입 초안의 소셜 토큰을 지운다.
    var onboardingPath: [OnboardingRoute] {
        didSet {
            if onboardingPath.isEmpty {
                signupDraft = nil
            }
        }
    }

    private(set) var signupDraft: SignupDraft?

    /// 지금 보는 가족. 탭 화면에 들어왔는데 nil이면 탭 화면이 마지막으로 본 가족을 불러온다(#18 AC-36)
    private(set) var currentFamily: Family?
    /// 가족 만들기와 참여의 진행 중 표시. 화면이 바뀌어도 남는다
    @ObservationIgnored let familyRequests = FamilyRequestGate()
    /// 가족 시작 화면 위, 또는 B7에서 덮어 연 흐름의 경로. 둘이 함께 열리지 않는다
    var familyPath: [FamilyRoute] = []
    /// B7에서 덮어 연 가족 흐름(#18 AC-35)
    var familyCover: FamilyEntry?
    /// 가족을 만든 직후 반려동물 등록. 뒤로 가면 가족이 둘 생겨 경로 밖에서 보여 준다(spec #18 "AI가 정한 것")
    private(set) var petSetupFamily: Family?
    /// 확인하지 않은 내보내짐 안내. 첫 안내를 보여 준다(NOTI-6)
    private(set) var removalNotices: [RemovalNotice] = []
    /// 참여 확인에서 거절돼 초대 코드 화면이 보여 줄 것
    private(set) var pendingJoinRejection: JoinRejection?
    /// 탭 화면에 들어가며 보여 줄 토스트 문구
    private(set) var pendingToast: String?
    /// 가족 바꾸기 시트(B7)
    var showsFamilySwitch = false
    /// 가족 탭에서 쌓은 화면(#33). 지금 가족이 바뀌면 비운다
    var familyTabPath: [FamilyTabRoute] = []
    /// 가족 탭에서 반려동물 등록을 연 횟수
    @ObservationIgnored private(set) var petRegisterVisit = 0
    /// 가족 탭에서 가족 이름 바꾸기를 연 횟수
    @ObservationIgnored private(set) var familyRenameVisit = 0
    /// 디버그 시작 화면이 가족에 들어가며 가족 탭에 쌓을 화면
    @ObservationIgnored private var launchFamilyTabRoute: [FamilyTabRoute] = []
    /// 반려동물 프로필의 `먹는 약` 줄이 약 탭에 열 것을 요청한 약(#64 AC-6). 탭 화면이 처리하고 비운다
    var requestedMedicationId: String?
    /// 푸시가 오늘 탭을 열라고 한 횟수(#43). 바뀌면 탭 화면이 오늘 탭을 고른다
    private(set) var todayRequests = 0
    /// 로그인 세션의 세대 값. 로그아웃과 탈퇴에서 올린다(#34 AC-15)
    @ObservationIgnored let session: SessionCounter

    init(
        phase: AppPhase = .splash,
        onboardingPath: [OnboardingRoute] = [],
        signupDraft: SignupDraft? = nil,
        session: SessionCounter = SessionCounter()
    ) {
        self.phase = phase
        self.onboardingPath = onboardingPath
        self.signupDraft = signupDraft
        self.session = session
    }

    /// 디버그 시작 화면(`-YakScreen`)으로 연다. 없으면 스플래시다.
    convenience init(start screen: LaunchOptions.Screen?, session: SessionCounter = SessionCounter()) {
        let draft = SignupDraft(provider: .kakao, providerToken: "PLACEHOLDER_KAKAO_TOKEN")
        switch screen {
        case nil, .splash: self.init(session: session)
        case .login: self.init(phase: .onboarding, session: session)
        case .terms: self.init(phase: .onboarding, onboardingPath: [.terms], signupDraft: draft, session: session)
        case .signupProfile:
            self.init(
                phase: .onboarding,
                onboardingPath: [.terms, .signupProfile],
                signupDraft: draft,
                session: session
            )
        case .medications, .addMedication, .medicationDetail, .history, .historyPet:
            self.init(phase: .main, session: session)
        case .familyStart: self.init(phase: .familyStart, session: session)
        case .familyName:
            self.init(phase: .familyStart, session: session)
            familyPath = [.familyName]
        case .petRegister:
            self.init(phase: .familyStart, session: session)
            petSetupFamily = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
        case .joinCode:
            self.init(phase: .familyStart, session: session)
            familyPath = [.joinCode]
        case .joinConfirm:
            // B5 시안의 값(콩이네, KG4A2P). 참여하면 목의 본가에 참여한다.
            self.init(phase: .familyStart, session: session)
            let check = InviteCheck(familyId: MockData.ID.parents, familyName: "콩이네", joined: false)
            familyPath = [.joinCode, .joinConfirm(check, code: MockData.Code.parents)]
        case .kicked: self.init(session: session)
        case .familySwitch:
            self.init(phase: .main, session: session)
            showsFamilySwitch = true
        case .family, .familyNew, .memberMenu:
            // 목을 준비(스플래시)한 뒤 가족 탭으로 간다.
            self.init(session: session)
        case .blocked:
            self.init(session: session)
            launchFamilyTabRoute = [.blocked]
        case .petProfile:
            self.init(session: session)
            launchFamilyTabRoute = [.petProfile(id: MockData.ID.kongi, readOnly: false)]
        case .starPets:
            self.init(session: session)
            launchFamilyTabRoute = [.starPets]
        case .familyRename:
            self.init(session: session)
            launchFamilyTabRoute = [.rename]
        case .settings, .myProfile, .nextLeader, .withdraw:
            // 목을 준비한 뒤 가족 탭에 설정을 쌓는다. 화면의 값은 `MainView`가 목에서 불러와 넣는다.
            self.init(session: session)
            launchFamilyTabRoute = [.settings(.settings)]
        }
    }

    /// 로그인 상태 확인, 로그인, 가입이 정한 곳으로 간다. 가입 초안은 지운다.
    func go(to destination: LaunchDestination) {
        signupDraft = nil
        onboardingPath = []
        resetFamilyFlow()
        currentFamily = nil
        switch destination {
        case .login: phase = .onboarding
        case .familyStart: phase = .familyStart
        case .main: phase = .main
        }
    }

    /// 회원이 아닌 소셜 계정이다. 약관부터 가입한다(MEM-3).
    func startSignup(provider: SocialProvider, providerToken: String) {
        signupDraft = SignupDraft(provider: provider, providerToken: providerToken)
        onboardingPath = [.terms]
    }

    /// 필수 3개에 동의했다(MEM-13).
    func agreeToTerms() {
        guard signupDraft != nil, onboardingPath.last == .terms else { return }
        onboardingPath.append(.signupProfile)
    }

    // MARK: - 가족 (#18)

    /// 앱을 열 때 확인하지 않은 내보내짐 안내가 있다(NOTI-6).
    func showRemovalNotices(_ notices: [RemovalNotice]) {
        guard !notices.isEmpty else { return }
        removalNotices = notices
        phase = .kicked
    }

    /// 안내를 모두 확인했다. 속한 가족이 있으면 그 가족, 없으면 가족 시작이다(10-exceptions 2절).
    func finishRemovalNotices(next family: Family?) {
        removalNotices = []
        if let family {
            enterFamily(family)
        } else {
            go(to: .familyStart)
        }
    }

    /// 가족 시작 화면에서는 경로에 쌓고, 탭 화면(B7)에서는 덮어 연다.
    func startFamily(_ entry: FamilyEntry) {
        pendingJoinRejection = nil
        petSetupFamily = nil
        if phase == .main {
            showsFamilySwitch = false
            familyPath = []
            familyCover = entry
        } else {
            familyPath = [entry.route]
        }
    }

    /// B7에서 연 흐름의 첫 화면에서 뒤로 간다.
    func closeFamilyCover() {
        familyCover = nil
        familyPath = []
        petSetupFamily = nil
    }

    /// 가족을 만들었다. 반려동물 등록으로 간다(`features/family.md` 가족을 만든다).
    /// B7에서 덮어 연 흐름이 그새 닫혔으면 다시 열어 반려동물 등록을 보여 준다.
    func familyCreated(_ family: Family) {
        familyPath = []
        petSetupFamily = family
        if phase == .main, familyCover == nil {
            familyCover = .create
        }
    }

    /// 코드의 가족이 참여하지 않은 가족이다(FAM-13).
    func showJoinConfirm(_ check: InviteCheck, code: String) {
        familyPath.append(.joinConfirm(check, code: code))
    }

    /// 참여 확인에서 거절됐다. 초대 코드 화면으로 돌아가 거절을 보여 준다.
    func rejectJoin(_ rejection: JoinRejection) {
        while let last = familyPath.last, last != .joinCode {
            familyPath.removeLast()
        }
        pendingJoinRejection = rejection
    }

    func consumeJoinRejection() -> JoinRejection? {
        defer { pendingJoinRejection = nil }
        return pendingJoinRejection
    }

    /// 그 가족의 오늘 화면으로 간다. 가족 흐름은 모두 닫는다.
    func enterFamily(_ family: Family, toast: String? = nil) {
        resetFamilyFlow()
        if currentFamily?.id != family.id {
            familyTabPath = launchFamilyTabRoute
            launchFamilyTabRoute = []
        }
        currentFamily = family
        pendingToast = toast
        phase = .main
    }

    /// 초대 코드로 참여했다. 그 가족으로 들어가고 `{가족}에 참여했어요`를 보여 준다(AC-28).
    func joined(_ family: Family) {
        enterFamily(family, toast: String(localized: "join_done_toast \(family.name)"))
    }

    /// 가족 흐름에서 한 화면 뒤로 간다. 참여 확인에서 가면 초대 코드 화면이다(AC-29).
    func popFamilyRoute() {
        guard !familyPath.isEmpty else { return }
        familyPath.removeLast()
    }

    /// 누른 푸시의 가족 오늘 화면을 연다(#43 AC-4). 덮어 연 화면과 가족 탭에 쌓은 화면은 닫는다.
    func showPushTarget(_ family: Family) {
        familyTabPath = []
        enterFamily(family)
        todayRequests += 1
    }

    // MARK: - 가족 탭 (#33)

    func showBlocked() {
        pushFamilyTab(.blocked)
    }

    func showPetRegister() {
        guard familyTabPath.last != .petRegister else { return }
        petRegisterVisit += 1
        pushFamilyTab(.petRegister)
    }

    func showPetProfile(_ id: String, readOnly: Bool = false) {
        pushFamilyTab(.petProfile(id: id, readOnly: readOnly))
    }

    func showStarPets() {
        pushFamilyTab(.starPets)
    }

    /// 빠르게 두 번 눌러도 같은 화면은 한 번만 쌓는다.
    private func pushFamilyTab(_ route: FamilyTabRoute) {
        guard familyTabPath.last != route else { return }
        familyTabPath.append(route)
    }

    /// `route`가 맨 위일 때만 닫는다. 늦게 끝난 요청이 그새 연 다른 화면을 닫지 않는다
    func popFamilyTab(if route: FamilyTabRoute) {
        guard familyTabPath.last == route else { return }
        popFamilyTab()
    }

    /// 반려동물 등록이 끝났다. 늦게 끝난 등록이 다른 화면이나 다른 가족의 화면을 닫지 않는다.
    /// `visit`은 요청한 화면을 열 때의 `petRegisterVisit`이다. 뒤로 가서 다시 연 등록 화면은 닫지 않는다.
    func finishPetRegister(_ familyId: String, visit: Int) {
        guard currentFamily?.id == familyId, visit == petRegisterVisit else { return }
        popFamilyTab(if: .petRegister)
    }

    /// 내보낸 사람이 403을 받았다. 늦게 온 결과가 다른 화면이나 다른 가족의 화면을 닫지 않는다.
    func closeBlocked(_ familyId: String) {
        guard currentFamily?.id == familyId else { return }
        popFamilyTab(if: .blocked)
    }

    func showFamilyRename() {
        guard familyTabPath.last != .rename else { return }
        familyRenameVisit += 1
        pushFamilyTab(.rename)
    }

    /// 지금 연 이름 바꾸기 화면의 결과 처리. 연 때의 `familyRenameVisit`을 잡아 둔다.
    func familyRenameResults(
        _ familyId: String
    ) -> (renamed: @MainActor (Family) -> Void, close: @MainActor () -> Void) {
        let visit = familyRenameVisit
        return (
            renamed: scoped { [weak self] in self?.familyRenamed($0, visit: visit) },
            close: scoped { [weak self] in self?.closeFamilyRename(familyId, visit: visit) }
        )
    }

    /// 이름 바꾸기 화면을 닫는다. 늦게 온 결과가 다른 화면이나 다른 가족의 화면을 닫지 않는다.
    /// `visit`은 요청한 화면을 열 때의 `familyRenameVisit`이다. 뒤로 가서 다시 연 화면은 닫지 않는다.
    func closeFamilyRename(_ familyId: String, visit: Int) {
        guard currentFamily?.id == familyId, visit == familyRenameVisit else { return }
        popFamilyTab(if: .rename)
    }

    /// 지금 가족의 이름을 바꿨다. 그새 가족을 바꿨으면 그대로 둔다.
    func familyRenamed(_ family: Family, visit: Int) {
        guard currentFamily?.id == family.id else { return }
        currentFamily = family
        closeFamilyRename(family.id, visit: visit)
    }

    /// 지금 가족이 없어졌다. 비우면 탭 화면이 남은 가족을 불러오고, 없으면 가족 시작이다(FAM-16, FAM-19).
    func leaveFamily(_ familyId: String) {
        guard currentFamily?.id == familyId else { return }
        resetFamilyFlow()
        familyTabPath = []
        currentFamily = nil
    }

    func popFamilyTab() {
        guard !familyTabPath.isEmpty else { return }
        familyTabPath.removeLast()
    }

    // MARK: - 설정 (#34)

    /// 가족 탭이나 가족 시작(B1)의 톱니바퀴(AC-1).
    func openSettings() {
        settingsPath = [.settings]
    }

    /// 설정 위에만 연다. 설정을 떠난 뒤 늦게 온 요청은 무시한다.
    func showMyProfile(_ member: Member) {
        guard settingsPath.last == .settings else { return }
        settingsPath.append(.myProfile(member))
    }

    /// 내 프로필을 저장했다. 그새 뒤로 갔으면 그대로 둔다(AC-11).
    func finishMyProfile() {
        guard case .myProfile = settingsPath.last else { return }
        settingsPath.removeLast()
    }

    /// 고를 가족이 있으면 첫 G5, 없으면 G6(AC-16, AC-17). 설정을 떠난 뒤 늦게 온 계획은 무시한다.
    func startWithdraw(_ plan: WithdrawalPlan) {
        guard settingsPath.last == .settings else { return }
        settingsPath.append(Self.withdrawRoute(WithdrawDraft(plan: plan)))
    }

    /// G5에서 고른 뒤 다음 가족의 G5나 G6(AC-21).
    /// 맨 위가 그 draft를 만든 G5일 때만 쌓는다. 두 번 누르면 한 번만 쌓인다.
    func continueWithdraw(_ draft: WithdrawDraft) {
        guard case let .nextLeader(current)? = settingsPath.last,
              current.nextLeaders.count + 1 == draft.nextLeaders.count else { return }
        settingsPath.append(Self.withdrawRoute(draft))
    }

    /// 그사이 구성원이 바뀌었다(409). 설정 위의 탈퇴 화면을 지우고 처음부터 쌓는다(AC-26).
    func restartWithdraw(_ plan: WithdrawalPlan) {
        closeWithdraw()
        startWithdraw(plan)
    }

    /// 탈퇴 확인의 `그만두기`. 설정으로 돌아간다(AC-24).
    func closeWithdraw() {
        guard let index = settingsPath.firstIndex(of: .settings) else { return }
        settingsPath = Array(settingsPath.prefix(through: index))
    }

    func popSettings() {
        guard !settingsPath.isEmpty else { return }
        settingsPath.removeLast()
    }

    /// 로그아웃하거나 탈퇴했다. 세션 세대 값을 올려 그 전 요청의 결과를 버리고 로그인 화면으로 간다(AC-14, AC-15, AC-25).
    func signOut(toast: String?) {
        session.advance()
        familyTabPath = []
        launchFamilyTabRoute = []
        removalNotices = []
        go(to: .login)
        pendingToast = toast
    }

    /// 만들 때의 세션에서만 실행하는 콜백. 로그아웃 뒤에 늦게 온 가족 요청의 결과를 버린다(AC-15).
    func scoped<Value>(_ action: @escaping @MainActor (Value) -> Void) -> @MainActor (Value) -> Void {
        let generation = session.value
        return { [weak self] value in
            guard let self, session.value == generation else { return }
            action(value)
        }
    }

    func scoped(_ action: @escaping @MainActor () -> Void) -> @MainActor () -> Void {
        let run = scoped { (_: Void) in action() }
        return { run(()) }
    }

    func scoped<First, Second>(
        _ action: @escaping @MainActor (First, Second) -> Void
    ) -> @MainActor (First, Second) -> Void {
        let run = scoped { (pair: (First, Second)) in action(pair.0, pair.1) }
        return { run(($0, $1)) }
    }

    /// 설정 경로는 지금 단계의 스택에 쌓는다. 탭 화면은 가족 탭, 가족 시작은 가족 흐름이다.
    private var settingsPath: [SettingsRoute] {
        get {
            switch phase {
            case .main: familyTabPath.compactMap(\.settingsRoute)
            default: familyPath.compactMap(\.settingsRoute)
            }
        }
        set {
            switch phase {
            case .main:
                familyTabPath = familyTabPath.filter { $0.settingsRoute == nil } + newValue.map(FamilyTabRoute.settings)
            default:
                familyPath = familyPath.filter { $0.settingsRoute == nil } + newValue.map(FamilyRoute.settings)
            }
        }
    }

    private static func withdrawRoute(_ draft: WithdrawDraft) -> SettingsRoute {
        draft.pendingChoice == nil ? .withdraw(draft) : .nextLeader(draft)
    }

    func consumeToast() -> String? {
        defer { pendingToast = nil }
        return pendingToast
    }

    private func resetFamilyFlow() {
        familyPath = []
        familyCover = nil
        petSetupFamily = nil
        pendingJoinRejection = nil
        showsFamilySwitch = false
        requestedMedicationId = nil
    }
}

private extension FamilyTabRoute {
    var settingsRoute: SettingsRoute? {
        if case let .settings(route) = self {
            route
        } else {
            nil
        }
    }
}

private extension FamilyRoute {
    var settingsRoute: SettingsRoute? {
        if case let .settings(route) = self {
            route
        } else {
            nil
        }
    }
}
