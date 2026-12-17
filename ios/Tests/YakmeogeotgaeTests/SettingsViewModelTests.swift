import Foundation
import Testing
import YakCore
@testable import Yakmeogeotgae

private typealias ID = MockData.ID

/// 테스트가 쓰는 계정 저장소와 이 기기의 저장소.
@MainActor
private struct Account {
    let api: MockApiClient
    let tokens = InMemoryTokenStore(tokens: AuthTokens(accessToken: "a", refreshToken: "r"))
    let lastFamily = InMemoryLastFamilyStore(familyId: ID.family)
    let provider: InMemoryLoginProviderStore

    init(member: String = ID.taepung, provider: SocialProvider? = .kakao) {
        api = MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: member)
        self.provider = InMemoryLoginProviderStore(provider: provider)
    }

    var repository: AccountRepository {
        AccountRepository(api: api, tokenStore: tokens, lastFamilyStore: lastFamily, providerStore: provider)
    }
}

// MARK: - G1-Settings

@MainActor
struct SettingsViewModelTests {
    private func makeViewModel(
        _ account: Account,
        links: LegalLinks = LegalLinks(terms: nil, privacy: nil),
        onEditProfile: @escaping @MainActor (Member) -> Void = { _ in },
        onWithdraw: @escaping @MainActor (WithdrawalPlan) -> Void = { _ in },
        onSignedOut: @escaping @MainActor () -> Void = {},
        openURL: @escaping @MainActor (URL) -> Void = { _ in }
    ) -> SettingsViewModel {
        SettingsViewModel(
            account: account.repository,
            appVersion: "1.0.0",
            links: links,
            notificationSettingsURL: URL(string: "app-settings:notifications"),
            openURL: openURL,
            onEditProfile: onEditProfile,
            onWithdraw: onWithdraw,
            onSignedOut: onSignedOut
        )
    }

    private func logoutStarted(_ account: Account, onSignedOut: @escaping @MainActor () -> Void) -> SettingsViewModel {
        let viewModel = makeViewModel(account, onSignedOut: onSignedOut)
        viewModel.requestLogout()
        viewModel.confirmLogout()
        return viewModel
    }

    @Test("설정은 내 닉네임과 아이콘, 앱 버전, 카카오로 로그인했어요를 보인다 [#34 AC-2, MEM-17]")
    func loaded() async {
        let viewModel = makeViewModel(Account())

        await viewModel.load()

        #expect(viewModel.loadState == .loaded)
        #expect(viewModel.member?.nickname == "태풍")
        #expect(viewModel.member?.icon == "cloud")
        #expect(viewModel.appVersion == "1.0.0")
        #expect(viewModel.providerText == "카카오로 로그인했어요")
    }

    @Test("Apple로 로그인한 기기는 Apple로 로그인했어요다 [#34 AC-2]")
    func appleProvider() async {
        let viewModel = makeViewModel(Account(provider: .apple))

        await viewModel.load()

        #expect(viewModel.providerText == "Apple로 로그인했어요")
    }

    @Test("로그인 수단을 모르면 보조 글이 없다 [#34 AC-3]")
    func unknownProvider() async {
        let viewModel = makeViewModel(Account(provider: nil))

        await viewModel.load()

        #expect(viewModel.providerText == nil)
    }

    @Test("알림 줄은 휴대폰 알림 설정을, 약관 줄은 약관 주소를 연다 [#34 AC-4·AC-5]")
    func links() throws {
        let terms = try #require(URL(string: "https://example.com/terms"))
        var opened: [URL] = []
        let viewModel = makeViewModel(
            Account(),
            links: LegalLinks(terms: terms, privacy: nil),
            openURL: { opened.append($0) }
        )

        viewModel.openNotificationSettings()
        viewModel.openTerms()
        viewModel.openPrivacy()

        #expect(opened == [URL(string: "app-settings:notifications"), terms], "임시 주소인 개인정보 처리방침은 열지 않는다")
    }

