import Foundation
import Testing
@testable import YakCore

struct PrescriptionRepositoryTests {
    private let api = MockApiClient(clock: FixedClock(MockData.designTime))
    private let today = LocalDate(MockData.designTime)

    private var repository: MedicationRepository {
        MedicationRepository(api: api)
    }

    private func draft(
        repeat rule: RepeatRule = .daily,
        times: [(Int, Double)] = [(8, 1), (22, 1)],
        start: LocalDate? = nil,
        end: LocalDate? = nil
    ) -> PrescriptionDraft {
        PrescriptionDraft(
            repeat: rule,
            times: times.map { DoseTime(time: LocalTime(hour: $0.0, minute: 0), amount: $0.1) },
            startDate: start ?? today,
            endDate: end
        )
    }

    private func snapshot() async throws -> MedicationSnapshot {
        try await repository.load(familyId: MockData.ID.family, today: today)
    }

    @Test("처방을 걸면 지금 뒤의 시각만 오늘 복용이 된다(RX-12)")
    func createsOnlyLaterDoses() async throws {
        let outcome = try await repository.prescribe(
            petId: MockData.ID.kongi, medicationId: MockData.ID.apoquel, draft: draft()
        )
        #expect(outcome == .saved)
        let doses = try await api.doses(familyId: MockData.ID.family, date: today)
            .filter { $0.medicationId == MockData.ID.apoquel }
        #expect(doses.map { $0.scheduledAt } == [today.at(LocalTime(hour: 22, minute: 0))])
    }

