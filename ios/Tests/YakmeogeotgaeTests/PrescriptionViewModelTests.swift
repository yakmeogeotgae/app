import Foundation
import os
import Testing
import YakCore
@testable import Yakmeogeotgae

@MainActor
struct PrescriptionViewModelTests {
    private let api = ControlledApi(mock: MockApiClient(clock: FixedClock(MockData.designTime)))
    private let today = LocalDate(MockData.designTime)

    private func loadedList() async -> MedicationListViewModel {
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: FixedClock(MockData.designTime)
        )
        await list.load()
        return list
    }

    private func addForm(_ list: MedicationListViewModel, medication: String) -> PrescriptionFormViewModel {
        list.open(medication)
        list.prescribe(medication)
        return PrescriptionFormViewModel(mode: .add(medicationId: medication), list: list)
    }

    private func editForm(_ list: MedicationListViewModel, prescription: String) -> PrescriptionFormViewModel {
        list.editPrescription(prescription)
        return PrescriptionFormViewModel(mode: .edit(prescriptionId: prescription), list: list)
    }

    @Test("처음 값은 오전 8시 1, 오늘, 먹고 있지 않은 반려동물이다 [#26 AC-1, AC-2]")
    func defaults() async {
        let form = await addForm(loadedList(), medication: MockData.ID.joint)

        #expect(form.petId == MockData.ID.bori)
        #expect(form.pets.first { $0.id == MockData.ID.kongi }?.ongoingId == MockData.ID.rxJoint)
        #expect(form.slots == [DoseTime(time: LocalTime(hour: 8, minute: 0), amount: 1)])
        #expect(form.startDate == today)
        #expect(form.endDate == nil)
        #expect(form.kind == .daily)
        #expect(!form.pets.contains { $0.id == MockData.ID.choco })
    }

    @Test("D6는 처방의 값으로 열고, 며칠마다로 저장하면 알림을 남긴다 [#26 AC-9, AC-10, AC-11]")
    func edit() async {
        let list = await loadedList()
        let form = editForm(list, prescription: MockData.ID.rxEarDrop)

        #expect(form.petName == "보리")
        #expect(form.kind == .everyNDays)
        #expect(form.interval == 2)
        #expect(form.nextDoseDate > today)
        form.submit()
        await form.submitTask?.value

        #expect(list.notice == .prescriptionSaved)
        #expect(list.snapshot?.prescription(MockData.ID.rxEarDrop)?.intervalStartDate == form.nextDoseDate)
    }

    @Test("며칠마다의 일수는 2일과 365일 밖으로 가지 않는다 [#26 AC-3]")
    func intervalLimit() async {
        let form = await addForm(loadedList(), medication: MockData.ID.apoquel)

        func change(_ delta: Int) -> Int {
            form.changeInterval(by: delta)
            return form.interval
        }
        #expect(change(-1) == 2)
        #expect(change(1) == 3)
        #expect(change(361) == 364)
        #expect(change(366 - 364) == 365)
        #expect(change(-1) == 364)
        #expect(change(1) == 365)
    }

    @Test("시작일을 뒤로 옮기면 앞선 끝나는 날을 비우고, 시각을 고치면 양은 남는다 [#26 AC-4, AC-6, AC-7]")
    func dates() async {
        let form = await addForm(loadedList(), medication: MockData.ID.apoquel)

        form.pickEnd(today)
        form.pickStart(today.adding(days: 1))
        #expect(form.endDate == nil)
        form.pickStart(today)
        #expect(form.startDate == today)
        form.setAmount(2, at: LocalTime(hour: 8, minute: 0))
        form.confirmTime(LocalTime(hour: 9, minute: 0), editing: LocalTime(hour: 8, minute: 0))
        #expect(form.slots == [DoseTime(time: LocalTime(hour: 9, minute: 0), amount: 2)])
    }

    @Test("끝내기나 삭제가 실패하면 다시 시도가 같은 동작을 한다 [#26 AC-16]", arguments: [true, false])
    func retrySameAction(ends: Bool) async {
        let list = await loadedList()
        let form = editForm(list, prescription: MockData.ID.rxKidney)
        api.failMedicationWrite(with: ApiError.server)
        if ends {
            form.confirmEnd()
        } else {
            form.confirmDelete()
        }
        await form.submitTask?.value
        #expect(form.dialog == .saveFailure)

        api.failMedicationWrite(with: nil)
        form.retry()
        await form.submitTask?.value

        let prescription = list.snapshot?.prescription(MockData.ID.rxKidney)
        #expect(ends ? prescription?.endedAt != nil : prescription == nil)
    }

    @Test("진행 중인 같은 약이 있으면 다시 먹이기 대신 알린다 [#26 AC-13]")
    func restartWhileTaken() async {
        let list = await loadedList()
        await list.repository.endPrescriptionForTest(MockData.ID.rxHeart)
        _ = try? await list.repository.prescribe(
            petId: MockData.ID.kongi,
            medicationId: MockData.ID.heart,
            draft: PrescriptionDraft(
                repeat: .daily, times: [DoseTime(time: LocalTime(hour: 8, minute: 0), amount: 1)],
                startDate: today, endDate: nil
            )
        )
        await list.load()
        let detail = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)

        detail.restartTapped(MockData.ID.rxHeart)

        #expect(detail.restart == nil)
        #expect(detail.dialog != nil)
    }

    @Test("먹는 중인 칩을 누르면 처방 보기로 D6에 간다 [#26 AC-2]")
    func takenPet() async throws {
        let list = await loadedList()
        let form = addForm(list, medication: MockData.ID.joint)
        let chip = try #require(form.pets.first { $0.id == MockData.ID.kongi })

        form.select(chip)
        #expect(form.petId == MockData.ID.bori)
        #expect(form.dialog == .alreadyActive(
            pet: "콩이", medication: "관절 영양제", prescriptionId: MockData.ID.rxJoint
        ))
        form.showPrescription(MockData.ID.rxJoint)
        #expect(list.path.last == .editPrescription(MockData.ID.rxJoint))
    }

    @Test("오늘 먹인 약이면 시작일이 내일이다 [#26 AC-7]")
    func handledToday() async {
        let list = await loadedList()
        await list.repository.endPrescriptionForTest(MockData.ID.rxEyeDrop)
        await list.load()
        let form = addForm(list, medication: MockData.ID.eyeDrop)
        form.select(form.pets[1])

        #expect(form.petId == MockData.ID.bori)
        #expect(form.handledToday == .given)
        #expect(form.handledNotice == "보리는 오늘 눈약을 이미 먹였어요. 그래서 내일부터 시작하도록 해 두었어요.")
        #expect(form.startDate == today.adding(days: 1))
    }

    @Test("처방 다이얼로그의 제목은 반려동물 다음에 약 이름을 넣는다")
    func dialogTitles() {
        #expect(MedicationText.endTitle(pet: "콩이", medication: "관절 영양제") == "콩이 관절 영양제를 그만 먹일까요?")
        #expect(MedicationText.alreadyActiveTitle(pet: "콩이", medication: "관절 영양제") == "콩이는 이미 관절 영양제를 먹고 있어요")
    }

    @Test("같은 시각은 넣지 않고, 시각은 이른 순서다 [#26 AC-4]")
    func times() async {
        let form = await addForm(loadedList(), medication: MockData.ID.apoquel)

        form.confirmTime(LocalTime(hour: 7, minute: 0), editing: nil)
        #expect(form.slots.map(\.time.hour) == [7, 8])
        form.openTime(nil)
        form.confirmTime(LocalTime(hour: 8, minute: 0), editing: nil)
        #expect(form.timeError == LocalTime(hour: 8, minute: 0))
        #expect(form.slots.count == 2)
        form.remove(LocalTime(hour: 7, minute: 0))
        form.remove(LocalTime(hour: 8, minute: 0))
        #expect(form.slots.count == 1)
    }

    @Test("요일이 없으면 걸 수 없다 [#26 AC-3]")
    func weekdays() async {
        let form = await addForm(loadedList(), medication: MockData.ID.apoquel)

        form.kind = .weekdays
        #expect(!form.canSubmit)
        form.toggle(.friday)
        #expect(form.canSubmit)
    }

    @Test("걸면 처방 화면을 닫고 상세로 돌아간다 [#26 AC-8]")
    func submit() async {
        let list = await loadedList()
        let form = addForm(list, medication: MockData.ID.apoquel)

        form.submit()
        await form.submitTask?.value

        #expect(list.path == [.detail(MockData.ID.apoquel)])
        #expect(list.snapshot?.isPrescribed(MockData.ID.apoquel) == true)
    }

    @Test("저장이 실패하면 적은 값이 남는다 [#26 AC-16]")
    func failure() async {
        let list = await loadedList()
        let form = addForm(list, medication: MockData.ID.apoquel)
        api.failMedicationWrite(with: ApiError.server)

        form.submit()
        await form.submitTask?.value

        #expect(form.dialog == .saveFailure)
        #expect(list.path.last == .prescribe(MockData.ID.apoquel))
    }

    @Test(
        "걸기가 거절되면 다시 시도 다이얼로그 대신 알린다 [#26 AC-16]",
        arguments: [
            (ApiError.forbidden, MedicationNotice.forbidden, false),
            (ApiError.notFound, MedicationNotice.petNotFound, true),
            (ApiError.conflict(.stale), MedicationNotice.prescriptionStale, true),
        ]
    )
    func submitRejected(error: ApiError, notice: MedicationNotice, closes: Bool) async throws {
        let list = await loadedList()
        let form = addForm(list, medication: MockData.ID.apoquel)
        // 다시 불러오면 보이는 서버의 변경
        try await api.mock.endPrescription(prescriptionId: MockData.ID.rxKidney)
        api.failMedicationWrite(with: error)

        form.submit()
        await form.submitTask?.value

        #expect(form.dialog == nil)
        #expect(list.consumeNotice() == notice)
        #expect(list.path.contains(.prescribe(MockData.ID.apoquel)) != closes)
        #expect(list.snapshot?.prescription(MockData.ID.rxKidney)?.endedAt != nil)
    }

    @Test("끝내면 화면을 닫고 되돌리기 알림을 남긴다 [#26 AC-12]")
    func end() async {
        let list = await loadedList()
        let form = editForm(list, prescription: MockData.ID.rxKidney)

        form.confirmEnd()
        await form.submitTask?.value

        #expect(list.path.isEmpty)
        #expect(list.notice == .prescriptionEnded(pet: "콩이", prescriptionId: MockData.ID.rxKidney))
        await list.restart(MockData.ID.rxKidney)
        #expect(list.snapshot?.prescription(MockData.ID.rxKidney)?.startDate == today.adding(days: 1))
    }

    @Test("기록이 있는 처방은 삭제를 묻지 않는다 [#26 AC-14, AC-15]")
    func delete() async {
        let list = await loadedList()
        let locked = editForm(list, prescription: MockData.ID.rxHeart)
        locked.deleteTapped()
        #expect(locked.dialog == nil)

        let form = editForm(list, prescription: MockData.ID.rxKidney)
        form.deleteTapped()
        #expect(form.dialog == .confirmDelete)
        form.confirmDelete()
        await form.submitTask?.value
        #expect(list.snapshot?.prescription(MockData.ID.rxKidney) == nil)
    }

    @Test("끝난 처방을 다시 먹이면 앞선 끝나는 날을 비운다 [#26 AC-13]")
    func restart() async {
        let list = await loadedList()
        let detail = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)

        detail.restartTapped(MockData.ID.rxHeartEnded)
        #expect(detail.restart?.clearedEnd == true)
        detail.confirmRestart()
        await detail.restartTask?.value

        #expect(list.snapshot?.prescription(MockData.ID.rxHeartEnded)?.startDate == today.adding(days: 1))
    }

    @Test("0시가 지나 종료일이 새 시작일보다 앞서면 보내지 않고 비운 시트를 보인다 [#159, RX-8]")
    func restartAfterMidnight() async {
        let clock = MovingClock()
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: clock
        )
        await list.load()
        let detail = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)
        detail.restartTapped(MockData.ID.rxHeartEnded)
        detail.restart?.endDate = today.adding(days: 1)
        clock.passDay()

        detail.confirmRestart()

        #expect(detail.restartTask == nil)
        #expect(detail.restart?.endDate == nil)
        #expect(detail.restart?.clearedEnd == true)
    }

    @Test("0시가 지나도 종료일이 새 시작일과 같거나 뒤면 보낸다 [#159, RX-8]", arguments: [2, 3])
    func restartAfterMidnightKeepsEnd(days: Int) async {
        let clock = MovingClock()
        let list = MedicationListViewModel(
            familyId: MockData.ID.family,
            familyName: "콩이네",
            repository: MedicationRepository(api: api),
            clock: clock
        )
        await list.load()
        let detail = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)
        detail.restartTapped(MockData.ID.rxHeartEnded)
        detail.restart?.endDate = today.adding(days: days)
        clock.passDay()

        detail.confirmRestart()

        #expect(detail.restart == nil)
        #expect(detail.restartTask != nil)
        await detail.restartTask?.value
    }

    @Test("약 화면을 여는 버튼을 두 번 눌러도 화면은 한 번만 쌓인다 [#159]")
    func pushOnce() async {
        let list = await loadedList()

        list.add()
        list.add()
        #expect(list.path == [.add])

        list.path = []
        list.open(MockData.ID.heart)
        list.open(MockData.ID.heart)
        list.prescribe(MockData.ID.heart)
        list.prescribe(MockData.ID.heart)

        #expect(list.path == [.detail(MockData.ID.heart), .prescribe(MockData.ID.heart)])
    }

    @Test("목록을 못 불러오면 약 상세도 실패를 알리고 다시 시도한다 [#159]")
    func detailLoadFailure() async {
        api.failLoadMedications(with: ApiError.server)
        let list = await loadedList()
        let detail = MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list)
        #expect(detail.phase == .failed)

        api.failLoadMedications(with: nil)
        await detail.retryLoad()

        #expect(detail.phase == .loaded)
        #expect(detail.detail != nil)
    }
}

private final class MovingClock: AppClock {
    private let value = OSAllocatedUnfairLock(initialState: MockData.designTime)

    var now: Date {
        value.withLock { $0 }
    }

    func passDay() {
        value.withLock { $0 = $0.addingTimeInterval(24 * 60 * 60) }
    }
}

private extension MedicationRepository {
    func endPrescriptionForTest(_ id: String) async {
        try? await endPrescription(id)
    }
}
