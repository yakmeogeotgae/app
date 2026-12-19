import Foundation
import os
import Testing
import YakCore
@testable import Yakmeogeotgae

private typealias ID = MockData.ID
private let start = MockData.designTime

private func repository(_ api: any ApiClient) -> FamilyRepository {
    FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore())
}

private func makeApi(member: String = ID.taepung) -> MockApiClient {
    MockApiClient(clock: FixedClock(start), currentMemberId: member)
}

// MARK: - 가족 삭제

@MainActor
struct FamilyDeleteViewModelTests {
    private let deleted = OSAllocatedUnfairLock(initialState: 0)

    private func makeViewModel(api: any ApiClient) -> FamilyViewModel {
        FamilyViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: repository(api),
            clock: FixedClock(start),
            waitUntil: { _ in throw CancellationError() },
            copy: { _, _ in },
            share: { _ in },
            onDeleted: { [deleted] in deleted.withLock { $0 += 1 } }
        )
    }

    private func loadedAlone(_ api: MockApiClient) async -> FamilyViewModel {
        await api.simulateFreshFamily()
        let viewModel = makeViewModel(api: api)
        await viewModel.load()
        return viewModel
    }

    @Test("다른 구성원이 있으면 삭제를 눌러도 남아 있다는 다이얼로그만 열린다 [#65 AC-5, FAM-16]")
    func hasMembers() async {
        let viewModel = makeViewModel(api: makeApi())
        await viewModel.load()

        viewModel.requestDelete()
        #expect(viewModel.dialog == .hasMembers)
        viewModel.confirmDialog()
        await viewModel.deleteTask?.value

        #expect(viewModel.dialog == nil)
        #expect(deleted.withLock { $0 } == 0)
    }

    @Test("가족장이 아니면 삭제 요청이 열리지 않는다 [#65 AC-9, FAM-9]")
    func memberCannotDelete() async {
        let viewModel = makeViewModel(api: makeApi(member: ID.mom))
        await viewModel.load()

        viewModel.requestDelete()

        #expect(viewModel.dialog == nil)
    }

    @Test("혼자면 확인 뒤 삭제하고 한 번만 알린다 [#65 AC-6·AC-7]")
    func deleteAlone() async {
        let api = makeApi()
        let viewModel = await loadedAlone(api)

        viewModel.requestDelete()
        #expect(viewModel.dialog == .delete)
        viewModel.confirmDialog()
        viewModel.delete()
        await viewModel.deleteTask?.value

        #expect(deleted.withLock { $0 } == 1)
    }

    @Test("5xx면 다시 시도 토스트를 띄우고 다시 시도가 삭제한다 [#65 AC-8]")
    func deleteFailsThenRetries() async {
        let api = makeApi()
        let viewModel = await loadedAlone(api)
        await api.simulateFailure(ApiError.server)

        viewModel.requestDelete()
        viewModel.confirmDialog()
        await viewModel.deleteTask?.value

        #expect(viewModel.consumeToast()?.retry == true)
        #expect(deleted.withLock { $0 } == 0)

        await api.simulateFailure(nil)
        viewModel.retryLastAction()
        await viewModel.deleteTask?.value

        #expect(deleted.withLock { $0 } == 1)
    }

    @Test("403이면 가족장만 할 수 있다는 토스트를 띄우고 가족 탭을 다시 불러온다 [#65 AC-8]")
    func deleteForbidden() async throws {
        let api = makeApi()
        await api.simulateFreshFamily()
        let controlled = ControlledApi(mock: api)
        controlled.failDeleteFamily(ApiError.forbidden)
        let viewModel = makeViewModel(api: controlled)
        await viewModel.load()
        // 불러온 뒤에 반려동물이 생겼다. 다시 불러오면 보인다
        _ = try await api.registerPet(familyId: ID.family, species: .dog, name: "콩이", icon: "dog1")

        viewModel.requestDelete()
        viewModel.confirmDialog()
        await viewModel.deleteTask?.value

        #expect(viewModel.petItems.map(\.name) == ["콩이"])

        #expect(viewModel.consumeToast()?.message == "가족장만 할 수 있어요")
        #expect(deleted.withLock { $0 } == 0)
    }

    @Test("그사이 구성원이 생기면 남아 있다는 다이얼로그를 띄우고 다시 불러온다 [#65 AC-8, FAM-16]")
    func deleteConflict() async throws {
        // lint-vm: covers AppError.conflict
        let api = makeApi()
        let viewModel = await loadedAlone(api)
        let code = try await api.createInvite(familyId: ID.family).code
        await api.switchMember(to: ID.dad)
        _ = try await api.joinFamily(familyId: ID.family, code: code)
        await api.switchMember(to: ID.taepung)

        viewModel.requestDelete()
        viewModel.confirmDialog()
        await viewModel.deleteTask?.value

        #expect(viewModel.dialog == .hasMembers)
        #expect(viewModel.memberItems.count == 2)
        #expect(deleted.withLock { $0 } == 0)
    }
}