    @Test("약관 주소가 임시 값이면 아무것도 열지 않는다 [#34 AC-5]")
    func placeholderLinks() {
        var opened: [URL] = []
        let links = LegalLinks(infoDictionary: [
            "YakTermsURL": "PLACEHOLDER_TERMS",
            "YakPrivacyURL": "PLACEHOLDER_PRIVACY",
        ])
        let viewModel = makeViewModel(Account(), links: links, openURL: { opened.append($0) })

        viewModel.openTerms()
        viewModel.openPrivacy()

        #expect(opened.isEmpty)
    }

    @Test("불러오기 오류에서 다시 시도하면 다시 불러온다 [#34 AC-6]")
    func retryLoad() async {
        let account = Account()
        await account.api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(account)
        await viewModel.load()
        #expect(viewModel.loadState == .failed)

        await account.api.simulateFailure(nil)
        viewModel.retryLoad()
        await viewModel.reloadTask?.value

        #expect(viewModel.loadState == .loaded)
        #expect(viewModel.member?.nickname == "태풍")
    }

    @Test("내 정보를 불러오지 못하면 전체 화면 오류다 [#34 AC-6]")
    func loadFailed() async {
        let account = Account()
        await account.api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(account)

        await viewModel.load()

        #expect(viewModel.loadState == .failed)
    }

    @Test("프로필 카드를 누르면 지금 회원으로 내 프로필을 연다 [#34 AC-7]")
    func editProfile() async {
        var opened: Member?
        let viewModel = makeViewModel(Account(), onEditProfile: { opened = $0 })
        await viewModel.load()

        viewModel.editProfile()

        #expect(opened?.nickname == "태풍")
    }

    @Test("로그아웃은 다이얼로그로 묻고 그만두기는 그대로 둔다 [#34 AC-13, MEM-5]")
    func logoutDialog() async {
        let account = Account()
        var signedOut = false
        let viewModel = makeViewModel(account, onSignedOut: { signedOut = true })

        viewModel.requestLogout()
        #expect(viewModel.showsLogoutDialog)
        viewModel.dismissLogout()

        #expect(!viewModel.showsLogoutDialog)
        #expect(!signedOut)
        #expect(await account.tokens.load() != nil)
    }

    @Test("로그아웃 중 설정 화면이 사라져도 이 기기의 값은 끝까지 지운다 [#34 AC-14]")
    func logoutOutlivesScreen() async {
        let account = Account()
        var signedOut = false
        var viewModel: SettingsViewModel? = logoutStarted(account, onSignedOut: { signedOut = true })
        let task = viewModel?.actionTask

        viewModel = nil
        await task?.value

        #expect(signedOut, "화면이 사라져도 로그인 화면으로 간다")
        #expect(await account.tokens.load() == nil)
        #expect(await account.lastFamily.load() == nil)
    }

    @Test("탈퇴 준비 중에 로그아웃하면 탈퇴 화면으로 가지 않고, 화면이 사라져도 로그아웃은 취소되지 않는다 [#137]")
    func logoutDuringWithdrawPreparation() async {
        var count = 0
        let account = Account()
        let viewModel = makeViewModel(account, onWithdraw: { _ in count += 1 })
        viewModel.startWithdraw()
        let preparation = viewModel.actionTask

        viewModel.confirmLogout()
        viewModel.cancel()

        #expect(viewModel.actionTask?.isCancelled == false)
        await preparation?.value
        await viewModel.actionTask?.value
        #expect(count == 0)
        #expect(await account.tokens.load() == nil)
    }

    @Test("로그아웃을 확인하면 이 기기의 값을 지우고 로그인 화면으로 간다 [#34 AC-14, MEM-5]")
    func logout() async {
        let account = Account()
        var signedOut = false
        let viewModel = makeViewModel(account, onSignedOut: { signedOut = true })

        viewModel.requestLogout()
        viewModel.confirmLogout()
        #expect(signedOut, "기기 값 지우기와 서버 응답을 기다리지 않고 먼저 세션을 끝낸다 [AC-15]")
        await viewModel.actionTask?.value

        #expect(await account.tokens.load() == nil)
        #expect(await account.lastFamily.load() == nil)
        #expect(await account.provider.load() == nil)
    }

