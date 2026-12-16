import Foundation
import Testing
@testable import YakCore

private typealias ID = MockData.ID

struct MockApiClientConflictTests {
    private let clock = FixedClock(MockData.designTime)

    @Test("동시 기록 시나리오는 불러올 때 기록이 없고, 누르면 누나의 기록으로 409다 [#22 AC-17, AC-18]", arguments: [
        (MockScenario.conflictGiven, DoseRecordKind.given),
        (MockScenario.conflictSkipped, DoseRecordKind.skipped),
    ])
    func conflict(scenario: MockScenario, kind: DoseRecordKind) async throws {
        let api = MockApiClient(clock: clock, scenario: scenario)
        let today = LocalDate(clock.now)
        let before = try await api.doses(familyId: ID.family, date: today)
        let dose = try #require(before.first { $0.activeRecord == nil && TimeRules.canRecord(
            scheduledAt: $0.scheduledAt,
            now: clock.now
        ) })

        await #expect {
            _ = try await TodayRepository(api: api).give(doseId: dose.id)
        } throws: { error in
            guard case let AppError.conflict(.alreadyRecorded(record)) = error else { return false }
            return record.kind == kind && record.memberId == ID.sister
        }
        let after = try await api.doses(familyId: ID.family, date: today)
        #expect(after.first { $0.id == dose.id }?.activeRecord?.memberId == ID.sister)
    }

    @Test("건너뛰기는 사유를 남긴다 [#22 AC-8]")
    func skipReason() async throws {
        let api = MockApiClient(clock: clock)
        let doses = try await api.doses(familyId: ID.family, date: LocalDate(clock.now))
        let dose = try #require(doses.first { $0.activeRecord == nil })

        let skipped = try await TodayRepository(api: api).skip(doseId: dose.id, reason: "병원에서 쉬래요")

        #expect(skipped.status == .skipped)
        #expect(skipped.activeRecord?.skipReason == "병원에서 쉬래요")
    }
}