// MARK: - 가족 이름 바꾸기

@MainActor
struct FamilyRenameViewModelTests {
    private let renamed = OSAllocatedUnfairLock<[String]>(initialState: [])
    private let forbidden = OSAllocatedUnfairLock(initialState: 0)
    private let gone = OSAllocatedUnfairLock(initialState: 0)

    private func makeViewModel(api: MockApiClient) -> FamilyRenameViewModel {
        FamilyRenameViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: repository(api),
            errorDelay: {},
            onRenamed: { [renamed] family in renamed.withLock { $0.append(family.name) } },
            onForbidden: { [forbidden] in forbidden.withLock { $0 += 1 } },
            onNotFound: { [gone] in gone.withLock { $0 += 1 } }
        )
    }

    @Test(
        "지금 이름과 같거나 규칙에 맞지 않으면 저장이 꺼진다 [#65 AC-2, FAM-10]",
        arguments: [("콩이네", false), ("  콩이네 ", false), ("", false), ("콩이!", false), ("본가", true)]
    )
    func canSubmit(name: String, expected: Bool) {
        let viewModel = makeViewModel(api: makeApi())

        viewModel.name.text = name

        #expect(viewModel.canSubmit == expected)
    }

    @Test("저장을 두 번 눌러도 요청은 하나이고 새 이름을 넘긴다 [#65 AC-3]")
    func submit() async {
        let viewModel = makeViewModel(api: makeApi())
        #expect(viewModel.name.text == "콩이네")
        viewModel.name.text = "본가"

        viewModel.submit()
        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(renamed.withLock { $0 } == ["본가"])
    }

    @Test("5xx면 저장 실패 다이얼로그를 띄우고 적은 이름은 그대로다 [#65 AC-4]")
    func failure() async {
        let api = makeApi()
        await api.simulateFailure(ApiError.server)
        let viewModel = makeViewModel(api: api)
        viewModel.name.text = "본가"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.name.text == "본가")
        #expect(renamed.withLock { $0 }.isEmpty)

        await api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.submitTask?.value
        #expect(renamed.withLock { $0 } == ["본가"])
    }

    @Test("403과 404는 각각 알리고 저장 실패 다이얼로그가 없다 [#65 AC-4]", arguments: [ApiError.forbidden, .notFound])
    func rejected(error: ApiError) async {
        // lint-vm: covers AppError.notFound
        let api = makeApi()
        await api.simulateFailure(error)
        let viewModel = makeViewModel(api: api)
        viewModel.name.text = "본가"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(forbidden.withLock { $0 } == (error == .forbidden ? 1 : 0))
        #expect(gone.withLock { $0 } == (error == .notFound ? 1 : 0))
        #expect(!viewModel.showsSaveFailure)
    }
}

// MARK: - 화면 이동

@MainActor
struct FamilyManageFlowTests {
    private let kongine = Family(id: ID.family, name: "콩이네", leaderId: ID.taepung, members: [])