    @Test("가족장이 탈퇴하기를 누르면 콩이네의 다음 가족장 고르기로 간다 [#34 AC-16, FAM-22]")
    func withdrawAsLeader() async {
        var plan: WithdrawalPlan?
        let viewModel = makeViewModel(Account(), onWithdraw: { plan = $0 })

        viewModel.startWithdraw()
        await viewModel.actionTask?.value

        #expect(plan?.choices.map(\.family.name) == ["콩이네"])
    }

    @Test("가족장이 아니면 고를 가족 없이 탈퇴 확인으로 간다 [#34 AC-17]")
    func withdrawAsMember() async {
        var plan: WithdrawalPlan?
        let viewModel = makeViewModel(Account(member: ID.sister), onWithdraw: { plan = $0 })

        viewModel.startWithdraw()
        await viewModel.actionTask?.value

        #expect(plan?.choices == [])
    }

    @Test("탈퇴 준비가 실패하면 관리 실패 토스트이고 다시 시도하면 다시 불러온다 [#34 AC-18]")
    func withdrawPreparationFails() async {
        let account = Account()
        await account.api.simulateFailure(URLError(.notConnectedToInternet))
        var plan: WithdrawalPlan?
        let viewModel = makeViewModel(account, onWithdraw: { plan = $0 })

        viewModel.startWithdraw()
        await viewModel.actionTask?.value
        let toast = viewModel.consumeToast()
        #expect(toast?.message == "인터넷 연결을 확인해 주세요")
        #expect(toast?.retry == true)

        await account.api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        #expect(plan != nil)
    }

    @Test("탈퇴 준비 중에 다시 눌러도 한 번만 간다 [#34 AC-18]")
    func withdrawOnce() async {
        var count = 0
        let viewModel = makeViewModel(Account(), onWithdraw: { _ in count += 1 })

        viewModel.startWithdraw()
        viewModel.startWithdraw()
        await viewModel.actionTask?.value

        #expect(count == 1)
    }
}

// MARK: - G4-MyProfile

@MainActor
struct MyProfileViewModelTests {
    private let taepung = Member(id: ID.taepung, nickname: "태풍", icon: "cloud")

    private func makeViewModel(
        _ account: Account,
        onSaved: @escaping @MainActor (Member) -> Void = { _ in }
    ) -> MyProfileViewModel {
        MyProfileViewModel(member: taepung, account: account.repository, errorDelay: {}, onSaved: onSaved)
    }

    @Test("지금 아이콘과 닉네임으로 열고 저장은 꺼져 있다 [#34 AC-7·AC-10]")
    func initial() {
        let viewModel = makeViewModel(Account())

        #expect(viewModel.selectedIcon == "cloud")
        #expect(viewModel.nickname == "태풍")
        #expect(viewModel.count == 2)
        #expect(!viewModel.canSave)
    }

    @Test("다른 아이콘을 고르면 저장이 켜진다 [#34 AC-8, MEM-11]")
    func chooseIcon() {
        let viewModel = makeViewModel(Account())

        viewModel.selectedIcon = "star"

        #expect(viewModel.canSave)
    }

    @Test("정리한 닉네임이 지금과 같으면 저장이 꺼져 있다 [#34 AC-10, MEM-7]")
    func sameAfterNormalize() {
        let viewModel = makeViewModel(Account())

        viewModel.nickname = "  태풍 "

        #expect(!viewModel.canSave)
    }

    @Test(
        "닉네임이 규칙 밖이면 오류 문구가 보이고 저장이 꺼진다 [#34 AC-9, MEM-7, MEM-8]",
        arguments: [
            ("   ", "닉네임을 1자 이상 적어 주세요"),
            (String(repeating: "가", count: 31), "30자까지 쓸 수 있어요"),
            ("누나!", "한글, 영문, 숫자, 띄어쓰기만 쓸 수 있어요"),
        ]
    )
    func invalidNickname(nickname: String, message: String) async {
        let viewModel = makeViewModel(Account())

        viewModel.nickname = nickname
        await viewModel.validationTask?.value

        #expect(viewModel.errorMessage == message)
        #expect(!viewModel.canSave)
    }

