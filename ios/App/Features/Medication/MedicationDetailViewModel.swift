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
                      let pet = snapshot.pet(prescription.petId), pet.starredAt == nil
                else { return nil }
                return MedicationPrescriptionItem(
                    id: prescription.id,
                    petName: pet.name,
                    petIcon: pet.icon,
                    schedule: MedicationText.schedule(prescription, unit: medication.unit),
                    period: MedicationText.period(prescription, isActive: isActive)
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
    enum Dialog: Equatable {
        case confirmDelete(name: String)
        case cannotDelete
        case saveFailure
    }

    private(set) var dialog: Dialog?
    private(set) var isDeleting = false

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
                dialog = .saveFailure
            }
        }
    }
}
