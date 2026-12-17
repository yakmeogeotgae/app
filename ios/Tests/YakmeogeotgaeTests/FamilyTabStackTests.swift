import Foundation
import Testing
import YakCore
@testable import Yakmeogeotgae

/// 가족 탭의 늦은 응답, 화면 모델 만들기, 완료 콜백(#140).
@MainActor
struct FamilyTabStackTests {
    private typealias ID = MockData.ID

    private let family = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])

    @Test("늦게 온 옛 불러오기는 새 값을 덮지 않는다 [#140]")
    func staleLoad() async throws {
        let mock = MockApiClient(clock: FixedClock(MockData.designTime))
        let api = ControlledApi(mock: mock)
        let viewModel = FamilyViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore()),
            clock: FixedClock(MockData.designTime),
            waitUntil: { _ in throw CancellationError() },
            copy: { _ in },
            share: { _ in }
        )
        let gate = Gate()
        api.holdMembers(gate)
        let old = Task { await viewModel.load() }
        for _ in 0 ..< 30 {
            await Task.yield()
        }
        try await mock.removeMember(familyId: ID.family, memberId: ID.mom)
        await viewModel.load()
        #expect(viewModel.memberItems.count == 3)

        gate.open()
        _ = await old.value

        #expect(viewModel.memberItems.count == 3)
    }

    @Test("화면을 다시 그려도 뷰모델은 한 번만 만든다 [#140]")
    func onceMakesOnce() {
        let once = Once<NSObject>()
        var count = 0
        let make = {
            count += 1
            return NSObject()
        }

        let first = once(make)
        let second = once(make)

        #expect(first === second)
        #expect(count == 1)
    }

    private func dependencies(member: String = ID.taepung) -> AppDependencies {
        AppDependencies(
            api: MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: member),
            tokenStore: InMemoryTokenStore(),
            socialLogin: MockSocialLoginClient(),
            launch: LaunchOptions(arguments: []),
            legalLinks: LegalLinks(infoDictionary: [:]),
            lastFamilyStore: InMemoryLastFamilyStore(),
            providerStore: InMemoryLoginProviderStore(),
            clock: FixedClock(MockData.designTime),
            session: SessionCounter(),
            network: SimulatedNetworkMonitor(base: nil),
            permission: SimulatedNotificationPermission(base: nil),
            alertStore: InMemoryAlertStore(),
            storeURL: nil
        )
    }

    private func enteredFlow() -> AppFlow {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(family)
        return flow
    }

    @Test("반려동물 등록이 끝나면 등록 화면이 닫힌다 [#140]")
    func petRegisterFinished() async {
        let dependencies = dependencies()
        let flow = enteredFlow()
        flow.showPetRegister()
        let viewModel = FamilyTabSession.makePetRegisterViewModel(
            family: family,
            dependencies: dependencies,
            flow: flow
        )
        viewModel.name.text = "두부"
        viewModel.selectedIcon = "dog2"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("내보낸 사람의 차단 풀기가 403이면 가족 탭으로 돌아온다 [#140]")
    func blockedForbidden() async throws {
        let dependencies = dependencies(member: ID.mom)
        let flow = enteredFlow()
        let session = FamilyTabSession.make(family: family, dependencies: dependencies, flow: flow)
        flow.showBlocked()
        session.sync(path: flow.familyTabPath)
        let blocked = try #require(session.blocked)

        blocked.requestUnban(BannedMember(id: ID.dad, nickname: "아빠", icon: nil, bannedAt: nil))
        blocked.confirmUnban()
        await blocked.actionTask?.value

        #expect(flow.familyTabPath.isEmpty)
    }
}