    @Test("30자 닉네임은 오류 없이 저장이 켜진다 [#34 AC-9, MEM-7 경계]")
    func thirtyCharacters() async {
        let viewModel = makeViewModel(Account())

        viewModel.nickname = String(repeating: "가", count: 30)
        await viewModel.validationTask?.value

        #expect(viewModel.errorMessage == nil)
        #expect(viewModel.canSave)
    }

    @Test("저장하면 정리한 닉네임과 아이콘을 보내고 바뀐 회원으로 돌아간다 [#34 AC-11, MEM-10]")
    func save() async throws {
        let account = Account()
        var saved: Member?
        let viewModel = makeViewModel(account, onSaved: { saved = $0 })

        viewModel.nickname = " 콩이  형 "
        viewModel.selectedIcon = "moon"
        viewModel.save()
        viewModel.save()
        await viewModel.saveTask?.value

        #expect(saved == Member(id: ID.taepung, nickname: "콩이 형", icon: "moon"))
        #expect(try await account.api.me() == saved)
        #expect(await account.api.updateProfileCount == 1, "두 번 눌러도 요청은 하나다 [AC-11]")
    }

    @Test("저장이 실패하면 저장 실패 다이얼로그이고 적은 값은 그대로다. 다시 시도하면 저장한다 [#34 AC-12]")
    func saveFails() async {
        let account = Account()
        await account.api.simulateFailure(URLError(.notConnectedToInternet))
        var saved: Member?
        let viewModel = makeViewModel(account, onSaved: { saved = $0 })

        viewModel.nickname = "콩이 형"
        viewModel.save()
        await viewModel.saveTask?.value
        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.nickname == "콩이 형")
        #expect(saved == nil)

        await account.api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.saveTask?.value
        #expect(!viewModel.showsSaveFailure)
        #expect(saved?.nickname == "콩이 형")
    }

    @Test("다시 시도는 실패한 뒤 칸을 고쳐도 실패한 닉네임과 아이콘을 보낸다 [#68]")
    func retrySendsFailedValues() async {
        let account = Account()
        await account.api.simulateFailure(URLError(.notConnectedToInternet))
        var saved: Member?
        let viewModel = makeViewModel(account, onSaved: { saved = $0 })
        viewModel.nickname = "콩이 형"
        viewModel.selectedIcon = "moon"
        viewModel.save()
        await viewModel.saveTask?.value

        viewModel.nickname = "누나!"
        viewModel.selectedIcon = "star"
        await account.api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.saveTask?.value

        #expect(saved == Member(id: ID.taepung, nickname: "콩이 형", icon: "moon"))
    }
}

// MARK: - G5-NextLeader, G6-Withdraw

@MainActor
struct WithdrawViewModelTests {
    private func plan(_ account: Account) async throws -> WithdrawalPlan {
        try await account.repository.withdrawalPlan()
    }

    @Test("첫 구성원 누나가 골라져 있고 버튼은 누나에게 맡기고 계속하기다 [#34 AC-19, FAM-22, G5]")
    func nextLeaderInitial() async throws {
        let account = Account()
        let viewModel = try await NextLeaderViewModel(draft: WithdrawDraft(plan: plan(account)), onContinue: { _ in })

        #expect(viewModel.familyName == "콩이네")
        #expect(viewModel.candidates.map(\.nickname) == ["누나", "엄마", "아빠"])
        #expect(viewModel.selectedId == ID.sister)
        #expect(viewModel.buttonTitle == "누나에게 맡기고 계속하기")
    }

    @Test("엄마를 고르면 버튼이 엄마에게 맡기고 계속하기이고 계속하면 엄마를 담는다 [#34 AC-20·AC-21]")
    func chooseAndContinue() async throws {
        let account = Account()
        var next: WithdrawDraft?
        let viewModel = try await NextLeaderViewModel(
            draft: WithdrawDraft(plan: plan(account)),
            onContinue: { next = $0 }
        )

        viewModel.selectedId = ID.mom
        #expect(viewModel.buttonTitle == "엄마에게 맡기고 계속하기")
        viewModel.continueTapped()

        #expect(next?.nextLeaders == [NextLeader(familyId: ID.family, memberId: ID.mom)])
        #expect(next?.pendingChoice == nil)
    }

