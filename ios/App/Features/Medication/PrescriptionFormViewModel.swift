import Foundation
import Observation
import YakCore

/// D5-Prescribe의 반려동물 칩
struct PrescriptionPetChip: Identifiable, Equatable {
    let id: String
    let name: String
    let icon: String
    /// 진행 중인 같은 약의 처방. 있으면 칩이 회색이다(RX-17)
    let ongoingId: String?

    /// 칩에 쓰는 글자
    var label: String {
        ongoingId == nil ? name : String(localized: "rx_pet_taken \(name)")
    }
}

/// 시각 한 줄에 그릴 글자
struct PrescriptionTimeRow: Identifiable, Equatable {
    let id: LocalTime
    let time: String
    let amount: String
    let isLate: Bool

    var removeLabel: String {
        String(localized: "rx_time_remove \(time)")
    }
}

enum PrescriptionRepeatKind: Hashable, CaseIterable {
    case daily
    case weekdays
    case everyNDays
    case monthly
}

/// D5(걸기)와 D6(고치기). 값은 처음 한 번 목록의 스냅샷에서 읽고, 저장한 뒤에 목록이 다시 불러온다.
@Observable
@MainActor
final class PrescriptionFormViewModel {
    enum Mode: Equatable {
        case add(medicationId: String)
        case edit(prescriptionId: String)
    }

    enum Sheet: Equatable {
        /// 고치는 시각. nil이면 새 시각
        case time(LocalTime?)
        case amount(LocalTime)
        case startDate
        case endDate
        case nextDate
    }

    enum Dialog: Equatable {
        case alreadyActive(pet: String, medication: String, prescriptionId: String)
        case confirmEnd(pet: String, medication: String)
        case confirmDelete
        case saveFailure
    }

    private enum Action {
        case save, end, delete
    }

    let mode: Mode
    let medicationName: String
    let unit: DoseUnit
    let petName: String
    let pets: [PrescriptionPetChip]
    let hasRecords: Bool
    /// 화면을 연 날이 아니라 지금의 오늘(자정을 넘길 수 있다)
    var today: LocalDate {
        list.today
    }

    /// 고칠 때의 시작일(고치지 못한다)
    let originalStart: LocalDate

    private(set) var petId: String?
    var kind: PrescriptionRepeatKind = .daily {
        didSet { if kind != oldValue { timeError = nil } }
    }

    private(set) var weekdays: Set<Weekday> = []
    private(set) var interval = PrescriptionRules.intervalMin
    var dayOfMonth: Int
    private(set) var slots: [DoseTime] {
        didSet { rebuildRows() }
    }

    private(set) var rows: [PrescriptionTimeRow] = []
    /// 오늘 이미 처리한 약이면 그 기록의 종류(RX-12)
    private(set) var handledToday: DoseRecordKind?
    /// 고른 날짜가 지났다(10-exceptions 4절)
    private(set) var showsPastDateError = false
    private(set) var startDate: LocalDate
    private(set) var endDate: LocalDate?
    private(set) var nextDoseDate: LocalDate
    var sheet: Sheet?
    private(set) var dialog: Dialog?
    private(set) var timeError: LocalTime?
    private(set) var isSubmitting = false

    @ObservationIgnored private let list: MedicationListViewModel
    @ObservationIgnored private let medicationId: String
    @ObservationIgnored private let snapshot: MedicationSnapshot?
    @ObservationIgnored private var failedAction = Action.save
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?

    init(mode: Mode, list: MedicationListViewModel) {
        self.mode = mode
        self.list = list
        let snapshot = list.snapshot
        self.snapshot = snapshot
        let today = list.today
        let prescription: Prescription? = if case let .edit(id) = mode { snapshot?.prescription(id) } else { nil }
        let medicationId: String = if case let .add(id) = mode { id } else { prescription?.medicationId ?? "" }
        self.medicationId = medicationId
        let medication = snapshot?.medication(medicationId)
        medicationName = medication?.name ?? ""
        unit = medication?.unit ?? .tablet
        let chips = (snapshot?.pets ?? []).filter { $0.starredAt == nil }.map { pet in
            PrescriptionPetChip(
                id: pet.id,
                name: pet.name,
                icon: pet.icon,
                ongoingId: snapshot?.ongoingPrescription(petId: pet.id, medicationId: medicationId, today: today)?.id
            )
        }
        pets = chips
        petName = prescription.flatMap { snapshot?.pet($0.petId)?.name } ?? ""
        hasRecords = prescription?.hasRecords ?? false
        originalStart = prescription?.startDate ?? today
        dayOfMonth = today.day
        slots = prescription?.times ?? [DoseTime(time: LocalTime(hour: 8, minute: 0), amount: 1)]
        startDate = today
        endDate = prescription?.endDate
        nextDoseDate = today.adding(days: 1)
        petId = prescription?.petId ?? chips.first { $0.ongoingId == nil }?.id
        rebuildRows()
        guard let prescription else {
            handledToday = petId.flatMap { snapshot?.handledToday(petId: $0, medicationId: medicationId) }
            startDate = defaultStart
            return
        }
        startDate = prescription.startDate
        switch prescription.repeat {
        case .daily:
            kind = .daily
        case let .weekdays(days):
            kind = .weekdays
            weekdays = Set(days)
        case let .everyNDays(days):
            kind = .everyNDays
            interval = days
            nextDoseDate = prescription.repeat.nextDate(
                from: today.adding(days: 1), anchor: prescription.anchorDate
            ) ?? nextDoseDate
        case let .monthlyDay(day):
            kind = .monthly
            dayOfMonth = day
        }
    }

