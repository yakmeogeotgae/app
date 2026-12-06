import Foundation

/// 백엔드가 준비되기 전의 ApiClient. 서버의 판정을 `TimeRules`로 흉내 낸다.
/// 시드는 `MockData`(콩이네)이고, 409·429·403·404·400을 실제와 같은 조건에서 낸다.
public actor MockApiClient: ApiClient {
    private let clock: AppClock
    private let currentMemberId: String
    private var seed: MockData.Seed
    /// 받는 사람마다 마지막으로 잔소리를 받은 시각(NOTI-16). 목은 가족이 하나다.
    private var lastNudgeReceivedAt: [String: Date] = [:]

    /// - Parameters:
    ///   - clock: 기본은 기기 시계. 시안을 재현하려면 `FixedClock(MockData.designTime)`
    ///   - currentMemberId: 로그인한 회원. 기본은 가족장 태풍
    public init(clock: AppClock = SystemClock(), currentMemberId: String = MockData.ID.taepung) {
        self.clock = clock
        self.currentMemberId = currentMemberId
        seed = MockData.seed(now: clock.now)
    }

    // MARK: - 읽기

    public func me() throws -> Member {
        guard let me = seed.members.first(where: { $0.id == currentMemberId }) else { throw ApiError.unauthorized }
        return me
    }

    public func families() throws -> [Family] {
        [seed.family]
    }

    public func pets(familyId: String) throws -> [Pet] {
        try requireFamily(familyId)
        return seed.pets
    }

    public func medications(familyId: String) throws -> [Medication] {
        try requireFamily(familyId)
        return seed.medications
    }

    public func prescriptions(familyId: String) throws -> [Prescription] {
        try requireFamily(familyId)
        return seed.prescriptions
    }

    public func doses(familyId: String, date: LocalDate) throws -> [Dose] {
        try requireFamily(familyId)
        let now = clock.now
        return seed.doses
            .filter { LocalDate($0.scheduledAt) == date }
            .sorted { $0.scheduledAt < $1.scheduledAt }
            .map { withCurrentStatus($0, now: now) }
    }

    public func invite(familyId: String) throws -> Invite? {
        try requireFamily(familyId)
        return seed.invite
    }

    // MARK: - 기록

    public func give(doseId: String, givenAt: Date?) throws -> Dose {
        let (index, dose) = try findDose(doseId)
        let now = clock.now
        if let record = dose.activeRecord {
            throw ApiError.conflict(.alreadyRecorded(record))
        }
        guard TimeRules.canRecord(scheduledAt: dose.scheduledAt, now: now) else { throw ApiError.conflict(.stale) }
        if let givenAt {
            guard let range = TimeRules.givenTimeRange(scheduledAt: dose.scheduledAt, now: now), range.contains(givenAt)
            else { throw ApiError.badRequest }
        }
        let record = DoseRecord(
            kind: .given,
            memberId: currentMemberId,
            recordedAt: now,
            givenAt: givenAt,
            skipReason: nil,
            canceledAt: nil
        )
        return store(dose.recording(record), at: index)
    }

    public func skip(doseId: String, reason: String?) throws -> Dose {
        let (index, dose) = try findDose(doseId)
        let now = clock.now
        if let record = dose.activeRecord {
            throw ApiError.conflict(.alreadyRecorded(record))
        }
        guard TimeRules.canSkip(scheduledAt: dose.scheduledAt, now: now) else { throw ApiError.conflict(.stale) }
        let record = DoseRecord(
            kind: .skipped,
            memberId: currentMemberId,
            recordedAt: now,
            givenAt: nil,
            skipReason: reason,
            canceledAt: nil
        )
        return store(dose.recording(record), at: index)
    }

    public func cancelRecord(doseId: String) throws -> Dose {
        let (index, dose) = try findDose(doseId)
        let now = clock.now
        guard let record = dose.activeRecord else { throw ApiError.conflict(.stale) }
        guard record.memberId == currentMemberId else { throw ApiError.forbidden }
        guard TimeRules.canCancel(scheduledAt: dose.scheduledAt, now: now, isRecorder: true) else {
            throw ApiError.conflict(.stale)
        }
        let status = TimeRules.statusAfterCancel(scheduledAt: dose.scheduledAt, canceledAt: now)
        return store(dose.cancelingActiveRecord(at: now, status: status), at: index)
    }

    // MARK: - 잔소리

    public func nudge(doseId: String, recipientIds: [String], message _: String) throws -> NudgeResult {
        let (_, dose) = try findDose(doseId)
        let now = clock.now
        let memberIds = Set(seed.family.members.map(\.id))
        guard !recipientIds.isEmpty, Set(recipientIds).count == recipientIds.count,
              recipientIds.allSatisfy({ memberIds.contains($0) && $0 != currentMemberId })
        else { throw ApiError.badRequest }
        guard dose.activeRecord == nil, TimeRules.canNudge(scheduledAt: dose.scheduledAt, now: now) else {
            throw ApiError.conflict(.stale)
        }

        var sentTo: [String] = []
        var waiting: [NudgeWait] = []
        for id in recipientIds {
            let seconds = TimeRules.nudgeWaitSeconds(lastReceivedAt: lastNudgeReceivedAt[id], now: now)
            if seconds > 0 {
                waiting.append(NudgeWait(memberId: id, remainingSeconds: seconds))
            } else {
                sentTo.append(id)
            }
        }
        guard !sentTo.isEmpty else { throw ApiError.nudgeCooldown(waiting) }
        for id in sentTo {
            lastNudgeReceivedAt[id] = now
        }
        return NudgeResult(sentTo: sentTo, waiting: waiting)
    }

    // MARK: - 약

    public func deleteMedication(medicationId: String) throws {
        guard let index = seed.medications.firstIndex(where: { $0.id == medicationId }) else { throw ApiError.notFound }
        guard currentMemberId == seed.family.leaderId else { throw ApiError.forbidden }
        guard !seed.prescriptions.contains(where: { $0.medicationId == medicationId }) else {
            throw ApiError.conflict(.stale)
        }
        seed.medications.remove(at: index)
    }

    // MARK: - 테스트와 디버그

    /// 다른 구성원이 지금 이 복용을 먼저 기록한 것처럼 만든다. 동시 기록(DOSE-3)을 재현한다.
    /// 이미 기록이 있으면 409 이미 기록됨이다. 기록은 많아야 하나다(R-MED-11).
    public func simulateRecord(doseId: String, by memberId: String, kind: DoseRecordKind) throws {
        let (index, dose) = try findDose(doseId)
        if let record = dose.activeRecord {
            throw ApiError.conflict(.alreadyRecorded(record))
        }
        let record = DoseRecord(
            kind: kind,
            memberId: memberId,
            recordedAt: clock.now,
            givenAt: nil,
            skipReason: nil,
            canceledAt: nil
        )
        _ = store(dose.recording(record), at: index)
    }

    // MARK: - 내부

    private func requireFamily(_ familyId: String) throws {
        guard familyId == seed.family.id else { throw ApiError.notFound }
    }

    private func findDose(_ doseId: String) throws -> (Int, Dose) {
        guard let index = seed.doses.firstIndex(where: { $0.id == doseId }) else { throw ApiError.notFound }
        return (index, withCurrentStatus(seed.doses[index], now: clock.now))
    }

    private func store(_ dose: Dose, at index: Int) -> Dose {
        seed.doses[index] = dose
        return dose
    }

    /// 기록이 없는 복용의 상태는 지금 시각이 정한다(DOSE-5, R-MED-16).
    private func withCurrentStatus(_ dose: Dose, now: Date) -> Dose {
        guard dose.activeRecord == nil else { return dose }
        return dose.replacing(
            status: TimeRules.unrecordedStatus(scheduledAt: dose.scheduledAt, now: now),
            history: dose.history
        )
    }
}

