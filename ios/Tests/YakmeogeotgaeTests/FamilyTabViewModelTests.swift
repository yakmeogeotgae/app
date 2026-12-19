import Foundation
import os
import Testing
import YakCore
@testable import Yakmeogeotgae

private typealias ID = MockData.ID
private let start = MockData.designTime

/// 테스트가 옮기는 시계.
private final class MovingClock: AppClock {
    private let current = OSAllocatedUnfairLock(initialState: start)

    var now: Date {
        current.withLock { $0 }
    }

    func set(_ date: Date) {
        current.withLock { $0 = date }
    }
}

/// 남은 시간 글자가 바뀔 때까지 메인 액터를 양보한다.
@MainActor
private func settle() async {
    for _ in 0 ..< 30 {
        await Task.yield()
    }
}

// MARK: - App-5-Family 가족 탭

@MainActor
struct FamilyTabViewModelTests {
    private let clock = MovingClock()
    private let gate = Gate()

    private func makeViewModel(
        api: MockApiClient,
        copied: OSAllocatedUnfairLock<[String]> = .init(initialState: []),
        shared: OSAllocatedUnfairLock<[String]> = .init(initialState: []),
        expiries: OSAllocatedUnfairLock<[Date]> = .init(initialState: [])
    ) -> FamilyViewModel {
        FamilyViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore()),
            clock: clock,
            waitUntil: { [gate] _ in try await gate.wait() },
            copy: { text, expiresAt in
                copied.withLock { $0.append(text) }
                expiries.withLock { $0.append(expiresAt) }
            },
            share: { text in shared.withLock { $0.append(text) } }
        )
    }

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: clock, currentMemberId: member)
    }

    // MARK: 불러오기와 줄

    @Test("가족장이 열면 구성원 4명의 줄에 (나)와 ⋯가 붙고 반려동물 줄에 종류와 약 수가 있다 [#33 AC-11·AC-12·AC-17]")
    func leaderRows() async {
        let viewModel = makeViewModel(api: api())

        await viewModel.load()

        #expect(viewModel.loadState == .loaded)
        #expect(viewModel.membersTitle == "구성원 4명")
        #expect(viewModel.memberItems.map(\.title) == ["태풍 (나)", "누나", "엄마", "아빠"])
        #expect(viewModel.memberItems.map(\.showsMenu) == [false, true, true, true])
        #expect(viewModel.petItems.map(\.subtitle) == ["강아지 · 약 3개", "고양이 · 약 2개"])
        #expect(viewModel.starredCountText == "1마리")
        #expect(viewModel.bannedCountText == "1명 · 가족장에게만 보여요")
    }

    @Test("가족장이 아니면 가족장 이름의 배너가 있고 ⋯가 없고 메뉴가 열리지 않는다 [#33 AC-10, FAM-9]")
    func memberView() async {
        let viewModel = makeViewModel(api: api(member: ID.mom))

        await viewModel.load()
        viewModel.openMenu(viewModel.memberItems[3].member)

        #expect(viewModel.invite == .memberNote("초대 코드는 가족장 태풍이 만들고 보내 줘요."))
        #expect(viewModel.memberItems.map(\.title) == ["태풍", "누나", "엄마 (나)", "아빠"])
        #expect(viewModel.memberItems.allSatisfy { !$0.showsMenu })
        #expect(viewModel.menuMember == nil)
        #expect(!viewModel.isLeader)
    }

    @Test("불러오지 못하면 전체 화면 오류이고, 다시 불러오면 보인다 [#33 AC-23]")
    func loadFailure() async {
        let api = api()
        await api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(api: api)

        #expect(await viewModel.load() == false)
        #expect(viewModel.loadState == .failed)

        await api.simulateFailure(nil)
        #expect(await viewModel.load())
        #expect(viewModel.loadState == .loaded)
    }

    // MARK: 초대 코드

    @Test("코드가 18시간 남으면 시와 분이고, 1시간 아래가 되면 분만 warn이며, 만료되면 만료 문구의 만들기 카드다 [#33 AC-2·AC-3·AC-4]")
    func countdown() async {
        let viewModel = makeViewModel(api: api())

        await viewModel.load()
        await settle()
        #expect(viewModel.invite == .code("K7Q2MX", remaining: "18시간 0분 남았어요", urgent: false))

        clock.set(start.addingTimeInterval(18 * 3600 - 3540))
        gate.open()
        await settle()
        #expect(viewModel.invite == .code("K7Q2MX", remaining: "59분 남았어요", urgent: true))

        clock.set(start.addingTimeInterval(18 * 3600))
        gate.open()
        await settle()
        #expect(viewModel.invite == .empty(expired: true))
    }

    @Test("코드가 없으면 만들기 카드이고, 만들면 새 코드가 24시간 남는다. 두 번 눌러도 요청은 하나다 [#33 AC-5·AC-6]")
    func createInvite() async throws {
        let api = api()
        await api.simulateFreshFamily()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        #expect(viewModel.invite == .empty(expired: false))

        viewModel.createInvite()
        let first = viewModel.actionTask
        viewModel.createInvite()
        #expect(viewModel.actionTask == first)
        await first?.value
        await settle()

        guard case let .code(code, remaining, _) = viewModel.invite else {
            Issue.record("코드 카드가 아니다: \(viewModel.invite)")
            return
        }
        #expect(remaining == "24시간 0분 남았어요")
        #expect(try await api.invite(familyId: ID.family)?.code == code)
    }

    @Test("새 코드 만들기는 지금 코드를 담은 다이얼로그로 묻고, 그만두면 그대로, 확인하면 새 코드다 [#33 AC-9, FAM-12]")
    func newCode() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()
        await settle()

        viewModel.requestNewCode()
        #expect(viewModel.dialog == .newCode("K7Q2MX"))
        viewModel.dismissDialog()
        #expect(viewModel.dialog == nil)

        viewModel.requestNewCode()
        viewModel.confirmDialog()
        await viewModel.actionTask?.value
        await settle()
        guard case let .code(code, _, _) = viewModel.invite else {
            Issue.record("코드 카드가 아니다")
            return
        }
        #expect(code != "K7Q2MX")
    }

    @Test("복사한 초대 코드는 코드의 만료 시각까지만 클립보드에 남는다 [#163]")
    func copyExpires() async throws {
        let expiries = OSAllocatedUnfairLock<[Date]>(initialState: [])
        let mock = api()
        let viewModel = makeViewModel(api: mock, expiries: expiries)
        await viewModel.load()
        await settle()

        viewModel.copyCode()

        let invite = try #require(try await mock.invite(familyId: ID.family))
        #expect(expiries.withLock { $0 } == [invite.expiresAt])
    }

    @Test("복사는 코드를 넣고 토스트를 띄우고, 카카오톡으로 보내기는 초대 메시지를 공유한다 [#33 AC-7·AC-8]")
    func copyAndShare() async {
        let copied = OSAllocatedUnfairLock<[String]>(initialState: [])
        let shared = OSAllocatedUnfairLock<[String]>(initialState: [])
        let viewModel = makeViewModel(api: api(), copied: copied, shared: shared)
        await viewModel.load()
        await settle()

        viewModel.copyCode()
        viewModel.shareCode()

        #expect(copied.withLock { $0 } == ["K7Q2MX"])
        #expect(viewModel.consumeToast()?.message == "초대 코드를 복사했어요")
        #expect(shared.withLock { $0 } == ["태풍이 약먹었개 콩이네에 초대했어요. 초대 코드 K7Q2MX · 24시간 동안 쓸 수 있어요"])
    }

    @Test("코드 만들기가 5xx로 실패하면 다시 시도 토스트이고 다시 시도하면 만든다 [#33 AC-16]")
    func createInviteFailure() async {
        let api = api()
        await api.simulateFreshFamily()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        await api.simulateFailure(ApiError.server)

        viewModel.createInvite()
        await viewModel.actionTask?.value
        let toast = viewModel.consumeToast()
        #expect(toast?.message == "인터넷 연결을 확인해 주세요")
        #expect(toast?.retry == true)

        await api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        await settle()
        #expect(viewModel.invite != .empty(expired: false))
    }

    // MARK: 내보내기

    @Test("⋯는 메뉴를 열고, 내보내기는 시트를 닫고 다이얼로그로 묻는다 [#33 AC-12·AC-14]")
    func kickDialog() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()
        let dad = viewModel.memberItems[3].member

        viewModel.openMenu(dad)
        #expect(viewModel.menuMember == dad)
        viewModel.requestKick()

        #expect(viewModel.menuMember == nil)
        #expect(viewModel.dialog == .kick(dad))
    }

    @Test("가족장은 자기 메뉴를 열 수 없다 [#33 AC-12, FAM-14]")
    func cannotOpenOwnMenu() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()

        viewModel.openMenu(viewModel.memberItems[0].member)

        #expect(viewModel.menuMember == nil)
    }

    @Test("내보내면 줄이 바로 사라지고 내보낸 수가 늘며 토스트가 뜬다 [#33 AC-15, FAM-14]")
    func kick() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()
        viewModel.openMenu(viewModel.memberItems[3].member)
        viewModel.requestKick()

        viewModel.confirmDialog()
        #expect(viewModel.memberItems.map(\.title) == ["태풍 (나)", "누나", "엄마"])
        #expect(viewModel.bannedCountText == "2명 · 가족장에게만 보여요")
        await viewModel.actionTask?.value

        #expect(viewModel.consumeToast()?.message == "아빠를 내보냈어요")
        #expect(viewModel.memberItems.count == 3)
    }

    @Test("내보내기가 5xx로 실패하면 줄을 되돌리고 다시 시도 토스트다. 다시 시도하면 내보낸다 [#33 AC-16]")
    func kickFailureRestores() async {
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        await api.simulateFailure(ApiError.server)
        viewModel.openMenu(viewModel.memberItems[3].member)
        viewModel.requestKick()

        viewModel.confirmDialog()
        await viewModel.actionTask?.value

        #expect(viewModel.memberItems.map(\.title) == ["태풍 (나)", "누나", "엄마", "아빠"])
        #expect(viewModel.bannedCountText == "1명 · 가족장에게만 보여요")
        #expect(viewModel.consumeToast()?.retry == true)

        await api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        #expect(viewModel.memberItems.count == 3)
    }

    @Test("내보낼 사람이 이미 없으면(404) 토스트 없이 다시 불러온다 [#33 AC-16]")
    func kickNotFoundReloads() async throws {
        // lint-vm: covers AppError.notFound
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        try await api.removeMember(familyId: ID.family, memberId: ID.dad)
        viewModel.openMenu(viewModel.memberItems[3].member)
        viewModel.requestKick()

        viewModel.confirmDialog()
        await viewModel.actionTask?.value

        #expect(viewModel.consumeToast() == nil)
        #expect(viewModel.memberItems.count == 3)
        #expect(viewModel.bannedCountText == "2명 · 가족장에게만 보여요")
    }

    @Test("메뉴를 열면 이름, 참여한 날, 가족 이름이 든 내보내기 글자가 있다 [#33 AC-13]")
    func menuItem() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()

        viewModel.openMenu(viewModel.memberItems[3].member)

        #expect(viewModel.menuItem?.name == "아빠")
        #expect(viewModel.menuItem?.joined == "11월 20일에 참여했어요")
        #expect(viewModel.menuItem?.kickTitle == "콩이네에서 내보내기")
    }

    @Test("가족장이 아니게 된 뒤 내보내면(403) 줄을 되돌리고 가족장 토스트 뒤 다시 불러와 ⋯가 사라진다 [#33 AC-16, FAM-9]")
    func kickForbidden() async {
        // lint-vm: covers AppError.forbidden
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        await api.switchMember(to: ID.mom)
        viewModel.openMenu(viewModel.memberItems[3].member)
        viewModel.requestKick()

        viewModel.confirmDialog()
        await viewModel.actionTask?.value

        let toast = viewModel.consumeToast()
        #expect(toast?.message == "가족장만 할 수 있어요")
        #expect(toast?.retry == false)
        #expect(!viewModel.isLeader)
        #expect(viewModel.memberItems.count == 4)
        #expect(viewModel.memberItems.allSatisfy { !$0.showsMenu })
    }

    @Test("내보내는 중에는 다른 사람을 내보내지 않는다 [#33 AC-15·AC-16]")
    func kickWhileKicking() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()
        viewModel.openMenu(viewModel.memberItems[3].member)
        viewModel.requestKick()
        viewModel.confirmDialog()
        let first = viewModel.actionTask

        viewModel.openMenu(viewModel.memberItems[2].member)
        viewModel.requestKick()
        viewModel.confirmDialog()

        #expect(viewModel.actionTask == first)
        #expect(viewModel.memberItems.map(\.title) == ["태풍 (나)", "누나", "엄마"])
        await first?.value
        #expect(viewModel.memberItems.map(\.title) == ["태풍 (나)", "누나", "엄마"])
    }
}

