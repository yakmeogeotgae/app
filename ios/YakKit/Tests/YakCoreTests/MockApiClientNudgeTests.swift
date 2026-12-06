import Foundation
import Testing
@testable import YakCore

struct MockApiClientNudgeTests {
    private typealias ID = MockData.ID

    // MARK: - 잔소리

    @Test("나를 뺀 구성원에게 잔소리를 보낸다 [#15 AC-19, NOTI-4]")
    func nudge() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let result = try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad, ID.mom], message: "약 주세요")

        #expect(result == NudgeResult(sentTo: [ID.dad, ID.mom], waiting: []))
    }

    @Test("10분 안에 받은 사람은 빼고 보내고 남은 초를 알려 준다. 다른 사람이 보내도 같다 [#15 AC-19, NOTI-16]")
    func nudgePartialCooldown() async throws {
        let clock = MutableClock(DesignTime.at(20, 5))
        let sister = MockApiClient(clock: clock, currentMemberId: ID.sister)
        _ = try await sister.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad], message: "약 주세요")
        clock.set(DesignTime.at(20, 14, 59))

        let result = try await sister.nudge(doseId: ID.doseEarDrop, recipientIds: [ID.dad, ID.mom], message: "약 주세요")

        #expect(result == NudgeResult(sentTo: [ID.mom], waiting: [NudgeWait(memberId: ID.dad, remainingSeconds: 1)]))
    }

    @Test("받는 사람이 모두 대기 중이면 429이고 사람마다 남은 초를 준다 [#15 AC-19, NOTI-16]")
    func nudgeAllCooldown() async throws {
        let clock = MutableClock(DesignTime.at(20, 5))
        let api = MockApiClient(clock: clock)
        _ = try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad, ID.mom], message: "약 주세요")
        clock.set(DesignTime.at(20, 10))

        await #expect(throws: ApiError.nudgeCooldown([
            NudgeWait(memberId: ID.dad, remainingSeconds: 300),
            NudgeWait(memberId: ID.mom, remainingSeconds: 300),
        ])) {
            try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad, ID.mom], message: "약 주세요")
        }

        clock.set(DesignTime.at(20, 15))
        let result = try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad], message: "약 주세요")
        #expect(result.sentTo == [ID.dad])
    }

    @Test("예정 시각 전의 복용에 잔소리를 보내면 409 그사이 바뀜이다 [#15 AC-20, NOTI-4]")
    func nudgeBeforeScheduled() async throws {
        let before = MockApiClient(clock: FixedClock(DesignTime.at(19, 59, 59)))
        await #expect(throws: ApiError.conflict(.stale)) {
            try await before.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad], message: "약 주세요")
        }

        let onTime = MockApiClient(clock: FixedClock(DesignTime.at(20, 0)))
        #expect(try await onTime.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad], message: "약 주세요")
            .sentTo == [ID.dad])
    }

    @Test("이미 먹였거나 건너뛴 복용에 잔소리를 보내면 409 그사이 바뀜이다 [#15 AC-20, NOTI-4]")
    func nudgeRecordedDose() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        try await api.simulateRecord(doseId: ID.doseEarDrop, by: ID.mom, kind: .skipped)

        await #expect(throws: ApiError.conflict(.stale)) {
            try await api.nudge(doseId: ID.doseHeartAM, recipientIds: [ID.dad], message: "약 주세요")
        }
        await #expect(throws: ApiError.conflict(.stale)) {
            try await api.nudge(doseId: ID.doseEarDrop, recipientIds: [ID.dad], message: "약 주세요")
        }
    }

    @Test("받는 사람에 나를 넣거나 아무도 고르지 않거나 가족이 아닌 사람이나 같은 사람을 두 번 넣으면 400이다 [#15 AC-21, NOTI-4]")
    func nudgeInvalidRecipients() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.badRequest) {
            try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.taepung, ID.dad], message: "약 주세요")
        }
        await #expect(throws: ApiError.badRequest) {
            try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [], message: "약 주세요")
        }
        await #expect(throws: ApiError.badRequest) {
            try await api.nudge(doseId: ID.doseHeartPM, recipientIds: ["member-none"], message: "약 주세요")
        }
        await #expect(throws: ApiError.badRequest) {
            try await api.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad, ID.dad], message: "약 주세요")
        }
    }

    // MARK: - 약 삭제

    @Test("가족장이 아닌 회원이 약을 삭제하면 403이다 [#15 AC-22, RX-18]")
    func deleteMedicationNotLeader() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.sister)

        await #expect(throws: ApiError.forbidden) { try await api.deleteMedication(medicationId: ID.apoquel) }
        #expect(try await api.medications(familyId: ID.family).count == 6)
    }

    @Test("가족장이 처방한 적이 없는 약을 삭제하면 목록에서 빠진다 [#15 AC-23, RX-19]")
    func deleteUnprescribedMedication() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        try await api.deleteMedication(medicationId: ID.apoquel)

        #expect(try await api.medications(familyId: ID.family).map(\.id).contains(ID.apoquel) == false)
        #expect(try await api.medications(familyId: ID.family).count == 5)
    }

    @Test("처방한 적이 있는 약을 삭제하면 409 그사이 바뀜이다 [#15 AC-23, RX-19]")
    func deletePrescribedMedication() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.conflict(.stale)) { try await api.deleteMedication(medicationId: ID.heart) }
        #expect(try await api.medications(familyId: ID.family).count == 6)
    }
}