    var isEditing: Bool {
        if case .edit = mode {
            return true
        }
        return false
    }

    var selectedPet: PrescriptionPetChip? {
        pets.first { $0.id == petId }
    }

    /// 상단 바의 제목
    var title: String {
        isEditing ? "\(petName) · \(medicationName)" : String(localized: "rx_add_title \(medicationName)")
    }

    var submitTitle: String {
        guard let pet = selectedPet else { return String(localized: "rx_submit_none") }
        return String(localized: "rx_submit \(pet.name)")
    }

    /// 오늘 이미 처리한 약의 안내(RX-12)
    var handledNotice: String? {
        guard let handledToday, let pet = selectedPet else { return nil }
        let subject = Josa.attach(pet.name, .eunNeun)
        let object = Josa.attach(medicationName, .eulReul)
        return handledToday == .given
            ? String(localized: "rx_handled_given \(subject) \(object)")
            : String(localized: "rx_handled_skipped \(subject) \(object)")
    }

    private var defaultStart: LocalDate {
        handledToday == nil ? today : today.adding(days: 1)
    }

    var endMinimum: LocalDate {
        isEditing ? max(today, originalStart) : startDate
    }

    var canSubmit: Bool {
        !isSubmitting && petId != nil && !slots.isEmpty && (kind != .weekdays || !weekdays.isEmpty)
    }

    var rule: RepeatRule {
        switch kind {
        case .daily: .daily
        case .weekdays: .weekdays(Weekday.allCases.filter(weekdays.contains))
        case .everyNDays: .everyNDays(interval)
        case .monthly: .monthlyDay(dayOfMonth)
        }
    }

    // MARK: - 입력

    func select(_ chip: PrescriptionPetChip) {
        if let ongoingId = chip.ongoingId {
            dialog = .alreadyActive(pet: chip.name, medication: medicationName, prescriptionId: ongoingId)
            return
        }
        guard chip.id != petId else { return }
        petId = chip.id
        handledToday = snapshot?.handledToday(petId: chip.id, medicationId: medicationId)
        setStart(defaultStart)
    }

    func toggle(_ day: Weekday) {
        weekdays.formSymmetricDifference([day])
    }

    func changeInterval(by delta: Int) {
        interval = min(max(interval + delta, PrescriptionRules.intervalMin), PrescriptionRules.intervalMax)
    }

    /// 새 시각의 처음 값: 안 쓴 오전 8시, 오후 8시, 아니면 마지막 시각의 한 시간 뒤
    var suggestedTime: LocalTime {
        let used = Set(slots.map(\.time))
        let candidates = [8, 20].map { LocalTime(hour: $0, minute: 0) }
        if let free = candidates.first(where: { !used.contains($0) }) {
            return free
        }
        let last = slots.last?.time ?? candidates[0]
        return LocalTime(hour: (last.hour + 1) % 24, minute: last.minute)
    }

    func openTime(_ time: LocalTime?) {
        timeError = nil
        sheet = .time(time)
    }

    /// 같은 시각이 있으면 넣지 않고 시트에 오류를 남긴다(RX-11).
    func confirmTime(_ time: LocalTime, editing old: LocalTime?) {
        if time != old, slots.contains(where: { $0.time == time }) {
            timeError = time
            return
        }
        let amount = slots.first { $0.time == old }?.amount ?? slots.last?.amount ?? 1
        slots.removeAll { $0.time == old }
        slots.append(DoseTime(time: time, amount: amount))
        slots.sort { $0.time < $1.time }
        sheet = nil
    }

    func remove(_ time: LocalTime) {
        guard slots.count > 1 else { return }
        slots.removeAll { $0.time == time }
    }

