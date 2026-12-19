import Foundation
import SwiftUI
import Testing
import UIKit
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
            copy: { _, _ in },
            share: { _ in }
        )
        let gate = Gate()
        let read = Gate()
        api.holdMembers(gate, read: read)
        let old = Task { await viewModel.load() }
        try await read.wait()
        try await mock.removeMember(familyId: ID.family, memberId: ID.mom)
        await viewModel.load()
        #expect(viewModel.memberItems.count == 3)

        gate.open()
        _ = await old.value

        #expect(viewModel.memberItems.count == 3)
    }

    @Test("새로고침 중에 다른 불러오기가 성공하면 새로고침도 성공이다 [#161]")
    func supersededReloadSucceeds() async throws {
        let api = ControlledApi(mock: MockApiClient(clock: FixedClock(MockData.designTime)))
        let viewModel = FamilyViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore()),
            clock: FixedClock(MockData.designTime),
            waitUntil: { _ in throw CancellationError() },
            copy: { _, _ in },
            share: { _ in }
        )
        let gate = Gate()
        let read = Gate()
        api.holdMembers(gate, read: read)
        let pulled = Task { await viewModel.load() }
        try await read.wait()

        #expect(await viewModel.load())
        gate.open()

        #expect(await pulled.value)
    }

    @Test("화면을 다시 그려도 뷰모델은 한 번만 만든다 [#140]")
    func onceViewMakesOnce() async throws {
        let made = Counter()
        let drawn = Counter()
        func view(_ version: Int) -> some View {
            OnceView(
                make: {
                    made.value += 1
                    return NSObject()
                },
                content: { _ in
                    drawn.value = version
                    return Color.clear
                }
            )
        }
        let host = UIHostingController(rootView: view(1))
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 100, height: 100))
        window.rootViewController = host
        window.isHidden = false
        defer { window.isHidden = true }
        host.view.layoutIfNeeded()

        host.rootView = view(2)
        for _ in 0 ..< 100 where drawn.value != 2 {
            host.view.layoutIfNeeded()
            try await Task.sleep(for: .milliseconds(10))
        }

        #expect(drawn.value == 2)
        #expect(made.value == 1)
    }

    private final class Counter {
        var value = 0
    }

    private func dependencies(member: String = ID.taepung) -> AppDependencies {
        AppDependencies(
            api: MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: member),
            tokenStore: InMemoryTokenStore(),
            socialLogin: MockSocialLoginClient(),
            apple: MockAppleAuthorizer(),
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

    @Test("뒤로 갔다가 다시 연 등록 화면은 앞 등록이 닫지 않는다 [#116, #140]")
    func lateRegisterKeepsReopenedScreen() async {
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
        flow.popFamilyTab()
        flow.showPetRegister()

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(flow.familyTabPath == [.petRegister])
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

/// 가족 탭의 화면 쌓기(#161).
@MainActor
struct FamilyTabPushTests {
    private let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])

    @Test("빠르게 두 번 눌러도 가족 탭의 화면은 한 번만 쌓인다 [#161]")
    func pushesOnce() {
        let shows: [(FamilyTabRoute, @MainActor (AppFlow) -> Void)] = [
            (.blocked, { $0.showBlocked() }),
            (.petRegister, { $0.showPetRegister() }),
            (.petProfile(id: "pet", readOnly: false), { $0.showPetProfile("pet") }),
            (.starPets, { $0.showStarPets() }),
            (.rename, { $0.showFamilyRename() }),
        ]
        for (route, show) in shows {
            let flow = AppFlow(phase: .familyStart)
            flow.enterFamily(family)

            show(flow)
            show(flow)

            #expect(flow.familyTabPath == [route])
        }
    }

    @Test("등록 화면을 두 번 눌러도 먼저 연 화면의 등록 완료가 그 화면을 닫는다 [#161]")
    func secondTapKeepsVisit() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(family)
        flow.showPetRegister()
        let visit = flow.petRegisterVisit

        flow.showPetRegister()
        flow.finishPetRegister(family.id, visit: visit)

        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("이름 바꾸기를 두 번 눌러도 먼저 연 화면의 결과가 그 화면을 닫는다 [#161]")
    func secondTapKeepsRenameVisit() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(family)
        flow.showFamilyRename()
        let results = flow.familyRenameResults(family.id)

        flow.showFamilyRename()
        results.close()

        #expect(flow.familyTabPath.isEmpty)
    }
}
