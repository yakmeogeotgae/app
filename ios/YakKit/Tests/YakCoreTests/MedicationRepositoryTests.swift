import Foundation
import Testing
@testable import YakCore

struct MedicationRepositoryTests {
    private let api = MockApiClient(clock: FixedClock(MockData.designTime))

    private var repository: MedicationRepository {
        MedicationRepository(api: api)
    }

    @Test("이름은 앞뒤와 연속한 띄어쓰기를 줄여 저장한다(RX-16)")
    func normalizesName() async throws {
        let outcome = try await repository.create(
            familyId: MockData.ID.family, name: "  피부   연고 ", unit: .times, memo: ""
        )
        guard case let .saved(medication) = outcome else {
            Issue.record("저장되지 않았다")
            return
        }
        #expect(medication.name == "피부 연고")
        #expect(medication.memo == nil)
    }

    @Test("영문 대소문자만 다른 이름은 같은 이름이다(RX-16)")
    func duplicateIgnoresCase() async throws {
        let outcome = try await repository.create(
            familyId: MockData.ID.family, name: "아포퀠 5.4MG", unit: .tablet, memo: ""
        )
        #expect(outcome == .duplicateName)
    }

    @Test("처방한 적이 있는 약은 메모만 바꾼다(RX-22)")
    func prescribedMedicationKeepsNameAndUnit() async throws {
        _ = try await repository.update(medicationId: MockData.ID.heart, name: "심장약", unit: .tablet, memo: "새 메모")
        await #expect(throws: AppError.conflict(.stale)) {
            try await repository.update(medicationId: MockData.ID.heart, name: "심장약", unit: .ml, memo: "")
        }
    }

    @Test("처방한 적 없는 약은 자기 이름 그대로 단위를 바꾼다(RX-22)")
    func unprescribedMedicationChangesUnit() async throws {
        let outcome = try await repository.update(
            medicationId: MockData.ID.apoquel, name: "아포퀠 5.4mg", unit: .capsule, memo: ""
        )
        guard case let .saved(medication) = outcome else {
            Issue.record("저장되지 않았다")
            return
        }
        #expect(medication.unit == .capsule)
    }

    @Test("끝난 처방과 별이 된 반려동물의 처방은 먹이는 중이 아니다(RX-6, PET-6)")
    func activePrescriptions() async throws {
        let snapshot = try await repository.load(familyId: MockData.ID.family, today: LocalDate(MockData.designTime))
        let today = LocalDate(MockData.designTime)
        let active = snapshot.prescriptions.filter { snapshot.isActive($0, today: today) }
        #expect(!active.contains { $0.id == MockData.ID.rxHeartEnded })
        #expect(active.contains { $0.medicationId == MockData.ID.heart })
        #expect(snapshot.isPrescribed(MockData.ID.heart))
        #expect(!snapshot.isPrescribed(MockData.ID.apoquel))
        #expect(snapshot.isLeader)
    }

    @Test("이름의 규칙(RX-16)")
    func nameRules() {
        #expect(MedicationRules.validate(name: "   ") == .empty)
        #expect(MedicationRules.validate(name: "약\n이름") == .controlCharacter)
        #expect(MedicationRules.validate(name: String(repeating: "가", count: 31)) == .tooLong)
        #expect(MedicationRules.validate(name: "아포퀠 5.4mg") == nil)
    }

    @Test("끝나는 날이 오늘이거나 그 뒤면 먹이는 중이다(RX-13)", arguments: [(3, false), (4, true), (5, true)])
    func endDateBoundary(day: Int, active: Bool) {
        let prescription = prescription(endDate: LocalDate(year: 2026, month: 12, day: day))
        let snapshot = snapshot(starredAt: nil, prescription: prescription)

        #expect(snapshot.isActive(prescription, today: LocalDate(year: 2026, month: 12, day: 4)) == active)
    }

    @Test("별이 된 반려동물의 처방은 먹이는 중이 아니다(PET-6)")
    func starredPet() {
        let prescription = prescription(endDate: nil)
        let snapshot = snapshot(starredAt: MockData.designTime, prescription: prescription)

        #expect(!snapshot.isActive(prescription, today: LocalDate(MockData.designTime)))
    }

    private func prescription(endDate: LocalDate?) -> Prescription {
        Prescription(
            id: "rx", petId: "pet", medicationId: "med", repeat: .daily, times: [],
            startDate: LocalDate(year: 2026, month: 11, day: 1), endDate: endDate, endedAt: nil
        )
    }

    private func snapshot(starredAt: Date?, prescription: Prescription) -> MedicationSnapshot {
        let pet = Pet(id: "pet", familyId: "f", species: .dog, name: "콩이", icon: "dog1", starredAt: starredAt)
        return MedicationSnapshot(medications: [], prescriptions: [prescription], pets: [pet], isLeader: true)
    }
}