    func step(_ time: LocalTime, up: Bool) {
        guard let slot = slots.first(where: { $0.time == time }) else { return }
        setAmount(PrescriptionRules.stepped(slot.amount, up: up), at: time)
    }

    func setAmount(_ amount: Double, at time: LocalTime) {
        guard let index = slots.firstIndex(where: { $0.time == time }) else { return }
        slots[index] = DoseTime(time: time, amount: amount)
    }

    func pickStart(_ day: LocalDate) {
        showsPastDateError = false
        setStart(day)
        sheet = nil
    }

    private func setStart(_ day: LocalDate) {
        startDate = day
        if let endDate, endDate < day {
            self.endDate = nil
        }
    }

    func pickEnd(_ day: LocalDate?) {
        showsPastDateError = false
        endDate = day
        sheet = nil
    }

    func pickNextDate(_ day: LocalDate) {
        showsPastDateError = false
        nextDoseDate = day
        sheet = nil
    }

    // MARK: - 저장, 끝내기, 삭제

    func close() {
        guard !isSubmitting else { return }
        list.pop()
    }

    func showPrescription(_ id: String) {
        dialog = nil
        list.showPrescription(id)
    }

    func closeDialog() {
        dialog = nil
    }

    func endTapped() {
        dialog = .confirmEnd(pet: petName, medication: medicationName)
    }

    func deleteTapped() {
        guard !hasRecords else { return }
        dialog = .confirmDelete
    }

    /// 화면을 연 뒤 날이 바뀌어 고른 날짜가 지났는지(RX-12, RX-14)
    private var hasPastDate: Bool {
        (!isEditing && startDate < today)
            || (endDate.map { $0 < today } ?? false)
            || (isEditing && kind == .everyNDays && nextDoseDate <= today)
    }

    func submit() {
        guard canSubmit else { return }
        showsPastDateError = hasPastDate
        guard !showsPastDateError else { return }
        let draft = PrescriptionDraft(repeat: rule, times: slots, startDate: startDate, endDate: endDate)
        let next = kind == .everyNDays ? nextDoseDate : nil
        let petId = petId ?? ""
        run(.save) { [list, mode, medicationId, route] in
            switch mode {
            case .add:
                switch try await list.repository.prescribe(petId: petId, medicationId: medicationId, draft: draft) {
                case .saved:
                    await list.prescribed(from: route)
                case .alreadyActive:
                    await list.load()
                    throw AppError.conflict(.stale)
                }
            case let .edit(id):
                try await list.repository.updatePrescription(prescriptionId: id, draft: draft, nextDoseDate: next)
                await list.prescriptionChanged(.prescriptionSaved, from: route)
            }
        }
    }

    func confirmEnd() {
        guard case let .edit(id) = mode else { return }
        dialog = nil
        run(.end) { [list, petName, route] in
            try await list.repository.endPrescription(id)
            await list.prescriptionChanged(.prescriptionEnded(pet: petName, prescriptionId: id), from: route)
        }
    }

    func confirmDelete() {
        guard case let .edit(id) = mode else { return }
        dialog = nil
        run(.delete) { [list, route] in
            try await list.repository.deletePrescription(id)
            await list.prescriptionChanged(nil, from: route)
        }
    }

    /// 실패한 동작을 그대로 다시 한다
    func retry() {
        dialog = nil
        switch failedAction {
        case .save: submit()
        case .end: confirmEnd()
        case .delete: confirmDelete()
        }
    }

    private var route: MedicationRoute {
        switch mode {
        case let .add(id): .prescribe(id)
        case let .edit(id): .editPrescription(id)
        }
    }

    private func rebuildRows() {
        rows = slots.map { slot in
            PrescriptionTimeRow(
                id: slot.time,
                time: MedicationText.time(slot.time, on: today),
                amount: DoseAmount.text(slot.amount) + MedicationText.unit(unit),
                isLate: PrescriptionRules.isLateDoseTime(slot.time)
            )
        }
    }

    private func run(_ action: Action, _ work: @escaping @MainActor () async throws -> Void) {
        guard !isSubmitting else { return }
        failedAction = action
        isSubmitting = true
        submitTask = Task { [weak self] in
            defer { self?.isSubmitting = false }
            do {
                try await work()
            } catch {
                await self?.failed(AppError(error))
            }
        }
    }

    private func failed(_ error: AppError) async {
        switch error {
        case .forbidden, .notFound, .conflict:
            await list.rejected(error, from: route)
        default:
            if list.path.last == route {
                dialog = .saveFailure
            } else {
                list.saveFailedAfterLeaving()
            }
        }
    }
}
