import Observation
import YakCore

/// App-3-AddMedication. 약을 등록하거나 고친다(RX-10, RX-15, RX-16, RX-22).
@Observable
@MainActor
final class AddMedicationViewModel {
    enum Mode: Equatable {
        case add
        /// `isLocked`면 처방한 적이 있어 메모만 고친다
        case edit(Medication, isLocked: Bool)
    }

    var name: String {
        didSet {
            if name != oldValue {
                nameChanged()
            }
        }
    }

    var unit: DoseUnit
    /// 자기를 뺀 같은 가족의 약과 이름이 같다. `body`가 목록을 훑지 않게 이름이 바뀔 때 계산한다
    private(set) var isDuplicate = false
    var memo: String {
        didSet {
            if memo != oldValue {
                memoChanged()
            }
        }
    }

    /// 입력을 멈추고 0.4초 뒤에 메모 길이 오류를 보인다(10-exceptions 0절)
    private var showsMemoError = false
    /// 입력을 멈추고 0.4초 뒤에 보이는 이름 오류(10-exceptions 0절)
    private(set) var visibleNameError: MedicationRules.NameError?
    /// 서버가 같은 이름이라고 거절한 이름(409)
    private(set) var rejectedName: String?
    private(set) var isSubmitting = false
    private(set) var showsSaveFailure = false

    let mode: Mode
    @ObservationIgnored private let list: MedicationListViewModel
    @ObservationIgnored private let errorDelay: @Sendable () async throws -> Void
    @ObservationIgnored private var validationTask: Task<Void, Never>?
    @ObservationIgnored private(set) var memoValidationTask: Task<Void, Never>?
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?
    @ObservationIgnored private var lastOpensDetail = false

    init(mode: Mode, list: MedicationListViewModel, errorDelay: @escaping @Sendable () async throws -> Void) {
        self.mode = mode
        self.list = list
        self.errorDelay = errorDelay
        switch mode {
        case .add:
            name = ""
            unit = .tablet
            memo = ""
        case let .edit(medication, _):
            name = medication.name
            unit = medication.unit
            memo = medication.memo ?? ""
        }
        isDuplicate = findsDuplicate()
    }

    var isLocked: Bool {
        if case .edit(_, true) = mode {
            return true
        }
        return false
    }

    var isEditing: Bool {
        mode != .add
    }

    var nameCount: Int {
        MedicationRules.nameCount(name)
    }

    var memoCount: Int {
        MedicationRules.memoCount(memo)
    }

    var canSubmit: Bool {
        (isLocked || (MedicationRules.validate(name: name) == nil && !isDuplicate))
            && MedicationRules.isValid(memo: memo) && !isSubmitting
    }

    var nameError: String? {
        if isDuplicate, visibleNameError == nil {
            return String(localized: "med_error_duplicate \(list.familyName)")
        }
        return switch visibleNameError {
        case .empty: String(localized: "med_error_empty")
        case .tooLong: String(localized: "name_error_too_long")
        // 제어 문자의 문구는 문구 문서에 없다. 등록 버튼만 끈다.
        case .controlCharacter, nil: nil
        }
    }

    var memoError: String? {
        showsMemoError ? String(localized: "med_error_memo_too_long") : nil
    }

    /// `opensDetail`이면 저장한 약의 상세를 연다(AC-8).
    func submit(opensDetail: Bool) {
        guard canSubmit else { return }
        isSubmitting = true
        lastOpensDetail = opensDetail
        let (name, unit, memo) = (name, unit, memo)
        submitTask = Task { [weak self] in
            await self?.performSubmit(name: name, unit: unit, memo: memo, opensDetail: opensDetail)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        submit(opensDetail: lastOpensDetail)
    }

    func close() {
        guard !isSubmitting else { return }
        list.pop()
    }

    func cancel() {
        validationTask?.cancel()
        memoValidationTask?.cancel()
    }

    private func findsDuplicate() -> Bool {
        guard !isLocked else { return false }
        if let rejectedName, MedicationRules.isSameName(rejectedName, name) {
            return true
        }
        return list.snapshot?.medications.contains {
            $0.id != editingId && MedicationRules.isSameName($0.name, name)
        } == true
    }

    private var route: MedicationRoute {
        editingId.map(MedicationRoute.edit) ?? .add
    }

    private var editingId: String? {
        if case let .edit(medication, _) = mode {
            return medication.id
        }
        return nil
    }

    private func nameChanged() {
        validationTask?.cancel()
        visibleNameError = nil
        isDuplicate = findsDuplicate()
        guard let error = MedicationRules.validate(name: name) else { return }
        validationTask = Task { [weak self, errorDelay] in
            do {
                try await errorDelay()
            } catch {
                return // 다음 입력이 와서 취소됨
            }
            guard !Task.isCancelled else { return }
            self?.visibleNameError = error
        }
    }

    private func memoChanged() {
        memoValidationTask?.cancel()
        showsMemoError = false
        guard !MedicationRules.isValid(memo: memo) else { return }
        memoValidationTask = Task { [weak self, errorDelay] in
            do {
                try await errorDelay()
            } catch {
                return // 다음 입력이 와서 취소됨
            }
            guard !Task.isCancelled else { return }
            self?.showsMemoError = true
        }
    }

    private func performSubmit(name: String, unit: DoseUnit, memo: String, opensDetail: Bool) async {
        defer { isSubmitting = false }
        do {
            let outcome = if let editingId {
                try await list.repository.update(medicationId: editingId, name: name, unit: unit, memo: memo)
            } else {
                try await list.repository.create(familyId: list.familyId, name: name, unit: unit, memo: memo)
            }
            switch outcome {
            case let .saved(medication):
                await list.saved(medication, from: route, opensDetail: opensDetail)
            case .duplicateName:
                rejectedName = MedicationRules.normalize(name)
                isDuplicate = findsDuplicate()
            }
        } catch {
            switch error {
            case .forbidden, .notFound, .conflict:
                await list.rejected(error, from: route)
            default:
                if list.path.last == route {
                    showsSaveFailure = true
                } else {
                    list.saveFailedAfterLeaving()
                }
            }
        }
    }
}