    @Test("가족이 둘이면 첫 가족을 고른 뒤 둘째 가족이 남는다 [#34 AC-21, 10-exceptions 1절]")
    func twoFamilies() {
        let me = Member(id: ID.taepung, nickname: "태풍", icon: "cloud")
        let sister = Member(id: ID.sister, nickname: "누나", icon: "sun")
        let mom = Member(id: ID.mom, nickname: "엄마", icon: "flower")
        let plan = WithdrawalPlan(me: me, families: [
            Family(id: "f1", name: "콩이네", leaderId: me.id, members: [me, sister]),
            Family(id: "f2", name: "본가", leaderId: me.id, members: [me, mom]),
        ])

        let draft = WithdrawDraft(plan: plan).choosing(ID.sister)

        #expect(draft.pendingChoice?.family.name == "본가")
        #expect(draft.choosing(ID.mom).pendingChoice == nil)
    }

    private func makeWithdraw(
        _ account: Account,
        draft: WithdrawDraft,
        onWithdrawn: @escaping @MainActor (Bool) -> Void = { _ in },
        onRestart: @escaping @MainActor (WithdrawalPlan) -> Void = { _ in }
    ) -> WithdrawViewModel {
        WithdrawViewModel(
            draft: draft,
            account: account.repository,
            apple: MockAppleAuthorizer(),
            onWithdrawn: onWithdrawn,
            onRestart: onRestart
        )
    }

    @Test("확인을 체크하기 전에는 탈퇴하기가 꺼져 있다 [#34 AC-23]")
    func needsConfirmation() async throws {
        let account = Account(member: ID.sister)
        let viewModel = try await makeWithdraw(account, draft: WithdrawDraft(plan: plan(account)))

        #expect(!viewModel.canWithdraw)
        viewModel.confirmed = true
        #expect(viewModel.canWithdraw)
    }

    @Test("체크하지 않고 탈퇴하기를 불러도 요청하지 않는다 [#34 AC-23]")
    func withdrawWithoutConfirmation() async throws {
        let account = Account(member: ID.sister)
        let viewModel = try await makeWithdraw(account, draft: WithdrawDraft(plan: plan(account)))

        viewModel.withdraw()
        await viewModel.actionTask?.value

        #expect(try await account.api.me().id == ID.sister)
    }

    @Test("탈퇴하면 고른 다음 가족장을 담아 요청하고 토스트와 함께 로그인으로 간다 [#34 AC-25, FAM-22, MEM-14]")
    func withdraw() async throws {
        let account = Account()
        var withdrawnWithToast: Bool?
        let draft = try await WithdrawDraft(plan: plan(account)).choosing(ID.dad)
        let viewModel = makeWithdraw(account, draft: draft, onWithdrawn: { withdrawnWithToast = $0 })

        viewModel.confirmed = true
        viewModel.withdraw()
        viewModel.withdraw()
        await viewModel.actionTask?.value

        #expect(withdrawnWithToast == true)
        #expect(await account.tokens.load() == nil)
        await account.api.switchMember(to: ID.dad)
        #expect(try await account.api.families().first { $0.id == ID.family }?.leaderId == ID.dad)
    }

    @Test("탈퇴가 오프라인으로 실패하면 관리 실패 토스트이고 다시 시도하면 같은 요청을 보낸다 [#34 AC-26]")
    func withdrawOffline() async throws {
        let account = Account(member: ID.sister)
        var withdrawn = false
        let viewModel = try await makeWithdraw(
            account,
            draft: WithdrawDraft(plan: plan(account)),
            onWithdrawn: { _ in withdrawn = true }
        )
        await account.api.simulateFailure(URLError(.notConnectedToInternet))

        viewModel.confirmed = true
        viewModel.withdraw()
        await viewModel.actionTask?.value
        let toast = viewModel.consumeToast()
        #expect(toast?.message == "인터넷 연결을 확인해 주세요")
        #expect(toast?.retry == true)
        #expect(!withdrawn)

        await account.api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        #expect(withdrawn)
    }

