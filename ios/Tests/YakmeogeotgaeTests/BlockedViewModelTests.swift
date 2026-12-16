import Foundation
import Testing
import YakCore
@testable import Yakmeogeotgae

private typealias ID = MockData.ID

// MARK: - G8-Blocked 내보낸 사람

@MainActor
struct BlockedViewModelTests {
    private func makeViewModel(
        api: MockApiClient,
        onForbidden: @escaping @MainActor () -> Void = {}
    ) -> BlockedViewModel {
        BlockedViewModel(
            familyId: ID.family,
            family: FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore()),
            onForbidden: onForbidden
        )
    }

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: member)
    }

    @Test("내보낸 사람은 12월 1일에 내보낸 민수다 [#33 AC-21, G8]")
    func rows() async {
        let viewModel = makeViewModel(api: api())

        await viewModel.load()

        #expect(viewModel.items.map(\.name) == ["민수"])
        #expect(viewModel.items.map(\.subtitle) == ["12월 1일에 내보냈어요"])
    }

    @Test("차단 풀기는 다이얼로그로 묻고, 확인하면 줄이 바로 사라진다 [#33 AC-22, FAM-15]")
    func unban() async throws {
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()

        viewModel.requestUnban(viewModel.items[0].member)
        #expect(viewModel.unbanTarget?.nickname == "민수")
        viewModel.confirmUnban()
        #expect(viewModel.items.isEmpty)
        #expect(viewModel.unbanTarget == nil)
        await viewModel.actionTask?.value

        #expect(try await api.bans(familyId: ID.family).isEmpty)
    }

    @Test("그만두기는 아무것도 풀지 않는다 [#33 AC-22]")
    func dismiss() async {
        let viewModel = makeViewModel(api: api())
        await viewModel.load()

        viewModel.requestUnban(viewModel.items[0].member)
        viewModel.dismissDialog()

        #expect(viewModel.unbanTarget == nil)
        #expect(viewModel.items.count == 1)
    }

    @Test("차단 풀기가 5xx로 실패하면 줄을 되돌리고 다시 시도 토스트다 [#33 AC-22, AC-16]")
    func unbanFailureRestores() async {
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        await api.simulateFailure(ApiError.server)

        viewModel.requestUnban(viewModel.items[0].member)
        viewModel.confirmUnban()
        await viewModel.actionTask?.value

        #expect(viewModel.items.map(\.name) == ["민수"])
        #expect(viewModel.consumeToast()?.retry == true)

        await api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.actionTask?.value
        #expect(viewModel.items.isEmpty)
    }

    @Test("불러오지 못하면 전체 화면 오류다 [#33 AC-23]")
    func loadFailure() async {
        let api = api()
        await api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(api: api)

        await viewModel.load()

        #expect(viewModel.loadState == .failed)
    }

    @Test("가족장이 아니게 된 뒤 차단을 풀면(403) 줄을 되돌리고 가족 탭으로 돌아간다 [#33 AC-22, AC-16, FAM-9]")
    func unbanForbidden() async {
        // lint-vm: covers AppError.forbidden
        let api = api()
        var forbidden = 0
        let viewModel = makeViewModel(api: api) { forbidden += 1 }
        await viewModel.load()
        await api.switchMember(to: ID.mom)

        viewModel.requestUnban(viewModel.items[0].member)
        viewModel.confirmUnban()
        await viewModel.actionTask?.value

        #expect(forbidden == 1)
        #expect(viewModel.items.map(\.name) == ["민수"])
        #expect(viewModel.consumeToast() == nil)
    }

    @Test("이미 풀린 사람을 풀면(404) 토스트 없이 다시 불러와 줄이 없다 [#33 AC-22, AC-16]")
    func unbanNotFoundReloads() async throws {
        // lint-vm: covers AppError.notFound
        let api = api()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        try await api.unban(familyId: ID.family, memberId: ID.minsu)

        viewModel.requestUnban(viewModel.items[0].member)
        viewModel.confirmUnban()
        await viewModel.actionTask?.value

        #expect(viewModel.consumeToast() == nil)
        #expect(viewModel.items.isEmpty)
    }
}
