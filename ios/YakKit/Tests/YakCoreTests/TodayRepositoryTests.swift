import Foundation
import Testing
@testable import YakCore

struct TodayRepositoryTests {
    private typealias ID = MockData.ID

    private func repository(_ scenario: MockScenario, at time: LocalTime) -> (TodayRepository, MockApiClient, Date) {
        let now = DesignTime.day.at(time)
        let api = MockApiClient(clock: FixedClock(now), scenario: scenario)
        return (TodayRepository(api: api), api, now)
    }

    private var kongine: Family {
        get async throws {
            try #require(await MockApiClient().families().first { $0.id == ID.family })
        }
    }

    @Test("시안 시나리오의 오늘은 복용 6개이고 오전 8시·낮 1시만 먹임이다 [#21 AC-1, App-2-Home]")
    func designScenario() async throws {
        let (repository, _, now) = repository(.design, at: LocalTime(hour: 20, minute: 10))

        let snapshot = try await repository.load(family: kongine, now: now)

        #expect(snapshot.day == DesignTime.day)
        #expect(snapshot.doses.map(\.status) == [.given, .given, .given, .missed, .pending, .pending])
        #expect(snapshot.meId == ID.taepung)
        #expect(snapshot.members.map(\.id).contains(ID.mom))
        #expect(snapshot.pets.map(\.id).contains(ID.bori))
    }

    @Test("놓침 시나리오는 오전 9:05에 기록이 없고 오전 8시 둘이 놓침이다 [#21 AC-10, C1-HomeMissed, DOSE-5]")
    func missedScenario() async throws {
        let (repository, _, now) = repository(.missed, at: MockScenario.missed.startTime)

        let snapshot = try await repository.load(family: kongine, now: now)

        #expect(snapshot.doses.map(\.status) == [.missed, .missed, .pending, .pending, .pending, .pending])
    }

    @Test("내일의 복용은 매일 처방만 있고 첫 약은 오전 8시다 [#21 AC-25, H4-AllDone]")
    func tomorrowDoses() async throws {
        let (repository, _, now) = repository(.allDone, at: MockScenario.allDone.startTime)

        let snapshot = try await repository.load(family: kongine, now: now)

        #expect(snapshot.doses.allSatisfy { $0.status == .given })
        #expect(snapshot.tomorrowDoses.count == 5)
        #expect(snapshot.tomorrowDoses.first?.scheduledAt == DesignTime.day.adding(days: 1).at(LocalTime(
            hour: 8,
            minute: 0
        )))
        #expect(!snapshot.tomorrowDoses.contains { $0.medicationId == ID.earDrop })
    }

    @Test("밤 11시 이후 시나리오는 내일 오전 0:30 갑상선약이 있다 [#21 AC-24, H5-LateNight]")
    func lateNightScenario() async throws {
        let (repository, _, now) = repository(.lateNight, at: MockScenario.lateNight.startTime)

        let snapshot = try await repository.load(family: kongine, now: now)

        let first = try #require(snapshot.tomorrowDoses.first)
        #expect(first.id == ID.doseThyroid)
        #expect(first.scheduledAt == DesignTime.day.adding(days: 1).at(LocalTime(hour: 0, minute: 30)))
        #expect(snapshot.medications.contains { $0.id == ID.thyroid && $0.name == "갑상선약" })
        #expect(snapshot.doses.count == 6)
    }

    @Test("먹였어요는 내 기록을 남긴다 [#21 AC-11, DOSE-2]")
    func give() async throws {
        let (repository, _, _) = repository(.design, at: LocalTime(hour: 20, minute: 10))

        let dose = try await repository.give(doseId: ID.doseHeartPM)

        #expect(dose.status == .given)
        #expect(dose.recordedBy == ID.taepung)
    }

    @Test("이미 기록된 복용을 먹였어요 하면 409 이미 기록됨이다 [#21 AC-16, DOSE-3]")
    func giveConflict() async throws {
        let (repository, api, _) = repository(.design, at: LocalTime(hour: 20, minute: 10))
        try await api.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)

        let error = await #expect(throws: AppError.self) { try await repository.give(doseId: ID.doseHeartPM) }

        guard case .conflict(.alreadyRecorded) = error else {
            Issue.record("409 이미 기록됨이 아니다: \(String(describing: error))")
            return
        }
    }

    @Test("되돌리기는 내 기록을 취소하고, 놓침 경계 앞이면 기록 전 상태다 [#21 AC-14, DOSE-7, DOSE-8]")
    func cancel() async throws {
        let (repository, _, _) = repository(.design, at: LocalTime(hour: 20, minute: 10))
        _ = try await repository.give(doseId: ID.doseHeartPM)

        let dose = try await repository.cancel(doseId: ID.doseHeartPM)

        #expect(dose.status == .pending)
        #expect(dose.activeRecord == nil)
        #expect(dose.history.count == 1)
    }

    @Test("다른 구성원의 기록은 되돌리지 못하고 403이다 [#21 AC-17, DOSE-7]")
    func cancelOthers() async throws {
        let (repository, _, _) = repository(.design, at: LocalTime(hour: 20, minute: 10))

        await #expect(throws: AppError.forbidden) { try await repository.cancel(doseId: ID.doseHeartAM) }
    }
}
