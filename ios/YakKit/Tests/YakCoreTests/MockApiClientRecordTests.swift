import Foundation
import Testing
@testable import YakCore

struct MockApiClientRecordTests {
    private typealias ID = MockData.ID

    private func dose(_ api: MockApiClient, _ id: String) async throws -> Dose {
        try #require(try await api.doses(familyId: ID.family, date: DesignTime.day).first { $0.id == id })
    }

    // MARK: - 먹였어요

    @Test("기록할 수 있는 복용을 먹였어요로 기록하면 먹임이 되고 누른 사람과 시각이 남는다 [#15 AC-13, DOSE-1·2]")
    func give() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let dose = try await api.give(doseId: ID.doseHeartPM, givenAt: nil)

        #expect(dose.status == .given)
        #expect(dose.recordedBy == ID.taepung)
        #expect(dose.recordedAt == DesignTime.now)
        #expect(dose.givenAt == nil)
        #expect(try await self.dose(api, ID.doseHeartPM) == dose)
    }

    @Test("실제 먹인 시각을 주면 그 값이 남는다 [#15 AC-13, DOSE-13]")
    func giveWithGivenAt() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let dose = try await api.give(doseId: ID.doseHeartPM, givenAt: DesignTime.at(20, 5))

        #expect(dose.givenAt == DesignTime.at(20, 5))
        #expect(dose.history.last?.givenAt == DesignTime.at(20, 5))
    }

    @Test("놓친 복용도 밤 12시 전에는 먹였어요로 기록한다 [#15 AC-13, DOSE-14]")
    func giveMissed() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let dose = try await api.give(doseId: ID.doseEarDrop, givenAt: nil)

        #expect(dose.status == .given)
    }

    @Test("실제 먹인 시각의 경계: 예정 1시간 전과 지금은 받고, 그 밖은 400이다 [#15 AC-16, DOSE-13]")
    func givenAtBoundaries() async throws {
        let earliest = DesignTime.at(19, 0) // 오후 8시 심장약의 1시간 전
        for (givenAt, accepted) in [
            (earliest.addingTimeInterval(-1), false), (earliest, true),
            (DesignTime.now, true), (DesignTime.now.addingTimeInterval(1), false),
        ] {
            let api = MockApiClient(clock: FixedClock(DesignTime.now))
            if accepted {
                let dose = try await api.give(doseId: ID.doseHeartPM, givenAt: givenAt)
                #expect(dose.givenAt == givenAt)
            } else {
                await #expect(throws: ApiError.badRequest) {
                    try await api.give(doseId: ID.doseHeartPM, givenAt: givenAt)
                }
                #expect(try await dose(api, ID.doseHeartPM).status == .pending)
            }
        }
    }

    @Test("다른 구성원이 먹인 복용을 기록하면 409 이미 기록됨이고 먼저 기록한 사람을 알려 준다 [#15 AC-14, DOSE-3·4]")
    func giveAlreadyGiven() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        let before = try await dose(api, ID.doseHeartAM)

        await #expect(throws: ApiError.conflict(.alreadyRecorded(DoseRecord(
            kind: .given, memberId: ID.mom, recordedAt: DesignTime.at(8, 3),
            givenAt: nil, skipReason: nil, canceledAt: nil
        )))) {
            try await api.give(doseId: ID.doseHeartAM, givenAt: nil)
        }
        #expect(try await dose(api, ID.doseHeartAM) == before)
    }

    @Test("그사이 다른 구성원이 건너뛴 복용을 기록하면 409 이미 기록됨이고 건너뜀을 알려 준다 [#15 AC-14, DOSE-3·4]")
    func giveAfterOtherSkipped() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        try await api.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .skipped)

        await #expect(throws: ApiError.conflict(.alreadyRecorded(DoseRecord(
            kind: .skipped, memberId: ID.sister, recordedAt: DesignTime.now,
            givenAt: nil, skipReason: nil, canceledAt: nil
        )))) {
            try await api.give(doseId: ID.doseHeartPM, givenAt: nil)
        }
        #expect(try await dose(api, ID.doseHeartPM).recordedBy == ID.sister)
    }

    @Test("기록할 수 있는 때 밖에서 기록하면 409 그사이 바뀜이다 [#15 AC-15, DOSE-12·14]")
    func giveOutsideWindow() async throws {
        // 오후 10시 신장 영양제는 오후 9시부터 기록한다
        let early = MockApiClient(clock: FixedClock(DesignTime.at(20, 59, 59)))
        await #expect(throws: ApiError.conflict(.stale)) { try await early.give(doseId: ID.doseKidney, givenAt: nil) }

        let onTime = MockApiClient(clock: FixedClock(DesignTime.at(21, 0)))
        #expect(try await onTime.give(doseId: ID.doseKidney, givenAt: nil).status == .given)

        // 밤 12시가 지나면 놓친 복용도 기록하지 못한다. 목의 시드는 만든 날의 복용이라 시계를 뒤에 옮긴다.
        let clock = MutableClock(DesignTime.now)
        let midnight = MockApiClient(clock: clock)
        clock.set(DesignTime.day.adding(days: 1).startOfDay)
        await #expect(throws: ApiError.conflict(.stale)) {
            try await midnight.give(doseId: ID.doseEarDrop, givenAt: nil)
        }
    }

    @Test("이미 기록된 복용에 다른 구성원의 기록을 흉내 내면 409 이미 기록됨이고 기록은 하나다 [DOSE-3]")
    func simulateRecordOnRecordedDose() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.conflict(.alreadyRecorded(DoseRecord(
            kind: .given, memberId: ID.mom, recordedAt: DesignTime.at(8, 3),
            givenAt: nil, skipReason: nil, canceledAt: nil
        )))) {
            try await api.simulateRecord(doseId: ID.doseHeartAM, by: ID.dad, kind: .given)
        }
        #expect(try await dose(api, ID.doseHeartAM).history.count == 1)
    }

    // MARK: - 건너뛰기

    @Test("건너뛰면 건너뜀이 되고 사유가 남는다 [#15 AC-17, DOSE-15]")
    func skip() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let dose = try await api.skip(doseId: ID.doseKidney, reason: "병원에서 쉬래요")

        #expect(dose.status == .skipped)
        #expect(dose.recordedBy == ID.taepung)
        #expect(dose.skipReason == "병원에서 쉬래요")
    }

    @Test("이미 먹인 복용을 건너뛰면 409 이미 기록됨이다 [#15 AC-14, DOSE-3]")
    func skipAlreadyGiven() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.conflict(.alreadyRecorded(DoseRecord(
            kind: .given, memberId: ID.sister, recordedAt: DesignTime.at(13, 10),
            givenAt: nil, skipReason: nil, canceledAt: nil
        )))) {
            try await api.skip(doseId: ID.doseJoint, reason: nil)
        }
    }

    @Test("예정한 날 전이나 밤 12시 뒤에 건너뛰면 409 그사이 바뀜이다 [#15 AC-15, DOSE-15]")
    func skipOutsideDay() async throws {
        // 목의 시드는 만든 날의 복용이라 시계를 뒤에 옮긴다.
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)

        clock.set(DesignTime.day.startOfDay.addingTimeInterval(-1))
        await #expect(throws: ApiError.conflict(.stale)) { try await api.skip(doseId: ID.doseKidney, reason: nil) }

        clock.set(DesignTime.day.adding(days: 1).startOfDay)
        await #expect(throws: ApiError.conflict(.stale)) { try await api.skip(doseId: ID.doseKidney, reason: nil) }

        clock.set(DesignTime.day.startOfDay)
        #expect(try await api.skip(doseId: ID.doseKidney, reason: nil).status == .skipped)
    }

    // MARK: - 취소

    @Test("내 기록을 놓침의 경계 전에 취소하면 아직 먹이지 않음이 되고 흔적이 남는다 [#15 AC-17, DOSE-7·8]")
    func cancelBeforeMissed() async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        _ = try await api.give(doseId: ID.doseHeartPM, givenAt: nil)
        clock.set(DesignTime.at(21, 0, 59))

        let dose = try await api.cancelRecord(doseId: ID.doseHeartPM)

        #expect(dose.status == .pending)
        #expect(dose.recordedBy == nil)
        #expect(dose.recordedAt == nil)
        #expect(dose.history.count == 1)
        #expect(dose.history[0].canceledAt == DesignTime.at(21, 0, 59))
    }

    @Test("내 기록을 놓침의 경계 뒤에 취소하면 놓침이 되고 다시 기록할 수 있다 [#15 AC-17, DOSE-8]")
    func cancelAfterMissedThenRecordAgain() async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        _ = try await api.skip(doseId: ID.doseHeartPM, reason: nil)
        clock.set(DesignTime.at(21, 1))

        let canceled = try await api.cancelRecord(doseId: ID.doseHeartPM)
        let again = try await api.give(doseId: ID.doseHeartPM, givenAt: nil)

        #expect(canceled.status == .missed)
        #expect(again.status == .given)
        #expect(again.history.count == 2)
    }

    @Test("다른 구성원의 기록을 취소하면 가족장이어도 403이다 [#15 AC-18, DOSE-7]")
    func cancelOthersRecord() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.forbidden) { try await api.cancelRecord(doseId: ID.doseJoint) }
        #expect(try await dose(api, ID.doseJoint).status == .given)
    }

    @Test("밤 12시가 지나면 내 기록도 취소하지 못하고 409 그사이 바뀜이다 [#15 AC-15, DOSE-7]")
    func cancelAfterMidnight() async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        _ = try await api.give(doseId: ID.doseHeartPM, givenAt: nil)
        clock.set(DesignTime.day.adding(days: 1).startOfDay)

        await #expect(throws: ApiError.conflict(.stale)) { try await api.cancelRecord(doseId: ID.doseHeartPM) }
    }

    @Test("기록이 없는 복용을 취소하면 409 그사이 바뀜이다 [#15 AC-15]")
    func cancelWithoutRecord() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.conflict(.stale)) { try await api.cancelRecord(doseId: ID.doseHeartPM) }
    }

    @Test("기록을 취소한 복용은 처방을 끝내면 앞으로의 복용에서 빠진다 [#152, D-158, RX-21]")
    func endRemovesCanceledDose() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.at(21, 0)))
        // 오후 10시 신장 영양제를 1시간 전에 기록했다가 취소한다.
        let kidney = try await api.give(doseId: ID.doseKidney, givenAt: nil)
        _ = try await api.cancelRecord(doseId: ID.doseKidney)

        try await api.endPrescription(prescriptionId: kidney.prescriptionId)

        let doses = try await api.doses(familyId: ID.family, date: DesignTime.day)
        #expect(!doses.contains { $0.id == ID.doseKidney })
    }

    @Test("기록을 취소한 복용은 처방을 고치면 새 시각의 복용으로 바뀐다 [#152, D-158, RX-14]")
    func updateRemovesCanceledDose() async throws {
        let clock = MutableClock(DesignTime.at(21, 0))
        let api = MockApiClient(clock: clock)
        let kidney = try await api.give(doseId: ID.doseKidney, givenAt: nil)
        _ = try await api.cancelRecord(doseId: ID.doseKidney)
        // 전날로 옮겨, 취소한 기록이 있는 복용을 내일의 복용으로 만든다.
        clock.set(DesignTime.at(21, 0).addingTimeInterval(-86400))

        _ = try await api.updatePrescription(
            prescriptionId: kidney.prescriptionId,
            draft: PrescriptionDraft(
                repeat: .daily, times: [DoseTime(time: LocalTime(hour: 21, minute: 3), amount: 1)],
                startDate: DesignTime.day, endDate: nil
            ),
            nextDoseDate: nil
        )

        let doses = try await api.doses(familyId: ID.family, date: DesignTime.day)
        #expect(!doses.contains { $0.id == ID.doseKidney })
    }
}
