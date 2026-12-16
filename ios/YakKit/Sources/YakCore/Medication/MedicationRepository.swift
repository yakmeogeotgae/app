/// 약 탭이 읽는 한 가족의 약, 처방, 반려동물.
public struct MedicationSnapshot: Sendable, Equatable {
    public let medications: [Medication]
    public let prescriptions: [Prescription]
    public let pets: [Pet]
    /// 내가 가족장인지(RX-18)
    public let isLeader: Bool
    /// 오늘의 복용. 오늘 처리한 약인지 본다(RX-12)
    public let todayDoses: [Dose]

    public init(
        medications: [Medication],
        prescriptions: [Prescription],
        pets: [Pet],
        isLeader: Bool,
        todayDoses: [Dose] = []
    ) {
        self.medications = medications
        self.prescriptions = prescriptions
        self.pets = pets
        self.isLeader = isLeader
        self.todayDoses = todayDoses
    }

    public func prescription(_ id: String) -> Prescription? {
        prescriptions.first { $0.id == id }
    }

    /// 그 반려동물에게 같은 약의 진행 중인 처방(RX-17)
    public func ongoingPrescription(petId: String, medicationId: String, today: LocalDate) -> Prescription? {
        prescriptions.first { $0.petId == petId && $0.medicationId == medicationId && $0.isOngoing(on: today) }
    }

    /// 오늘 그 반려동물에게 같은 약을 먹였거나 건너뛴 기록. 먹임이 있으면 먹임이다(RX-12).
    public func handledToday(petId: String, medicationId: String) -> DoseRecordKind? {
        let kinds = todayDoses
            .filter { $0.petId == petId && $0.medicationId == medicationId }
            .compactMap { $0.activeRecord?.kind }
        return kinds.contains(.given) ? .given : kinds.first
    }

    public func medication(_ id: String) -> Medication? {
        medications.first { $0.id == id }
    }

    /// 처방한 적이 있는 약은 이름과 단위를 바꾸지 못하고 지우지 못한다(RX-19, RX-22).
    public func isPrescribed(_ medicationId: String) -> Bool {
        prescriptions.contains { $0.medicationId == medicationId }
    }

    /// 먹이는 중인 처방. 종료하지 않았고, 끝나는 날이 지나지 않았고, 별이 되지 않은 반려동물의 것이다(RX-6, RX-13, PET-6).
    public func isActive(_ prescription: Prescription, today: LocalDate) -> Bool {
        guard let pet = pet(prescription.petId), pet.starredAt == nil else { return false }
        return prescription.isOngoing(on: today)
    }

    /// 저장한 약을 넣거나 바꾼 값. 다시 불러오기가 실패해도 화면에 남는다.
    public func saving(_ medication: Medication) -> MedicationSnapshot {
        var list = medications
        if let index = list.firstIndex(where: { $0.id == medication.id }) {
            list[index] = medication
        } else {
            list.append(medication)
        }
        return replacing(medications: list)
    }

    public func removing(_ medicationId: String) -> MedicationSnapshot {
        replacing(medications: medications.filter { $0.id != medicationId })
    }

    private func replacing(medications: [Medication]) -> MedicationSnapshot {
        MedicationSnapshot(
            medications: medications,
            prescriptions: prescriptions,
            pets: pets,
            isLeader: isLeader,
            todayDoses: todayDoses
        )
    }

    public func pet(_ id: String) -> Pet? {
        pets.first { $0.id == id }
    }
}

/// 약을 저장한 결과(RX-16).
public enum MedicationSaveOutcome: Sendable, Equatable {
    case saved(Medication)
    case duplicateName
}

/// 처방을 걸거나 다시 먹인 결과(RX-17).
public enum PrescriptionSaveOutcome: Sendable, Equatable {
    case saved
    case alreadyActive
}

/// 약 목록의 읽기와 쓰기. 던지는 오류는 모두 `AppError`다.
public struct MedicationRepository: Sendable {
    private let api: any ApiClient

    public init(api: any ApiClient) {
        self.api = api
    }

    public func load(familyId: String, today: LocalDate) async throws(AppError) -> MedicationSnapshot {
        try await call {
            async let me = api.me()
            async let families = api.families()
            async let pets = api.pets(familyId: familyId)
            async let medications = api.medications(familyId: familyId)
            async let prescriptions = api.prescriptions(familyId: familyId)
            async let doses = api.doses(familyId: familyId, date: today)
            guard let family = try await families.first(where: { $0.id == familyId }) else { throw AppError.notFound }
            return try await MedicationSnapshot(
                medications: medications,
                prescriptions: prescriptions,
                pets: pets,
                isLeader: family.leaderId == me.id,
                todayDoses: doses
            )
        }
    }

    public func create(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String
    ) async throws(AppError) -> MedicationSaveOutcome {
        try await save {
            try await api.createMedication(
                familyId: familyId,
                name: MedicationRules.normalize(name),
                unit: unit,
                memo: memo.isEmpty ? nil : memo
            )
        }
    }

    public func update(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String
    ) async throws(AppError) -> MedicationSaveOutcome {
        try await save {
            try await api.updateMedication(
                medicationId: medicationId,
                name: MedicationRules.normalize(name),
                unit: unit,
                memo: memo.isEmpty ? nil : memo
            )
        }
    }

    public func delete(medicationId: String) async throws(AppError) {
        try await call { try await api.deleteMedication(medicationId: medicationId) }
    }

    public func prescribe(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft
    ) async throws(AppError) -> PrescriptionSaveOutcome {
        try await savePrescription {
            _ = try await api.createPrescription(petId: petId, medicationId: medicationId, draft: draft)
        }
    }

    public func updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?
    ) async throws(AppError) {
        try await call {
            _ = try await api.updatePrescription(
                prescriptionId: prescriptionId,
                draft: draft,
                nextDoseDate: nextDoseDate
            )
        }
    }

    public func endPrescription(_ prescriptionId: String) async throws(AppError) {
        try await call { try await api.endPrescription(prescriptionId: prescriptionId) }
    }

    public func reactivatePrescription(
        _ prescriptionId: String,
        endDate: LocalDate?
    ) async throws(AppError) -> PrescriptionSaveOutcome {
        try await savePrescription {
            try await api.reactivatePrescription(prescriptionId: prescriptionId, endDate: endDate)
        }
    }

    public func deletePrescription(_ prescriptionId: String) async throws(AppError) {
        try await call { try await api.deletePrescription(prescriptionId: prescriptionId) }
    }

    private func savePrescription(_ body: () async throws -> Void) async throws(AppError) -> PrescriptionSaveOutcome {
        do {
            try await body()
            return .saved
        } catch ApiError.prescriptionAlreadyActive {
            return .alreadyActive
        } catch {
            throw AppError(error)
        }
    }

    private func save(_ body: () async throws -> Medication) async throws(AppError) -> MedicationSaveOutcome {
        do {
            return try await .saved(body())
        } catch ApiError.medicationNameDuplicated {
            return .duplicateName
        } catch {
            throw AppError(error)
        }
    }

    private func call<T>(_ body: () async throws -> T) async throws(AppError) -> T {
        do {
            return try await body()
        } catch {
            throw AppError(error)
        }
    }
}