// MARK: - 가족이 바뀔 때

@MainActor
struct FamilyTabFlowTests {
    private let kongine = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])
    private let parents = Family(id: ID.parents, name: "본가", leaderId: ID.mom, members: [])

    @Test("지금 가족이 바뀌면 가족 탭에 쌓은 화면을 비우고, 같은 가족이면 그대로 둔다 [#33 AC-24]")
    func familyChangeClearsPath() {
        let flow = AppFlow()
        flow.enterFamily(kongine)
        flow.showBlocked()

        flow.enterFamily(kongine)
        #expect(flow.familyTabPath == [.blocked])

        flow.enterFamily(parents)
        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("내보낸 사람 뷰모델은 경로에 있을 때만 있다 [#33 AC-21]")
    func blockedFollowsPath() {
        let repository = FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore())
        let session = FamilyTabSession(
            familyId: ID.family,
            family: FamilyViewModel(
                familyId: ID.family,
                familyName: "콩이네",
                family: repository,
                clock: FixedClock(start),
                waitUntil: { _ in },
                copy: { _, _ in },
                share: { _ in }
            ),
            makeBlocked: { BlockedViewModel(familyId: ID.family, family: repository) }
        )

        session.sync(path: [.blocked])
        let blocked = session.blocked
        session.sync(path: [.blocked])
        #expect(blocked != nil)
        #expect(session.blocked === blocked)

        session.sync(path: [])
        #expect(session.blocked == nil)
    }
}