    @Test("그사이 구성원이 생겨 409면 가족 정보를 다시 불러와 처음부터 고른다 [#34 AC-26, 백엔드 spec 65 AC-5]")
    func withdrawNeedsNextLeader() async {
        let account = Account()
        var restarted: WithdrawalPlan?
        // 고르지 않은 채 확인 화면에 온 것과 같다(그사이 가족장이 필요한 가족이 생김).
        let viewModel = makeWithdraw(account, draft: WithdrawDraft(plan: WithdrawalPlan(choices: [])), onRestart: {
            restarted = $0
        })

        viewModel.confirmed = true
        viewModel.withdraw()
        await viewModel.actionTask?.value

        #expect(restarted?.choices.map(\.family.id) == [ID.family])
        #expect(await account.tokens.load() != nil)
    }

    @Test("이미 탈퇴한 회원이면(404) 토스트 없이 로그인으로 간다 [#34 AC-26]")
    func alreadyWithdrawn() async throws {
        let account = Account(member: ID.sister)
        var withdrawnWithToast: Bool?
        let viewModel = try await makeWithdraw(
            account,
            draft: WithdrawDraft(plan: plan(account)),
            onWithdrawn: { withdrawnWithToast = $0 }
        )
        try await account.api.withdraw(nextLeaders: [])

        viewModel.confirmed = true
        viewModel.withdraw()
        await viewModel.actionTask?.value

        #expect(withdrawnWithToast == false)
    }
}

// MARK: - AppFlow 설정 경로