private extension Dose {
    func recording(_ record: DoseRecord) -> Dose {
        Dose(
            id: id, prescriptionId: prescriptionId, petId: petId, medicationId: medicationId,
            scheduledAt: scheduledAt, amount: amount,
            status: record.kind == .given ? .given : .skipped,
            recordedBy: record.memberId, recordedAt: record.recordedAt,
            givenAt: record.givenAt, skipReason: record.skipReason,
            history: history + [record]
        )
    }

    func cancelingActiveRecord(at canceledAt: Date, status: DoseStatus) -> Dose {
        let history = history.map { record in
            guard record.canceledAt == nil else { return record }
            return DoseRecord(
                kind: record.kind,
                memberId: record.memberId,
                recordedAt: record.recordedAt,
                givenAt: record.givenAt,
                skipReason: record.skipReason,
                canceledAt: canceledAt
            )
        }
        return replacing(status: status, history: history)
    }

    /// 기록이 없는 상태로 바꾼다.
    func replacing(status: DoseStatus, history: [DoseRecord]) -> Dose {
        Dose(
            id: id, prescriptionId: prescriptionId, petId: petId, medicationId: medicationId,
            scheduledAt: scheduledAt, amount: amount, status: status,
            recordedBy: nil, recordedAt: nil, givenAt: nil, skipReason: nil, history: history
        )
    }
}
