import Observation
import YakCore

/// D2의 처방 한 줄
struct MedicationPrescriptionItem: Identifiable, Equatable {
    let id: String
    let petName: String
    let petIcon: String
    let schedule: String
    let period: String
}

/// D2에 그릴 값
struct MedicationDetail: Equatable {
    let name: String
    let unit: String
    let memo: String?
    let isLocked: Bool
    let canDelete: Bool
    let active: [MedicationPrescriptionItem]
    let ended: [MedicationPrescriptionItem]
}

extension MedicationDetail {
    init(medication: Medication, snapshot: MedicationSnapshot, today: LocalDate) {
        let prescriptions = snapshot.prescriptions.filter { $0.medicationId == medication.id }
        func items(isActive: Bool) -> [MedicationPrescriptionItem] {
            prescriptions.compactMap { prescription in
                guard snapshot.isActive(prescription, today: today) == isActive,
                      let pet = snapshot.pet(prescription.petId), !pet.isStarred
                else { return nil }
                return MedicationPrescriptionItem(
                    id: prescription.id,
                    petName: pet.name,
                    petIcon: pet.icon,
                    schedule: MedicationText.schedule(prescription, unit: medication.unit),
                    period: MedicationText.period(prescription, isActive: isActive, today: today)
                )
            }
        }
        self.init(
            name: medication.name,
            unit: MedicationText.unit(medication.unit),
            memo: medication.memo,
            isLocked: snapshot.isPrescribed(medication.id),
            canDelete: snapshot.isLeader,
            active: items(isActive: true),
            ended: items(isActive: false)
        )
    }
}

/// D2-MedDetail. 약 삭제는 가족장만 하고, 처방한 적이 없는 약만 지운다(RX-18, RX-19).
@Observable
@MainActor
final class MedicationDetailViewModel {
    /// 다시 먹이기 시트(RX-8). `endDate`는 새 시작일보다 앞이면 비운다.
    struct Restart: Equatable {
        let prescriptionId: String
        var endDate: LocalDate?
        let clearedEnd: Bool
        var isPickingEnd = false
    }

    enum Dialog: Equatable {
        case alreadyActive(pet: String, medication: String, prescriptionId: String)
        case restartFailure
        case confirmDelete(name: String)
        case cannotDelete
        case saveFailure
    }

    private(set) var dialog: Dialog?
    private(set) var isDeleting = false
    private(set) var isRestarting = false
    var restart: Restart? {
        didSet { if let restart { lastRestart = restart } }
    }

    /// 닫는 동안에도 시트 내용을 남긴다
    var hadRestart: Bool {
        lastRestart != nil
    }

    private var lastRestart: Restart?
    @ObservationIgnored private(set) var restartTask: Task<Void, Never>?

    let medicationId: String
    @ObservationIgnored private let list: MedicationListViewModel
    @ObservationIgnored private(set) var deleteTask: Task<Void, Never>?

    init(medicationId: String, list: MedicationListViewModel) {
        self.medicationId = medicationId
        self.list = list
    }

    var detail: MedicationDetail? {
        list.details[medicationId]
    }

    /// 상세는 목록의 불러오기를 따른다. 실패하면 D1과 같은 전체 화면 오류를 그린다.
    var phase: MedicationListViewModel.Phase {
        list.phase
    }

    func retryLoad() async {
        await list.retry()
    }

    func edit() {
        list.edit(medicationId)
    }

    func back() {
        list.pop()
    }

    func deleteTapped() {
        guard let detail, detail.canDelete, !isDeleting else { return }
        dialog = detail.isLocked ? .cannotDelete : .confirmDelete(name: detail.name)
    }

    var today: LocalDate {
        list.today
    }

    func prescribeTapped() {
        list.prescribe(medicationId)
    }

    func prescriptionTapped(_ id: String) {
        list.editPrescription(id)
    }

    /// 같은 약의 진행 중인 처방이 있으면 시트 대신 알린다(RX-17).
    func restartTapped(_ id: String) {
        guard let snapshot = list.snapshot, let prescription = snapshot.prescription(id),
              let medication = snapshot.medication(medicationId)
        else { return }
        if let ongoing = snapshot.ongoingPrescription(
            petId: prescription.petId, medicationId: medicationId, today: today
        ) {
            dialog = .alreadyActive(
                pet: snapshot.pet(prescription.petId)?.name ?? "",
                medication: medication.name,
                prescriptionId: ongoing.id
            )
            return
        }
        let start = today.adding(days: 1)
        let kept = prescription.endDate.flatMap { $0 >= start ? $0 : nil }
        restart = Restart(prescriptionId: id, endDate: kept, clearedEnd: prescription.endDate != nil && kept == nil)
    }

    func showPrescription(_ id: String) {
        dialog = nil
        list.showPrescription(id)
    }

    func confirmRestart() {
        guard let request = restart ?? lastRestart, !isRestarting else { return }
        // 0시가 지나 종료일이 새 시작일(내일)보다 앞서면 보내지 않고, 비운 시트를 다시 보인다(RX-8).
        if let endDate = request.endDate, endDate < today.adding(days: 1) {
            dialog = nil
            restart = Restart(prescriptionId: request.prescriptionId, endDate: nil, clearedEnd: true)
            return
        }
        restart = nil
        dialog = nil
        isRestarting = true
        restartTask = Task { [weak self] in
            await self?.performRestart(request)
        }
    }

    private func performRestart(_ request: Restart) async {
        defer { isRestarting = false }
        do {
            let outcome = try await list.repository.reactivatePrescription(
                request.prescriptionId, endDate: request.endDate
            )
            await list.load()
            if outcome == .alreadyActive {
                await list.rejected(.conflict(.stale), from: .editPrescription(request.prescriptionId))
            }
        } catch {
            switch error {
            case .forbidden, .notFound, .conflict:
                await list.rejected(error, from: .editPrescription(request.prescriptionId))
            default:
                if list.path.last == .detail(medicationId) {
                    dialog = .restartFailure
                } else {
                    list.saveFailedAfterLeaving()
                }
            }
        }
    }

    func closeDialog() {
        dialog = nil
    }

    func confirmDelete() {
        guard !isDeleting else { return }
        dialog = nil
        isDeleting = true
        deleteTask = Task { [weak self] in
            await self?.performDelete()
        }
    }

    private func performDelete() async {
        defer { isDeleting = false }
        do {
            try await list.repository.delete(medicationId: medicationId)
            await list.deleted(medicationId)
        } catch {
            switch error {
            case .forbidden, .notFound, .conflict:
                await list.rejected(error, from: .detail(medicationId))
            default:
                if list.path.last == .detail(medicationId) {
                    dialog = .saveFailure
                } else {
                    list.saveFailedAfterLeaving()
                }
            }
        }
    }
}