@MainActor
struct SettingsFlowTests {
    private let kongine = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])
    private let taepung = Member(id: ID.taepung, nickname: "태풍", icon: "cloud")

    @Test("가족 탭의 톱니바퀴는 가족 탭 위에, 가족 시작의 톱니바퀴는 가족 시작 위에 설정을 쌓는다 [#34 AC-1]")
    func openSettings() {
        let main = AppFlow()
        main.enterFamily(kongine)
        main.openSettings()
        #expect(main.familyTabPath == [.settings(.settings)])
        main.popSettings()
        #expect(main.familyTabPath.isEmpty)

        let start = AppFlow(phase: .familyStart)
        start.openSettings()
        #expect(start.familyPath == [.settings(.settings)])
    }

    @Test("고를 가족이 있으면 G5, 없으면 G6을 쌓고 G5에서 계속하면 G6이다 [#34 AC-16·AC-17·AC-21]")
    func withdrawRoutes() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.openSettings()
        let sister = Member(id: ID.sister, nickname: "누나", icon: "sun")
        let plan = WithdrawalPlan(choices: [LeaderChoice(family: kongine, candidates: [sister])])

        flow.startWithdraw(plan)
        let draft = WithdrawDraft(plan: plan)
        #expect(flow.familyTabPath == [.settings(.settings), .settings(.nextLeader(draft))])
        flow.continueWithdraw(draft.choosing(ID.sister))
        #expect(flow.familyTabPath.last == .settings(.withdraw(draft.choosing(ID.sister))))
        flow.continueWithdraw(draft.choosing(ID.sister))
        #expect(flow.familyTabPath.count == 3, "두 번 눌러도 한 번만 쌓인다")

        let member = AppFlow()
        member.enterFamily(kongine)
        member.openSettings()
        member.startWithdraw(WithdrawalPlan(choices: []))
        #expect(member.familyTabPath.last == .settings(.withdraw(WithdrawDraft(plan: WithdrawalPlan(choices: [])))))
    }

    @Test("그만두기는 설정으로 돌아가고 409는 첫 G5부터 다시 쌓는다 [#34 AC-24·AC-26]")
    func closeAndRestart() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.openSettings()
        flow.startWithdraw(WithdrawalPlan(choices: []))
        flow.closeWithdraw()
        #expect(flow.familyTabPath == [.settings(.settings)])

        let sister = Member(id: ID.sister, nickname: "누나", icon: "sun")
        let plan = WithdrawalPlan(choices: [LeaderChoice(family: kongine, candidates: [sister])])
        flow.startWithdraw(WithdrawalPlan(choices: []))
        flow.restartWithdraw(plan)
        #expect(flow.familyTabPath == [.settings(.settings), .settings(.nextLeader(WithdrawDraft(plan: plan)))])
    }

    @Test("내 프로필을 저장하면 설정으로 돌아간다 [#34 AC-11]")
    func profileRoute() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.openSettings()
        flow.showMyProfile(taepung)
        #expect(flow.familyTabPath.last == .settings(.myProfile(taepung)))
        flow.popSettings()
        #expect(flow.familyTabPath == [.settings(.settings)])
    }

    @Test("로그아웃하면 로그인 화면으로 가고 탈퇴했으면 토스트를 남긴다 [#34 AC-14·AC-25]")
    func signOut() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.openSettings()

        flow.signOut(toast: String(localized: "withdraw_done_toast"))

        #expect(flow.phase == .onboarding)
        #expect(flow.familyTabPath.isEmpty)
        #expect(flow.currentFamily == nil)
        #expect(flow.consumeToast() == "탈퇴했어요. 그동안 함께해 줘서 고마워요")
    }

    @Test("설정 경로의 설명에 닉네임과 가족 이름이 없다 [#34 AC-27]")
    func routeDescriptionsHideNames() {
        let sister = Member(id: ID.sister, nickname: "누나", icon: "sun")
        let draft = WithdrawDraft(plan: WithdrawalPlan(choices: [LeaderChoice(family: kongine, candidates: [sister])]))
        let routes: [SettingsRoute] = [.myProfile(taepung), .nextLeader(draft), .withdraw(draft.choosing(ID.sister))]

        for route in routes {
            for text in [
                String(describing: route),
                String(describing: FamilyTabRoute.settings(route)),
                String(describing: FamilyRoute.settings(route)),
            ] {
                #expect(!text.contains("태풍"))
                #expect(!text.contains("누나"))
                #expect(!text.contains(kongine.name))
            }
        }
    }

    @Test("로그아웃 전에 만든 가족 흐름의 결과 콜백은 늦게 와도 아무것도 열지 않는다 [#34 AC-15]")
    func lateFamilyResults() {
        let flow = AppFlow(phase: .familyStart)
        let results = flow.familyResults()
        let check = InviteCheck(familyId: ID.family, familyName: "콩이네", joined: false)

        flow.signOut(toast: nil)
        results.enter(kongine)
        results.created(kongine)
        results.joined(kongine)
        results.rejected(.banned)
        results.found(check, "KG4A2")
        results.loaded(kongine)

        #expect(flow.phase == .onboarding)
        #expect(flow.currentFamily == nil)
        #expect(flow.petSetupFamily == nil)
        #expect(flow.familyPath.isEmpty)
        #expect(!flow.showsFamilySwitch)
        #expect(flow.consumeJoinRejection() == nil)
    }

    @Test("지금 세션의 가족 흐름 결과는 그대로 화면을 연다 [#34 AC-15]")
    func currentFamilyResults() {
        let flow = AppFlow(phase: .familyStart)

        flow.familyResults().enter(kongine)

        #expect(flow.currentFamily == kongine)
    }

    @Test("로그아웃 전에 만든 콜백은 늦게 와도 가족을 열지 않는다 [#34 AC-15]")
    func lateResultAfterSignOut() {
        let flow = AppFlow(phase: .familyStart)
        let enter = flow.scoped { (family: Family) in flow.familyCreated(family) }

        flow.signOut(toast: nil)
        enter(kongine)

        #expect(flow.phase == .onboarding)
        #expect(flow.petSetupFamily == nil)
    }

    @Test("로그아웃 전에 만든 마지막 가족 저장소는 늦게 와도 쓰지 않는다 [#34 AC-15]")
    func lateLastFamilyWrite() async {
        let base = InMemoryLastFamilyStore()
        let session = SessionCounter()
        let early = SessionScopedLastFamilyStore(base: base, session: session)

        session.advance()
        await early.save(ID.family)
        #expect(await base.load() == nil)

        let fresh = SessionScopedLastFamilyStore(base: base, session: session)
        await fresh.save(ID.family)
        #expect(await base.load() == ID.family)
    }
}
