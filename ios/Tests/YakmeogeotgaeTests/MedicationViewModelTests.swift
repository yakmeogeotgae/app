import Foundation
import os
import Testing
import YakCore
@testable import Yakmeogeotgae

private final class MedicationTestClock: AppClock {
    private let value: OSAllocatedUnfairLock<Date>

    init(_ now: Date) {
        value = OSAllocatedUnfairLock(initialState: now)
    }

    var now: Date {
        value.withLock { $0 }
    }

    func set(_ now: Date) {
        value.withLock { $0 = now }
    }
}

@MainActor
struct MedicationViewModelTests {
    private let api = ControlledApi(mock: MockApiClient(clock: FixedClock(MockData.designTime)))

    private func loadedList(member: String? = nil) async -> MedicationListViewModel {
        if let member {
            await api.mock.switchMember(to: member)
        }
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: FixedClock(MockData.designTime)
        )
        await list.load()
        return list
    }

    private func form(_ list: MedicationListViewModel) -> AddMedicationViewModel {
        list.add()
        return AddMedicationViewModel(mode: .add, list: list, errorDelay: {})
    }

    @Test("먹이는 중은 처방이 있는 약만, 전체는 모든 약을 보인다 [#25 AC-1, AC-2]")
    func segments() async {
        let list = await loadedList()

        #expect(list.activeCount == 5)
        #expect(list.totalCount == 6)
        #expect(!list.items.contains { $0.id == MockData.ID.apoquel })
        #expect(list.items.first?.lines.map(\.text) == ["콩이 · 매일 오전 8:00, 오후 8:00"])

        list.segment = .all
        #expect(list.items.first { $0.id == MockData.ID.apoquel }?.lines.isEmpty == true)
    }

    @Test("이름은 30자까지 등록할 수 있다 [#25 AC-6, RX-16]", arguments: [(29, true), (30, true), (31, false)])
    func nameLimit(count: Int, allowed: Bool) async {
        let viewModel = await form(loadedList())
        viewModel.name = String(repeating: "가", count: count)

        #expect(viewModel.canSubmit == allowed)
    }

    @Test("메모는 200자까지 쓸 수 있다 [#25 AC-6, RX-10]", arguments: [(199, true), (200, true), (201, false)])
    func memoLimit(count: Int, allowed: Bool) async {
        let viewModel = await form(loadedList())
        viewModel.name = "연고"
        viewModel.memo = String(repeating: "가", count: count)

        #expect(viewModel.canSubmit == allowed)
    }

    @Test("메모 길이 오류는 입력을 멈추고 기다린 뒤에 보인다 [#163]")
    func memoErrorAfterDelay() async {
        let list = await loadedList()
        list.add()
        let gate = Gate()
        let viewModel = AddMedicationViewModel(mode: .add, list: list, errorDelay: { try await gate.wait() })

        viewModel.memo = String(repeating: "가", count: 201)
        #expect(viewModel.memoError == nil)
        gate.open()
        await viewModel.memoValidationTask?.value

        #expect(viewModel.memoError != nil)
        viewModel.memo = "가"
        #expect(viewModel.memoError == nil)
    }

    @Test("같은 가족에 같은 이름이 있으면 등록할 수 없다 [#25 AC-6, RX-16]")
    func duplicateName() async {
        let viewModel = await form(loadedList())
        viewModel.name = "  심장약 "

        #expect(!viewModel.canSubmit)
        #expect(viewModel.nameError == "콩이네에 이미 같은 이름의 약이 있어요")
    }

    @Test("등록만 하면 전체 칸의 목록으로 돌아간다 [#25 AC-7]")
    func registerOnly() async {
        let list = await loadedList()
        let viewModel = form(list)
        viewModel.name = "연고"
        viewModel.submit(opensDetail: false)
        await viewModel.submitTask?.value

        #expect(list.path.isEmpty)
        #expect(list.segment == .all)
        #expect(list.items.contains { $0.name == "연고" })
    }

    @Test("등록하고 걸기를 누르면 새 약의 처방 화면이 열린다 [#26]")
    func registerAndPrescribe() async {
        let list = await loadedList()
        let viewModel = form(list)
        viewModel.name = "연고"
        viewModel.submit(opensDetail: true)
        await viewModel.submitTask?.value

        let id = list.snapshot?.medications.first { $0.name == "연고" }?.id
        #expect(id != nil)
        #expect(list.path == [.detail(id ?? ""), .prescribe(id ?? "")])
    }

    @Test("저장이 실패하면 적은 값이 남고 다시 시도할 수 있다 [#25 AC-9]")
    func saveFailure() async {
        let list = await loadedList()
        let viewModel = form(list)
        viewModel.name = "연고"
        api.failMedicationWrite(with: ApiError.server)
        viewModel.submit(opensDetail: false)
        await viewModel.submitTask?.value

        #expect(viewModel.showsSaveFailure)
        #expect(viewModel.name == "연고")
        #expect(list.path == [.add])

        api.failMedicationWrite(with: nil)
        viewModel.retry()
        await viewModel.submitTask?.value
        #expect(list.path.isEmpty)
    }

    @Test("가족장이 아니면 삭제할 수 없다 [#25 AC-13, RX-18]")
    func memberCannotDelete() async {
        let list = await loadedList(member: MockData.ID.mom)
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.apoquel, list: list)

        viewModel.deleteTapped()

        #expect(viewModel.detail?.canDelete == false)
        #expect(viewModel.dialog == nil)
    }

    @Test("처방한 적이 있는 약은 삭제 요청을 보내지 않는다 [#25 AC-15, RX-19]")
    func prescribedCannotDelete() async {
        let list = await loadedList()
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)

        viewModel.deleteTapped()

        #expect(viewModel.dialog == .cannotDelete)
        #expect(api.deleteCount == 0)
    }

    @Test("처방한 적 없는 약을 지우면 목록으로 돌아간다 [#25 AC-14]")
    func delete() async {
        let list = await loadedList()
        list.open(MockData.ID.apoquel)
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.apoquel, list: list)

        viewModel.deleteTapped()
        viewModel.confirmDelete()
        await viewModel.deleteTask?.value

        #expect(list.path.isEmpty)
        #expect(list.totalCount == 5)
    }

    @Test(
        "삭제가 거절되면 알린다 [#25 AC-16]",
        arguments: [
            (ApiError.forbidden, MedicationNotice.forbidden),
            (.notFound, .notFound),
            (.conflict(.stale), .stale),
        ]
    )
    func deleteRejected(error: ApiError, notice: MedicationNotice) async {
        // lint-vm: covers AppError.notFound
        let list = await loadedList()
        list.open(MockData.ID.apoquel)
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.apoquel, list: list)
        api.failMedicationWrite(with: error)

        viewModel.confirmDelete()
        await viewModel.deleteTask?.value

        #expect(list.consumeNotice() == notice)
        #expect(list.totalCount == 6)
    }

    @Test("삭제가 5xx로 실패하면 저장 실패 다이얼로그이고 약이 남는다 [#25 AC-16]")
    func deleteServerError() async {
        let list = await loadedList()
        list.open(MockData.ID.apoquel)
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.apoquel, list: list)
        api.failMedicationWrite(with: ApiError.server)

        viewModel.confirmDelete()
        await viewModel.deleteTask?.value

        #expect(viewModel.dialog == .saveFailure)
        #expect(list.totalCount == 6)
    }

    @Test("상세를 떠난 뒤 삭제가 실패하면 저장하지 못했다고 알린다 [#141]")
    func deleteFailureAfterLeaving() async {
        let list = await loadedList()
        list.open(MockData.ID.apoquel)
        let viewModel = MedicationDetailViewModel(medicationId: MockData.ID.apoquel, list: list)
        api.failMedicationWrite(with: ApiError.server)

        viewModel.confirmDelete()
        list.pop()
        await viewModel.deleteTask?.value

        #expect(list.consumeNotice() == .saveFailed)
        #expect(viewModel.dialog == nil)
    }

    @Test("화면을 켠 채 0시가 지나면 새 날짜로 약 목록을 다시 불러온다 [#141]")
    func reloadsAtMidnight() async {
        let clock = MedicationTestClock(MockData.designTime)
        let midnight = LocalDate(MockData.designTime).adding(days: 1).startOfDay
        let delays = OSAllocatedUnfairLock(initialState: [TimeInterval]())
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: clock,
            sleep: { seconds in
                let count = delays.withLock {
                    $0.append(seconds)
                    return $0.count
                }
                guard count == 1 else { throw CancellationError() }
                // 일주일 뒤의 0시까지 잔 것으로 한다. 그사이 끝나는 처방이 있다
                clock.set(midnight.addingTimeInterval(7 * 86400))
            }
        )
        await list.load()
        let before = list.items.flatMap(\.lines).count

        await list.run()

        #expect(delays.withLock { $0 } == [midnight.timeIntervalSince(MockData.designTime), 86400])
        #expect(list.items.flatMap(\.lines).count < before)
    }

    @Test("화면을 켠 채 0시가 지나면 다시 불러오기가 실패해도 새 날짜로 그린다 [#141]")
    func midnightReloadFails() async {
        let clock = MedicationTestClock(MockData.designTime)
        let midnight = LocalDate(MockData.designTime).adding(days: 1).startOfDay
        let api = api
        let delays = OSAllocatedUnfairLock(initialState: [TimeInterval]())
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: clock,
            sleep: { seconds in
                let count = delays.withLock {
                    $0.append(seconds)
                    return $0.count
                }
                guard count == 1 else { throw CancellationError() }
                // 일주일 뒤의 0시까지 잔 것으로 한다. 그사이 끝나는 처방이 있다
                clock.set(midnight.addingTimeInterval(7 * 86400))
                api.failLoadMedications(with: ApiError.server)
            }
        )
        await list.load()
        let before = list.items.flatMap(\.lines).count

        await list.run()

        #expect(delays.withLock { $0 } == [midnight.timeIntervalSince(MockData.designTime), 86400])
        #expect(list.items.flatMap(\.lines).count < before)
    }

    @Test("상세는 먹이는 처방과 끝난 처방을 나눈다 [#25 AC-10]")
    func detail() async throws {
        let list = await loadedList()
        let detail = try #require(MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list).detail)

        #expect(detail.isLocked)
        #expect(detail.active.map(\.schedule) == ["매일 · 오전 8:00 0.5정, 오후 8:00 0.5정"])
        #expect(detail.ended.map(\.period) == ["10월 1일 ~ 10월 14일"])
    }

    private func editForm(_ list: MedicationListViewModel, id: String) throws -> AddMedicationViewModel {
        let medication = try #require(list.snapshot?.medication(id))
        list.open(id)
        list.edit(id)
        return AddMedicationViewModel(
            mode: .edit(medication, isLocked: list.snapshot?.isPrescribed(id) == true),
            list: list,
            errorDelay: {}
        )
    }

    @Test("처방한 약의 메모를 저장하면 상세로 돌아가 새 값을 보인다 [#25 AC-11]")
    func editMemo() async throws {
        let list = await loadedList()
        let viewModel = try editForm(list, id: MockData.ID.heart)
        viewModel.memo = "새 메모"
        viewModel.submit(opensDetail: false)
        await viewModel.submitTask?.value

        #expect(list.path == [.detail(MockData.ID.heart)])
        #expect(list.details[MockData.ID.heart]?.memo == "새 메모")
    }

    @Test("저장한 뒤 다시 불러오기가 실패해도 저장한 약이 남는다 [#25 AC-8]")
    func reloadFailureKeepsSaved() async {
        let list = await loadedList()
        let viewModel = form(list)
        viewModel.name = "연고"
        api.failLoadMedications(with: ApiError.server)
        viewModel.submit(opensDetail: true)
        await viewModel.submitTask?.value

        #expect(list.items.count == 5)
        #expect(list.totalCount == 7)
        #expect(list.details.values.contains { $0.name == "연고" })
    }

    @Test("자기 이름은 겹침이 아니다 [#25 AC-12]")
    func ownNameIsNotDuplicate() async throws {
        let viewModel = try await editForm(loadedList(), id: MockData.ID.apoquel)

        #expect(viewModel.canSubmit)
        viewModel.name = "심장약"
        #expect(!viewModel.canSubmit)
    }

    @Test("저장 중에 화면을 떠나면 다른 화면을 닫지 않는다 [#25 AC-11]")
    func leavingWhileSaving() async throws {
        let list = await loadedList()
        let viewModel = try editForm(list, id: MockData.ID.apoquel)
        viewModel.submit(opensDetail: false)
        list.pop()
        await viewModel.submitTask?.value

        #expect(list.path == [.detail(MockData.ID.apoquel)])
    }

    @Test("저장이 409면 수정 화면을 닫고 알린다 [#25 AC-16]")
    func saveRejected() async throws {
        let list = await loadedList()
        let viewModel = try editForm(list, id: MockData.ID.apoquel)
        api.failMedicationWrite(with: ApiError.conflict(.stale))
        viewModel.submit(opensDetail: false)
        await viewModel.submitTask?.value

        #expect(list.consumeNotice() == .stale)
        #expect(list.path == [.detail(MockData.ID.apoquel)])
    }

    @Test("서버가 같은 이름이라고 하면 오류를 보인다 [#25 AC-6, RX-16]")
    func serverDuplicate() async {
        let viewModel = await form(loadedList())
        viewModel.name = "연고"
        api.failMedicationWrite(with: ApiError.medicationNameDuplicated)
        viewModel.submit(opensDetail: false)
        await viewModel.submitTask?.value

        #expect(!viewModel.canSubmit)
        #expect(viewModel.nameError == "콩이네에 이미 같은 이름의 약이 있어요")
    }

    @Test("그사이 지워진 약의 상세에서는 목록으로 돌아간다 [#25 AC-16]")
    func deletedElsewhere() async throws {
        let list = await loadedList()
        list.open(MockData.ID.apoquel)
        try await api.mock.deleteMedication(medicationId: MockData.ID.apoquel)
        await list.load()

        #expect(list.path.isEmpty)
        #expect(list.consumeNotice() == .notFound)
    }

    @Test("목록을 불러오지 못하면 실패 화면이다 [#25 AC-4]")
    func loadFailure() async {
        api.failLoadMedications(with: ApiError.server)
        let list = await loadedList()

        #expect(list.phase == .failed)
    }

    @Test("끝나는 날이 있으면 요약 끝에 보인다 [#25 AC-1]")
    func endDateInSummary() async {
        let list = await loadedList()

        #expect(list.items.first { $0.id == MockData.ID.earDrop }?.lines.first?.text.hasSuffix("까지") == true)
    }
}