    @Test("이름을 바꾸면 지금 가족이 새 이름이고 이름 바꾸기 화면이 닫힌다 [#65 AC-3]")
    func renamedFlow() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)
        flow.showFamilyRename()

        flow.familyRenamed(
            Family(id: ID.family, name: "본가", leaderId: ID.taepung, members: []),
            visit: flow.familyRenameVisit
        )

        #expect(flow.currentFamily?.name == "본가")
        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("새 이름이 가족 탭, 오늘, 약, 기록에 들어간다 [#65 AC-3]")
    func renamedEverywhere() {
        let api = makeApi()
        let clock = FixedClock(start)
        let today = TodayViewModel(family: kongine, repository: TodayRepository(api: api), clock: clock)
        let medication = MedicationListViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: clock
        )
        let history = HistoryViewModel(family: kongine, repository: HistoryRepository(api: api), clock: clock)
        let familyViewModel = FamilyViewModel(
            familyId: ID.family,
            familyName: "콩이네",
            family: repository(api),
            clock: clock,
            waitUntil: { _ in },
            copy: { _, _ in },
            share: { _ in }
        )
        let session = FamilyTabSession(familyId: ID.family, family: familyViewModel) {
            BlockedViewModel(familyId: ID.family, family: repository(api))
        }
        let renamed = Family(id: ID.family, name: "본가", leaderId: ID.taepung, members: [])

        SameFamilyUpdate.apply(renamed, today: today, medication: medication, history: history, familyTab: session)

        #expect(today.family.name == "본가")
        #expect(medication.familyName == "본가")
        #expect(history.family.name == "본가")
        #expect(familyViewModel.familyName == "본가")
    }

    @Test("늦게 온 403은 이름 바꾸기 화면만 닫고 그 뒤에 연 화면은 두며, 다른 가족이면 닫지 않는다 [#65 AC-4]")
    func closeRename() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)
        flow.showBlocked()

        flow.closeFamilyRename(ID.family, visit: flow.familyRenameVisit)
        #expect(flow.familyTabPath == [.blocked])

        flow.popFamilyTab()
        flow.showFamilyRename()
        flow.closeFamilyRename("family-other", visit: flow.familyRenameVisit)
        #expect(flow.familyTabPath == [.rename])

        flow.closeFamilyRename(ID.family, visit: flow.familyRenameVisit)
        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("늦게 끝난 반려동물 등록은 등록 화면만 닫고 그 뒤에 연 화면은 두며, 다른 가족이면 닫지 않는다 [#116]")
    func finishPetRegister() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)
        flow.showStarPets()

        flow.finishPetRegister(ID.family, visit: flow.petRegisterVisit)
        #expect(flow.familyTabPath == [.starPets])

        flow.popFamilyTab()
        flow.showPetRegister()
        flow.finishPetRegister("family-other", visit: flow.petRegisterVisit)
        #expect(flow.familyTabPath == [.petRegister])

        // 요청 중에 뒤로 가서 등록 화면을 다시 연 때
        let first = flow.petRegisterVisit
        flow.popFamilyTab()
        flow.showPetRegister()
        flow.finishPetRegister(ID.family, visit: first)
        #expect(flow.familyTabPath == [.petRegister])

        flow.finishPetRegister(ID.family, visit: flow.petRegisterVisit)
        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("저장 중에 뒤로 갔다가 다시 연 이름 바꾸기 화면은 앞 응답이 닫지 않고, 새 이름은 반영한다 [#68]")
    func lateRenameKeepsReopenedScreen() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)
        flow.showFamilyRename()
        // 처음 연 화면의 뷰모델이 드는 콜백
        let results = flow.familyRenameResults(ID.family)
        flow.popFamilyTab()
        flow.showFamilyRename()

        results.renamed(Family(id: ID.family, name: "본가", leaderId: ID.taepung, members: []))
        results.close()

        #expect(flow.currentFamily?.name == "본가")
        #expect(flow.familyTabPath == [.rename])
    }

    @Test("새 코드 확인 문구의 조사는 코드의 끝 소리를 따른다 [#68]", arguments: [
        ("K7Q2MX", "지금 코드 K7Q2MX는 바로 쓸 수 없게 돼요."),
        ("K7Q2XM", "지금 코드 K7Q2XM은 바로 쓸 수 없게 돼요."),
        ("K7Q22G", "지금 코드 K7Q22G는 바로 쓸 수 없게 돼요."),
        ("K7Q4ML", "지금 코드 K7Q4ML은 바로 쓸 수 없게 돼요."),
    ])
    func newCodeMessage(code: String, expected: String) {
        #expect(FamilyDialog.newCodeMessage(code) == expected)
    }

    @Test("늦게 온 내보낸 사람의 403은 내보낸 사람 화면만 닫고 그 뒤에 연 화면은 두며, 다른 가족이면 닫지 않는다 [#116]")
    func closeBlocked() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)
        flow.showFamilyRename()

        flow.closeBlocked(ID.family)
        #expect(flow.familyTabPath == [.rename])

        flow.popFamilyTab()
        flow.showBlocked()
        flow.closeBlocked("family-other")
        #expect(flow.familyTabPath == [.blocked])

        flow.closeBlocked(ID.family)
        #expect(flow.familyTabPath.isEmpty)
    }

    @Test("지금 가족을 삭제하면 지금 가족을 비우고, 다른 가족의 늦은 결과는 무시한다 [#65 AC-7]")
    func leaveFlow() {
        let flow = AppFlow(phase: .familyStart)
        flow.enterFamily(kongine)

        flow.leaveFamily("family-other")
        #expect(flow.currentFamily == kongine)

        flow.leaveFamily(ID.family)
        #expect(flow.currentFamily == nil)
        #expect(flow.familyTabPath.isEmpty)
    }
}
