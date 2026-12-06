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
    /// 디버그 시작 화면이 가족에 들어가며 가족 탭에 쌓을 화면
    @ObservationIgnored private var launchFamilyTabRoute: FamilyTabRoute?

    init(phase: AppPhase = .splash, onboardingPath: [OnboardingRoute] = [], signupDraft: SignupDraft? = nil) {
        self.phase = phase
        self.onboardingPath = onboardingPath
        self.signupDraft = signupDraft
    }

    /// 디버그 시작 화면(`-YakScreen`)으로 연다. 없으면 스플래시다.
    convenience init(start screen: LaunchOptions.Screen?) {
        let draft = SignupDraft(provider: .kakao, providerToken: "PLACEHOLDER_KAKAO_TOKEN")
        switch screen {
        case nil, .splash: self.init()
        case .login: self.init(phase: .onboarding)
        case .terms: self.init(phase: .onboarding, onboardingPath: [.terms], signupDraft: draft)
        case .signupProfile: self.init(phase: .onboarding, onboardingPath: [.terms, .signupProfile], signupDraft: draft)
        case .familyStart: self.init(phase: .familyStart)
        case .familyName:
            self.init(phase: .familyStart)
            familyPath = [.familyName]
        case .petRegister:
            self.init(phase: .familyStart)
            petSetupFamily = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
        case .joinCode:
            self.init(phase: .familyStart)
            familyPath = [.joinCode]
        case .joinConfirm:
            // B5 시안의 값(콩이네, KG4A2P). 참여하면 목의 본가에 참여한다.
            self.init(phase: .familyStart)
            let check = InviteCheck(familyId: MockData.ID.parents, familyName: "콩이네", joined: false)
            familyPath = [.joinCode, .joinConfirm(check, code: MockData.Code.parents)]
        case .kicked: self.init()
        case .familySwitch:
            self.init(phase: .main)
            showsFamilySwitch = true
        case .family, .familyNew, .memberMenu:
            // 목을 준비(스플래시)한 뒤 가족 탭으로 간다.
            self.init()
        case .blocked:
            self.init()
            launchFamilyTabRoute = .blocked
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
            familyTabPath = launchFamilyTabRoute.map { [$0] } ?? []
            launchFamilyTabRoute = nil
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

    // MARK: - 가족 탭 (#33)

    func showBlocked() {
        familyTabPath.append(.blocked)
    }

    func showPetRegister() {
        familyTabPath.append(.petRegister)
    }

    func popFamilyTab() {
        guard !familyTabPath.isEmpty else { return }
        familyTabPath.removeLast()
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
    }
}