    @Test("지난 시작일과 시작일보다 앞인 끝나는 날은 거절한다(RX-12, RX-13)")
    func rejectsPastDates() async {
        await #expect(throws: AppError.server) {
            try await repository.prescribe(
                petId: MockData.ID.kongi, medicationId: MockData.ID.apoquel,
                draft: draft(start: today.adding(days: -1))
            )
        }
        await #expect(throws: AppError.server) {
            try await repository.prescribe(
                petId: MockData.ID.kongi, medicationId: MockData.ID.apoquel,
                draft: draft(start: today.adding(days: 1), end: today)
            )
        }
    }

    @Test("다음에 먹일 날은 내일부터다(RX-14)")
    func nextDoseDateBoundary() async throws {
        for offset in [-1, 0] {
            await #expect(throws: AppError.server) {
                try await repository.updatePrescription(
                    prescriptionId: MockData.ID.rxKidney, draft: draft(repeat: .everyNDays(2)),
                    nextDoseDate: today.adding(days: offset)
                )
            }
        }
        try await repository.updatePrescription(
            prescriptionId: MockData.ID.rxKidney, draft: draft(repeat: .everyNDays(2)),
            nextDoseDate: today.adding(days: 1)
        )
    }

    @Test("며칠마다는 2일부터다(RX-11)", arguments: [(1, false), (2, true), (3, true)])
    func intervalBoundary(days: Int, allowed: Bool) async {
        let result = try? await repository.prescribe(
            petId: MockData.ID.kongi, medicationId: MockData.ID.apoquel, draft: draft(repeat: .everyNDays(days))
        )
        #expect((result == .saved) == allowed)
    }

    @Test("진행 중인 같은 약은 걸지 못한다(RX-17)")
    func duplicateOngoing() async throws {
        let outcome = try await repository.prescribe(
            petId: MockData.ID.kongi, medicationId: MockData.ID.heart, draft: draft()
        )
        #expect(outcome == .alreadyActive)
    }

    @Test("고친 시각과 양은 내일부터다(RX-14, D-160)")
    func updateAppliesTomorrow() async throws {
        try await repository.updatePrescription(
            prescriptionId: MockData.ID.rxKidney, draft: draft(times: [(21, 3)]), nextDoseDate: nil
        )
        let todays = try await api.doses(familyId: MockData.ID.family, date: today)
            .first { $0.id == MockData.ID.doseKidney }
        #expect(todays?.amount == 2)
        let tomorrows = try await api.doses(familyId: MockData.ID.family, date: today.adding(days: 1))
            .filter { $0.prescriptionId == MockData.ID.rxKidney }
        #expect(tomorrows.map { $0.amount } == [3])
    }

    @Test("끝내면 지난 시각의 복용은 남고 뒤의 복용은 없어진다(RX-21)")
    func endKeepsPast() async throws {
        try await repository.endPrescription(MockData.ID.rxKidney)
        let ids = try await api.doses(familyId: MockData.ID.family, date: today).map(\.id)
        #expect(!ids.contains(MockData.ID.doseKidney))
        #expect(ids.contains(MockData.ID.doseHeartAM))
        let ended = try await snapshot().prescription(MockData.ID.rxKidney)
        #expect(ended?.endedAt != nil)
    }

    @Test("다시 먹이면 내일이 시작일이고 지난 끝나는 날은 없다(RX-8, D-161)")
    func reactivate() async throws {
        let outcome = try await repository.reactivatePrescription(MockData.ID.rxHeartEnded, endDate: nil)
        #expect(outcome == .saved)
        let prescription = try await snapshot().prescription(MockData.ID.rxHeartEnded)
        #expect(prescription?.startDate == today.adding(days: 1))
        #expect(prescription?.endDate == nil)
        #expect(prescription?.endedAt == nil)
    }

    @Test("기록이 있는 처방은 삭제하지 못하고, 없는 처방은 삭제한다(RX-20)")
    func delete() async throws {
        let loaded = try await snapshot()
        #expect(loaded.prescription(MockData.ID.rxHeart)?.hasRecords == true)
        #expect(loaded.prescription(MockData.ID.rxKidney)?.hasRecords == false)
        await #expect(throws: AppError.conflict(.stale)) {
            try await repository.deletePrescription(MockData.ID.rxHeart)
        }
        try await repository.deletePrescription(MockData.ID.rxKidney)
        #expect(try await snapshot().prescription(MockData.ID.rxKidney) == nil)
    }

    @Test("오늘 먹인 약은 먹임이다(RX-12)")
    func handledToday() async throws {
        let loaded = try await snapshot()
        #expect(loaded.handledToday(petId: MockData.ID.bori, medicationId: MockData.ID.eyeDrop) == .given)
        #expect(loaded.handledToday(petId: MockData.ID.kongi, medicationId: MockData.ID.kidney) == nil)
    }

    @Test("매달 31일은 짧은 달의 마지막 날이다(RX-11)")
    func monthlyClamp() {
        let april = LocalDate(year: 2027, month: 4, day: 30)
        #expect(RepeatRule.monthlyDay(31).occurs(on: april, anchor: april))
        #expect(!RepeatRule.monthlyDay(31).occurs(on: april.adding(days: -1), anchor: april))
    }

    @Test("요일과 며칠마다의 먹이는 날(RX-11)")
    func weekdaysAndInterval() {
        let friday = LocalDate(year: 2026, month: 12, day: 4)
        #expect(RepeatRule.weekdays([.friday]).occurs(on: friday, anchor: friday))
        #expect(!RepeatRule.weekdays([.saturday]).occurs(on: friday, anchor: friday))
        #expect(RepeatRule.everyNDays(2).nextDate(from: friday.adding(days: 1), anchor: friday) == friday
            .adding(days: 2))
    }

    @Test("양은 0보다 크고 999.9 이하, 소수 첫째 자리까지다(RX-15)")
    func amounts() {
        #expect(PrescriptionRules.validate(amountText: "0.5") == .success(0.5))
        #expect(PrescriptionRules.validate(amountText: "0") == .failure(.init(.notPositive)))
        #expect(PrescriptionRules.validate(amountText: "1000") == .failure(.init(.tooLarge)))
        #expect(PrescriptionRules.validate(amountText: "0.25") == .failure(.init(.tooPrecise)))
        #expect(PrescriptionRules.stepped(0.5, up: false) == 0.5)
        #expect(PrescriptionRules.stepped(1, up: true) == 1.5)
        #expect(PrescriptionRules.isLateDoseTime(LocalTime(hour: 23, minute: 0)))
        #expect(!PrescriptionRules.isLateDoseTime(LocalTime(hour: 22, minute: 59)))
        #expect(PrescriptionRules.isLateDoseTime(LocalTime(hour: 23, minute: 1)))
        #expect(PrescriptionRules.validate(amountText: "999.8") == .success(999.8))
        #expect(PrescriptionRules.validate(amountText: "999.9") == .success(999.9))
        #expect(PrescriptionRules.validate(amountText: "1000.0") == .failure(.init(.tooLarge)))
    }
}
