import Foundation

/// 목이 받은 기기 토큰 등록
public struct RegisteredDevice: Sendable, Equatable {
    public let refreshToken: String
    public let deviceToken: String

    public init(refreshToken: String, deviceToken: String) {
        self.refreshToken = refreshToken
        self.deviceToken = deviceToken
    }
}

/// 백엔드가 준비되기 전의 ApiClient. 서버의 판정을 `TimeRules`로 흉내 낸다.
/// 시드는 `MockData`(콩이네, 자취방, 본가)이고, 409·429·403·404·400을 실제와 같은 조건에서 낸다.
public actor MockApiClient: ApiClient {
    public nonisolated let sessionExpiry = SessionExpiry()
    private let clock: AppClock
    /// 디버그 상황: 로그인 만료와 앱 안내
    private var isSessionExpired = false
    private var notice = AppNotice()
    private var currentMemberId: String
    /// 로그인하는 소셜 계정이 이미 회원인지
    private var socialAccountSignedUp: Bool
    /// 가입으로 생긴 회원. 속한 가족이 없다
    private var signedUpMember: Member?
    /// 정하면 로그인, 가입, 가족 읽기가 이 오류를 던진다. 오프라인과 5xx를 재현한다
    private var simulatedFailure: (any Error)?
    /// 정하면 가족 읽기만 이 오류를 던진다. 로그인 뒤 갈 곳을 정하지 못한 경우를 재현한다
    private var simulatedFamiliesFailure: (any Error)?
    private var seed: MockData.Seed
    private let scenario: MockScenario
    /// 받는 사람마다 마지막으로 잔소리를 받은 시각(NOTI-16). 목은 가족이 하나다.
    private var lastNudgeReceivedAt: [String: Date] = [:]
    /// 회원별 확인하지 않은 내보내짐 안내(NOTI-6)
    private var notices: [String: [RemovalNotice]] = [:]
    /// 회원별 최근 틀린 코드 입력 시각과 풀리는 시각(FAM-21, 백엔드 spec 63)
    private var inviteFailures: [String: [Date]] = [:]
    private var inviteBlockedUntil: [String: Date] = [:]
    /// 새로 만든 가족과 반려동물의 번호
    private var nextId = 1
    /// 탈퇴한 회원. 그 뒤의 요청은 `me`가 401, 그 밖은 404다(백엔드 spec 20 AC-5)
    private var withdrawn: Set<String> = []
    /// 테스트가 요청 횟수를 확인한다(spec #34 AC-11·AC-14)
    public private(set) var updateProfileCount = 0
    public private(set) var logoutTokens: [String] = []
    public private(set) var registeredDevices: [RegisteredDevice] = []
    /// 테스트가 탈퇴 요청에 담긴 Apple 값을 확인한다(spec #42 AC-7)
    public private(set) var withdrawnApple: AppleCredential?

    /// - Parameters:
    ///   - clock: 기본은 기기 시계. 시안을 재현하려면 `FixedClock(MockData.designTime)`
    ///   - currentMemberId: 로그인한 회원. 기본은 가족장 태풍
    ///   - socialAccountSignedUp: 로그인하는 소셜 계정이 이미 회원인지. `false`면 로그인이 가입을 요구한다
    ///   - scenario: 오늘 복용의 시작 상태(#21)
    public init(
        clock: AppClock = SystemClock(),
        currentMemberId: String = MockData.ID.taepung,
        socialAccountSignedUp: Bool = true,
        failure: (any Error)? = nil,
        scenario: MockScenario = .design
    ) {
        self.clock = clock
        self.currentMemberId = currentMemberId
        self.socialAccountSignedUp = socialAccountSignedUp
        simulatedFailure = failure
        seed = MockData.seed(now: clock.now, scenario: scenario)
        self.scenario = scenario
        // C2 시안: 아빠는 4분 전에 받아서 6분이 남았다
        if scenario == .nudgeWaiting {
            lastNudgeReceivedAt[MockData.ID.dad] = clock.now.addingTimeInterval(-240)
        }
    }

    // MARK: - 상황 (#37)

    /// 다시 로그인하기 전까지 읽기와 가족·약 쓰기가 401이다. 기록 요청은 그대로다
    public func simulateSessionExpiry() async {
        isSessionExpired = true
        await sessionExpiry.expire()
    }

    public func simulateSignedUpAccount() {
        socialAccountSignedUp = true
    }

    public func simulateNotice(_ notice: AppNotice) {
        self.notice = notice
    }

    public func appNotice() throws -> AppNotice {
        if let simulatedFailure {
            throw simulatedFailure
        }
        return notice
    }

    // MARK: - 로그인과 가입

    public func login(provider _: SocialProvider, providerToken _: String) async throws -> LoginResult {
        if let simulatedFailure {
            throw simulatedFailure
        }
        isSessionExpired = false
        await sessionExpiry.clear()
        return socialAccountSignedUp ? .signedIn(Self.mockTokens(for: currentMemberId)) : .needsSignup
    }

    /// 서버와 같은 규칙으로 검사한다(MEM-7, MEM-8, MEM-11, MEM-13, 백엔드 spec 15).
    public func signup(_ request: SignupRequest) throws -> SignupResult {
        if let simulatedFailure {
            throw simulatedFailure
        }
        guard request.termsAgreed, request.privacyAgreed, request.ageConfirmed,
              NicknameRules.validate(request.nickname) == nil,
              ProfileIcons.all.contains(request.profileIcon)
        else { throw ApiError.badRequest }
        guard !socialAccountSignedUp else { throw ApiError.alreadySignedUp }
        let member = Member(
            id: MockData.ID.newMember,
            nickname: NicknameRules.normalize(request.nickname),
            icon: request.profileIcon
        )
        signedUpMember = member
        currentMemberId = member.id
        socialAccountSignedUp = true
        return SignupResult(tokens: Self.mockTokens(for: member.id), member: member)
    }

    // MARK: - 읽기

    public func me() throws -> Member {
        try failIfSimulated()
        guard !withdrawn.contains(currentMemberId) else { throw ApiError.unauthorized }
        if let signedUpMember, signedUpMember.id == currentMemberId {
            return signedUpMember
        }
        guard let me = seed.members.first(where: { $0.id == currentMemberId }) else { throw ApiError.unauthorized }
        return me
    }

    /// 지금 회원이 속한 가족. 가입한 직후의 회원은 없다. 모르는 회원이면 401이다.
    public func families() throws -> [Family] {
        if let failure = simulatedFailure ?? simulatedFamiliesFailure {
            throw failure
        }
        _ = try me()
        return seed.families.filter(isMine)
    }

    public func pets(familyId: String) throws -> [Pet] {
        try requireMember(of: familyId)
        return seed.pets.filter { $0.familyId == familyId }
    }

    /// 약과 처방은 콩이네에만 있다. 다른 가족은 빈 목록이다.
    public func medications(familyId: String) throws -> [Medication] {
        try requireMember(of: familyId)
        return seed.medications.filter { $0.familyId == familyId }
    }

    public func prescriptions(familyId: String) throws -> [Prescription] {
        try requireMember(of: familyId)
        let petIds = Set(seed.pets.filter { $0.familyId == familyId }.map(\.id))
        return seed.prescriptions
            .filter { petIds.contains($0.petId) }
            .map { $0.with(hasRecords: hasRecords($0.id)) }
    }

    public func doses(familyId: String, date: LocalDate) throws -> [Dose] {
        guard try hasSeed(familyId) else { return [] }
        let now = clock.now
        return seed.doses
            .filter { LocalDate($0.scheduledAt) == date }
            .sorted { $0.scheduledAt < $1.scheduledAt }
            .map { withCurrentStatus($0, now: now) }
    }

    public func doseMarks(familyId: String, month: YearMonth, petId: String?) throws -> [DoseDayMark] {
        try failIfSimulated()
        if let petId {
            guard seed.pets.contains(where: { $0.id == petId && $0.familyId == familyId }) else {
                throw ApiError.notFound
            }
        }
        guard try hasSeed(familyId) else { return [] }
        let now = clock.now
        let starred = Set(seed.pets.filter { $0.starredAt != nil }.map(\.id))
        let doses = seed.doses.filter { dose in
            YearMonth(LocalDate(dose.scheduledAt)) == month
                && (petId.map { dose.petId == $0 } ?? !starred.contains(dose.petId))
        }
        return Dictionary(grouping: doses) { LocalDate($0.scheduledAt) }
            .compactMap { date, doses -> DoseDayMark? in
                let statuses = doses.map { withCurrentStatus($0, now: now).status }
                if statuses.contains(.missed) {
                    return DoseDayMark(date: date, mark: .missed)
                }
                return statuses.allSatisfy { $0 == .given || $0 == .skipped }
                    ? DoseDayMark(date: date, mark: .completed) : nil
            }
            .sorted { $0.date < $1.date }
    }

    /// 가족장만 본다. 만료된 코드는 nil이다(FAM-9, 백엔드 spec 89 AC-2).
    public func invite(familyId: String) throws -> Invite? {
        try failIfSimulated()
        try requireLeader(of: familyId)
        return usableCode(of: familyId).flatMap { _ in seed.invites[familyId] }
    }

    public func members(familyId: String) throws -> [FamilyMember] {
        try failIfSimulated()
        try requireMember(of: familyId)
        guard let family = seed.families.first(where: { $0.id == familyId }) else { throw ApiError.notFound }
        return family.members.map { member in
            FamilyMember(
                id: member.id,
                nickname: member.nickname,
                icon: member.icon,
                leader: member.id == family.leaderId,
                joinedAt: seed.joinedAt[familyId]?[member.id]
            )
        }
    }

    // MARK: - 기록

    public func give(doseId: String, givenAt: Date?) throws -> Dose {
        try recordFirstForConflict(doseId)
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
        try recordFirstForConflict(doseId)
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

    public func nudgeWaits(familyId: String) throws -> [NudgeWait] {
        try failIfSimulated()
        guard familyId == kongine.id else { return [] }
        return waits(of: kongine.members.map(\.id).filter { $0 != currentMemberId })
    }

    /// 한 명이라도 대기 중이면 아무에게도 보내지 않는다(NOTI-16, D-163)
    public func nudge(doseId: String, recipientIds: [String], message _: String) throws {
        let (_, dose) = try findDose(doseId)
        let now = clock.now
        let memberIds = Set(kongine.members.map(\.id))
        guard !recipientIds.isEmpty, Set(recipientIds).count == recipientIds.count,
              recipientIds.allSatisfy({ memberIds.contains($0) && $0 != currentMemberId })
        else { throw ApiError.badRequest }
        guard dose.activeRecord == nil, TimeRules.canNudge(scheduledAt: dose.scheduledAt, now: now) else {
            throw ApiError.conflict(.stale)
        }

        let waiting = waits(of: recipientIds)
        guard waiting.isEmpty else { throw ApiError.nudgeCooldown(waiting) }
        for id in recipientIds {
            lastNudgeReceivedAt[id] = clock.now
        }
    }

    private func waits(of memberIds: [String]) -> [NudgeWait] {
        let now = clock.now
        return memberIds.compactMap { id in
            let seconds = TimeRules.nudgeWaitSeconds(lastReceivedAt: lastNudgeReceivedAt[id], now: now)
            return seconds > 0 ? NudgeWait(memberId: id, remainingSeconds: seconds) : nil
        }
    }

    // MARK: - 약

    public func createMedication(familyId: String, name: String, unit: DoseUnit, memo: String?) throws -> Medication {
        try failIfSimulated()
        try requireMember(of: familyId)
        let normalized = try validated(name: name, memo: memo, familyId: familyId, excluding: nil)
        let medication = Medication(
            id: newId("medication"),
            familyId: familyId,
            name: normalized,
            unit: unit,
            memo: memo
        )
        seed.medications.append(medication)
        return medication
    }

    public func updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?
    ) throws -> Medication {
        try failIfSimulated()
        guard let index = seed.medications.firstIndex(where: { $0.id == medicationId }) else { throw ApiError.notFound }
        let old = seed.medications[index]
        try requireMember(of: old.familyId)
        let normalized = try validated(name: name, memo: memo, familyId: old.familyId, excluding: medicationId)
        guard !isPrescribed(medicationId) || (normalized == old.name && unit == old.unit) else {
            throw ApiError.conflict(.stale)
        }
        let medication = Medication(
            id: old.id,
            familyId: old.familyId,
            name: normalized,
            unit: unit,
            memo: memo
        )
        seed.medications[index] = medication
        return medication
    }

    public func deleteMedication(medicationId: String) throws {
        try failIfSimulated()
        guard let index = seed.medications.firstIndex(where: { $0.id == medicationId }) else { throw ApiError.notFound }
        try requireLeader(of: seed.medications[index].familyId)
        guard !isPrescribed(medicationId) else { throw ApiError.conflict(.stale) }
        seed.medications.remove(at: index)
    }

    private func isPrescribed(_ medicationId: String) -> Bool {
        seed.prescriptions.contains { $0.medicationId == medicationId }
    }

    /// 이름과 메모의 규칙(RX-10, RX-16). 줄인 이름을 돌려준다.
    private func validated(name: String, memo: String?, familyId: String, excluding: String?) throws -> String {
        guard MedicationRules.validate(name: name) == nil, MedicationRules.isValid(memo: memo ?? "") else {
            throw ApiError.badRequest
        }
        let normalized = MedicationRules.normalize(name)
        let duplicated = seed.medications.contains {
            $0.familyId == familyId && $0.id != excluding && MedicationRules.isSameName($0.name, normalized)
        }
        guard !duplicated else { throw ApiError.medicationNameDuplicated }
        return normalized
    }

    // MARK: - 처방

    public func createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft
    ) throws -> Prescription {
        try failIfSimulated()
        let pet = try ownPet(petId)
        guard let medication = seed.medications.first(where: { $0.id == medicationId }),
              medication.familyId == pet.familyId
        else { throw ApiError.notFound }
        let today = LocalDate(clock.now)
        try validate(draft, endFrom: draft.startDate)
        guard draft.startDate >= today else { throw ApiError.badRequest }
        try requireNoOngoing(petId: petId, medicationId: medicationId)
        let prescription = Prescription(
            id: newId("prescription"),
            petId: petId,
            medicationId: medicationId,
            repeat: draft.repeat,
            times: draft.times.sorted { $0.time < $1.time },
            startDate: draft.startDate,
            endDate: draft.endDate,
            endedAt: nil
        )
        seed.prescriptions.append(prescription)
        // 등록한 뒤의 시각만 복용이 된다(RX-12).
        addDoses(of: prescription, on: [today, today.adding(days: 1)], after: clock.now)
        return prescription.with(hasRecords: false)
    }

    public func updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?
    ) throws -> Prescription {
        try failIfSimulated()
        let (index, old) = try ownPrescription(prescriptionId)
        let today = LocalDate(clock.now)
        guard old.isOngoing(on: today) else { throw ApiError.notFound }
        try validate(draft, endFrom: max(old.startDate, today))
        var anchor: LocalDate?
        if case .everyNDays = draft.repeat {
            guard let nextDoseDate, nextDoseDate > today else { throw ApiError.badRequest }
            anchor = nextDoseDate
        }
        let prescription = Prescription(
            id: old.id,
            petId: old.petId,
            medicationId: old.medicationId,
            repeat: draft.repeat,
            times: draft.times.sorted { $0.time < $1.time },
            startDate: old.startDate,
            endDate: draft.endDate,
            endedAt: nil,
            intervalStartDate: anchor
        )
        seed.prescriptions[index] = prescription
        // 오늘의 복용은 그대로 두고 내일부터 바꾼다. 기록한 복용은 남긴다(RX-14, D-160).
        let tomorrow = today.adding(days: 1)
        seed.doses.removeAll {
            $0.prescriptionId == old.id && LocalDate($0.scheduledAt) >= tomorrow && $0.history.isEmpty
        }
        addDoses(of: prescription, on: [tomorrow], after: clock.now)
        return prescription.with(hasRecords: hasRecords(old.id))
    }

    public func endPrescription(prescriptionId: String) throws {
        try failIfSimulated()
        let (index, old) = try ownPrescription(prescriptionId)
        let now = clock.now
        guard old.isOngoing(on: LocalDate(now)) else { throw ApiError.notFound }
        seed.prescriptions[index] = old.with(endDate: old.endDate, endedAt: now)
        // 지난 시각의 복용과 기록은 남는다(RX-21).
        seed.doses.removeAll { $0.prescriptionId == old.id && $0.scheduledAt > now && $0.history.isEmpty }
    }

    public func reactivatePrescription(prescriptionId: String, endDate: LocalDate?) throws {
        try failIfSimulated()
        let (index, old) = try ownPrescription(prescriptionId)
        let today = LocalDate(clock.now)
        guard !old.isOngoing(on: today) else { throw ApiError.notFound }
        try requireNoOngoing(petId: old.petId, medicationId: old.medicationId)
        let start = today.adding(days: 1)
        if let endDate, endDate < start {
            throw ApiError.badRequest
        }
        let prescription = Prescription(
            id: old.id,
            petId: old.petId,
            medicationId: old.medicationId,
            repeat: old.repeat,
            times: old.times,
            startDate: start,
            endDate: endDate,
            endedAt: nil
        )
        seed.prescriptions[index] = prescription
        addDoses(of: prescription, on: [start], after: clock.now)
    }

    public func deletePrescription(prescriptionId: String) throws {
        try failIfSimulated()
        let (index, old) = try ownPrescription(prescriptionId)
        guard !hasRecords(old.id) else { throw ApiError.conflict(.stale) }
        seed.prescriptions.remove(at: index)
        seed.doses.removeAll { $0.prescriptionId == old.id }
    }

    private func hasRecords(_ prescriptionId: String) -> Bool {
        // 취소하면 기록이 없는 것이다(PET-9, RX-20, D-158).
        seed.doses.contains { $0.prescriptionId == prescriptionId && $0.activeRecord != nil }
            // 시드의 지난 처방은 복용이 없지만 먹인 적이 있는 것으로 본다.
            || prescriptionId == MockData.ID.rxHeartEnded
            || prescriptionId == MockData.ID.rxHeart
    }

    private func ownPet(_ petId: String) throws -> Pet {
        guard let pet = seed.pets.first(where: { $0.id == petId }), pet.starredAt == nil else {
            throw ApiError.notFound
        }
        try requireMember(of: pet.familyId)
        return pet
    }

    private func ownPrescription(_ id: String) throws -> (Int, Prescription) {
        guard let index = seed.prescriptions.firstIndex(where: { $0.id == id }) else { throw ApiError.notFound }
        _ = try ownPet(seed.prescriptions[index].petId)
        return (index, seed.prescriptions[index])
    }

    private func requireNoOngoing(petId: String, medicationId: String) throws {
        let today = LocalDate(clock.now)
        let taken = seed.prescriptions.contains {
            $0.petId == petId && $0.medicationId == medicationId && $0.isOngoing(on: today)
        }
        guard !taken else { throw ApiError.prescriptionAlreadyActive }
    }

    private func validate(_ draft: PrescriptionDraft, endFrom: LocalDate) throws {
        let times = draft.times.map(\.time)
        guard !times.isEmpty, Set(times).count == times.count,
              draft.times.allSatisfy({ $0.amount > 0 && $0.amount <= PrescriptionRules.amountMax }),
              draft.endDate.map({ $0 >= endFrom }) ?? true
        else { throw ApiError.badRequest }
        switch draft.repeat {
        case .daily: return
        case let .weekdays(days): guard !days.isEmpty else { throw ApiError.badRequest }
        case let .everyNDays(days): guard days >= PrescriptionRules.intervalMin else { throw ApiError.badRequest }
        case let .monthlyDay(day): guard (1 ... 31).contains(day) else { throw ApiError.badRequest }
        }
    }

    private func addDoses(of prescription: Prescription, on days: [LocalDate], after now: Date) {
        for day in days where day >= prescription.startDate {
            guard prescription.endDate.map({ day <= $0 }) ?? true,
                  prescription.repeat.occurs(on: day, anchor: prescription.anchorDate)
            else { continue }
            for time in prescription.times where day.at(time.time) > now {
                let scheduledAt = day.at(time.time)
                guard !seed.doses.contains(where: {
                    $0.prescriptionId == prescription.id && $0.scheduledAt == scheduledAt
                }) else { continue }
                seed.doses.append(Dose(
                    id: newId("dose"), prescriptionId: prescription.id, petId: prescription.petId,
                    medicationId: prescription.medicationId, scheduledAt: scheduledAt, amount: time.amount,
                    status: .pending, recordedBy: nil, recordedAt: nil, givenAt: nil, skipReason: nil, history: []
                ))
            }
        }
    }

    // MARK: - 가족과 반려동물

    /// 이름 규칙은 닉네임과 같다(FAM-10, MEM-7, MEM-8).
    public func createFamily(name: String) throws -> Family {
        try failIfSimulated()
        guard NicknameRules.validate(name) == nil else { throw ApiError.badRequest }
        let me = try me()
        let family = Family(id: newId("family"), name: NicknameRules.normalize(name), leaderId: me.id, members: [me])
        seed.families.append(family)
        return family
    }

    /// 걸렸으면 코드를 찾기 전에 거절한다. 틀린 입력만 센다(FAM-21, 백엔드 spec 63 AC-5·AC-10).
    public func checkInvite(code: String) throws -> InviteCheck {
        try failIfSimulated()
        try requireNotLimited()
        guard let family = seed.families.first(where: { usableCode(of: $0.id) == code.uppercased() }) else {
            throw inviteFailure()
        }
        guard !isBanned(from: family.id) else { throw ApiError.familyBanned }
        return InviteCheck(familyId: family.id, familyName: family.name, joined: isMine(family))
    }

    public func joinFamily(familyId: String, code: String) throws -> Family {
        try failIfSimulated()
        try requireNotLimited()
        guard let index = seed.families.firstIndex(where: { $0.id == familyId }),
              usableCode(of: familyId) == code.uppercased()
        else { throw inviteFailure() }
        guard !isBanned(from: familyId) else { throw ApiError.familyBanned }
        let family = seed.families[index]
        guard !isMine(family) else { return family }
        let joined = try Family(
            id: family.id,
            name: family.name,
            leaderId: family.leaderId,
            members: family.members + [me()]
        )
        seed.families[index] = joined
        notices[currentMemberId]?.removeAll { $0.familyId == familyId }
        return joined
    }

    /// 같은 가족 안에서 영문 대소문자만 다른 이름도 같은 이름이다. 별로 보낸 반려동물도 센다(PET-8).
    public func registerPet(familyId: String, species: PetSpecies, name: String, icon: String) throws -> Pet {
        try failIfSimulated()
        try requireMember(of: familyId)
        guard NicknameRules.validate(name) == nil, PetIcons.all.contains(icon) else { throw ApiError.badRequest }
        let normalized = NicknameRules.normalize(name)
        guard !seed.pets.contains(where: { $0.familyId == familyId && $0.name.lowercased() == normalized.lowercased() })
        else { throw ApiError.petNameDuplicated }
        let pet = Pet(
            id: newId("pet"),
            familyId: familyId,
            species: species,
            name: normalized,
            icon: icon,
            starredAt: nil
        )
        seed.pets.append(pet)
        return pet
    }

    public func updatePet(
        familyId: String, petId: String, species: PetSpecies, name: String, icon: String
    ) throws -> Pet {
        try failIfSimulated()
        try requireMember(of: familyId)
        let (index, old) = try familyPet(familyId, petId, starred: false)
        guard NicknameRules.validate(name) == nil, PetIcons.all.contains(icon) else { throw ApiError.badRequest }
        let normalized = NicknameRules.normalize(name)
        guard !seed.pets.contains(where: {
            $0.familyId == familyId && $0.id != petId && $0.name.lowercased() == normalized.lowercased()
        }) else { throw ApiError.petNameDuplicated }
        let pet = Pet(
            id: old.id, familyId: familyId, species: species, name: normalized, icon: icon, starredAt: old.starredAt
        )
        seed.pets[index] = pet
        return pet
    }

    public func deletePet(familyId: String, petId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        let (index, _) = try familyPet(familyId, petId, starred: false)
        let prescriptionIds = seed.prescriptions.filter { $0.petId == petId }.map(\.id)
        guard !prescriptionIds.contains(where: hasRecords) else { throw ApiError.petHasRecords }
        seed.pets.remove(at: index)
        seed.prescriptions.removeAll { $0.petId == petId }
        seed.doses.removeAll { $0.petId == petId }
    }

    /// 진행 중인 처방을 끝내고, 놓침이 아닌 기록 없는 복용을 지운다(PET-6, 백엔드 spec 132·171).
    public func starPet(familyId: String, petId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        let (index, pet) = try familyPet(familyId, petId, starred: false)
        let now = clock.now
        let today = LocalDate(now)
        seed.doses.removeAll {
            $0.petId == petId && $0.activeRecord == nil
                && TimeRules.unrecordedStatus(scheduledAt: $0.scheduledAt, now: now) != .missed
        }
        for (i, prescription) in seed.prescriptions.enumerated()
            where prescription.petId == petId && prescription.isOngoing(on: today)
        {
            seed.prescriptions[i] = prescription.with(endedAt: now)
        }
        seed.pets[index] = pet.with(starredAt: now)
    }

    public func unstarPet(familyId: String, petId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        let (index, pet) = try familyPet(familyId, petId, starred: true)
        seed.pets[index] = pet.with(starredAt: nil)
    }

    private func familyPet(_ familyId: String, _ petId: String, starred: Bool) throws -> (Int, Pet) {
        guard let index = seed.pets.firstIndex(where: { $0.id == petId && $0.familyId == familyId }),
              (seed.pets[index].starredAt != nil) == starred
        else { throw ApiError.notFound }
        return (index, seed.pets[index])
    }

    public func removalNotices() throws -> [RemovalNotice] {
        try failIfSimulated()
        return notices[currentMemberId] ?? []
    }

    public func confirmRemovalNotice(familyId: String) throws {
        try failIfSimulated()
        guard let index = notices[currentMemberId]?.firstIndex(where: { $0.familyId == familyId }) else {
            throw ApiError.notFound
        }
        notices[currentMemberId]?.remove(at: index)
    }

    // MARK: - 가족 관리 (가족장)

    /// 영문 대문자와 숫자 6자리, 24시간 동안 쓴다. 이전 코드는 바로 쓸 수 없다(FAM-5, FAM-11, FAM-12).
    public func createInvite(familyId: String) throws -> Invite {
        try failIfSimulated()
        try requireLeader(of: familyId)
        let used = Set(seed.invites.values.map(\.code))
        var code: String
        repeat {
            code = String((0 ..< 6).compactMap { _ in Self.codeCharacters.randomElement() })
        } while used.contains(code)
        let invite = Invite(code: code, expiresAt: clock.now.addingTimeInterval(Self.inviteLifetime))
        seed.invites[familyId] = invite
        return invite
    }

    /// 내보내면 차단하고 안내를 남긴다. 가족장 자신은 409다(FAM-14, 백엔드 spec 62 AC-1~AC-3).
    public func removeMember(familyId: String, memberId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        guard memberId != currentMemberId else { throw ApiError.conflict(.stale) }
        guard let family = seed.families.first(where: { $0.id == familyId }),
              family.members.contains(where: { $0.id == memberId })
        else { throw ApiError.notFound }
        remove(memberId, from: familyId)
    }

    public func bans(familyId: String) throws -> [BannedMember] {
        try failIfSimulated()
        try requireLeader(of: familyId)
        return (seed.bans[familyId] ?? []).compactMap { ban in
            seed.members.first { $0.id == ban.memberId }.map {
                BannedMember(id: $0.id, nickname: $0.nickname, icon: $0.icon, bannedAt: ban.bannedAt)
            }
        }
    }

    /// 풀어도 구성원이 되지 않는다. 차단되지 않은 회원은 404다(FAM-15, 백엔드 spec 62 AC-9·AC-10).
    public func unban(familyId: String, memberId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        guard let index = seed.bans[familyId]?.firstIndex(where: { $0.memberId == memberId }) else {
            throw ApiError.notFound
        }
        seed.bans[familyId]?.remove(at: index)
    }

    /// 이름 규칙은 만들 때와 같다(FAM-10, 백엔드 spec 64 AC-1·AC-2).
    public func renameFamily(familyId: String, name: String) throws -> Family {
        try failIfSimulated()
        try requireLeader(of: familyId)
        guard NicknameRules.validate(name) == nil else { throw ApiError.badRequest }
        guard let index = seed.families.firstIndex(where: { $0.id == familyId }) else { throw ApiError.notFound }
        let family = seed.families[index]
        let renamed = Family(
            id: family.id,
            name: NicknameRules.normalize(name),
            leaderId: family.leaderId,
            members: family.members
        )
        seed.families[index] = renamed
        return renamed
    }

    /// 다른 구성원이 있으면 409다. 초대 코드와 차단 기록을 지우고, 내보내짐 안내는 남긴다(FAM-16, 백엔드 spec 64 AC-5~AC-8).
    public func deleteFamily(familyId: String) throws {
        try failIfSimulated()
        try requireLeader(of: familyId)
        guard let family = seed.families.first(where: { $0.id == familyId }) else { throw ApiError.notFound }
        guard family.members.count == 1 else { throw ApiError.conflict(.stale) }
        seed.families.removeAll { $0.id == familyId }
        seed.invites[familyId] = nil
        seed.bans[familyId] = nil
    }

    // MARK: - 계정

    /// 서버와 같은 규칙으로 검사하고, 회원과 가족 구성원의 값을 함께 바꾼다(MEM-7, MEM-8, MEM-10, MEM-11, 백엔드 spec 18).
    public func updateProfile(nickname: String, icon: String) throws -> Member {
        updateProfileCount += 1
        try failIfSimulated()
        guard !withdrawn.contains(currentMemberId) else { throw ApiError.notFound }
        guard NicknameRules.validate(nickname) == nil,
              ProfileIcons.all.contains(icon) else { throw ApiError.badRequest }
        let updated = Member(id: currentMemberId, nickname: NicknameRules.normalize(nickname), icon: icon)
        if signedUpMember?.id == currentMemberId {
            signedUpMember = updated
        }
        seed.members = seed.members.map { $0.id == updated.id ? updated : $0 }
        seed.families = seed.families.map { family in
            Family(
                id: family.id,
                name: family.name,
                leaderId: family.leaderId,
                members: family.members.map { $0.id == updated.id ? updated : $0 }
            )
        }
        return updated
    }

    /// 목은 리프레시 토큰을 기록하지 않아 바꿀 것이 없다(백엔드 spec 17 AC-6).
    public func logout(refreshToken: String) throws {
        logoutTokens.append(refreshToken)
        try failIfSimulated()
    }

    public func registerDeviceToken(refreshToken: String, deviceToken: String) throws {
        try failIfSimulated()
        registeredDevices.append(RegisteredDevice(refreshToken: refreshToken, deviceToken: deviceToken))
    }

    /// 다음 가족장이 필요한 가족을 모두 담지 않았거나, 담은 회원이 그 가족의 다른 구성원이 아니면 409다.
    /// 혼자인 가족은 지우고, 다른 가족은 나를 빼고 담은 회원을 가족장으로 한다(FAM-22, 백엔드 spec 65).
    public func withdraw(nextLeaders: [NextLeader], apple: AppleCredential? = nil) throws {
        try failIfSimulated()
        withdrawnApple = apple
        guard !withdrawn.contains(currentMemberId) else { throw ApiError.notFound }
        let me = currentMemberId
        var next: [String: String] = [:]
        for family in seed.families where family.leaderId == me && isMine(family) && family.members.count > 1 {
            guard let leader = nextLeaders.first(where: { $0.familyId == family.id })?.memberId,
                  leader != me, family.members.contains(where: { $0.id == leader })
            else { throw ApiError.nextLeaderRequired }
            next[family.id] = leader
        }
        seed.families = seed.families.compactMap { family in
            guard isMine(family) else { return family }
            let others = family.members.filter { $0.id != me }
            guard !others.isEmpty else {
                seed.invites[family.id] = nil
                return nil
            }
            return Family(
                id: family.id,
                name: family.name,
                leaderId: next[family.id] ?? family.leaderId,
                members: others
            )
        }
        withdrawn.insert(me)
    }

    // MARK: - 테스트와 디버그

    /// 지금 회원을 그 가족에서 내보낸 것처럼 만든다. 차단하고 안내를 남긴다(FAM-14, NOTI-6).
    public func simulateRemoval(familyId: String) {
        remove(currentMemberId, from: familyId)
    }

    /// 로그인한 회원을 바꾼다. 내보내진 회원의 안내나 다시 참여를 확인하려고 쓴다.
    public func switchMember(to memberId: String) {
        currentMemberId = memberId
    }

    /// 콩이네를 태풍 혼자, 반려동물 없음, 초대 코드 없음으로 만든다(App-5-FamilyNew).
    public func simulateFreshFamily() {
        guard let index = seed.families.firstIndex(where: { $0.id == MockData.ID.family }) else { return }
        let family = seed.families[index]
        seed.families[index] = Family(
            id: family.id,
            name: family.name,
            leaderId: family.leaderId,
            members: family.members.filter { $0.id == family.leaderId }
        )
        let petIds = Set(seed.pets.filter { $0.familyId == family.id }.map(\.id))
        seed.pets.removeAll { $0.familyId == family.id }
        seed.prescriptions.removeAll { petIds.contains($0.petId) }
        seed.doses.removeAll { petIds.contains($0.petId) }
        seed.invites[family.id] = nil
        seed.bans[family.id] = nil
    }

    /// 그 가족의 초대 코드를 정한다. 시안의 코드와 남은 시간을 재현한다(App-5-Family).
    public func simulateInvite(familyId: String, code: String, expiresAt: Date) {
        seed.invites[familyId] = Invite(code: code, expiresAt: expiresAt)
    }

    /// 로그인, 가입, 가족 읽기가 던질 오류. nil이면 정상으로 돌아간다.
    public func simulateFailure(_ error: (any Error)?) {
        simulatedFailure = error
    }

    /// 가족 읽기만 던질 오류. nil이면 정상으로 돌아간다.
    public func simulateFamiliesFailure(_ error: (any Error)?) {
        simulatedFamiliesFailure = error
    }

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

    /// 동시 기록 시나리오(#22)는 내 요청보다 누나의 기록이 먼저 들어온 것으로 만든다(DOSE-3).
    private func recordFirstForConflict(_ doseId: String) throws {
        let kind: DoseRecordKind
        switch scenario {
        case .conflictGiven: kind = .given
        case .conflictSkipped: kind = .skipped
        default: return
        }
        let (_, dose) = try findDose(doseId)
        if dose.activeRecord == nil {
            try simulateRecord(doseId: doseId, by: MockData.ID.sister, kind: kind)
        }
    }

    private static func mockTokens(for memberId: String) -> AuthTokens {
        AuthTokens(accessToken: "mock-access-\(memberId)", refreshToken: "mock-refresh-\(memberId)")
    }

    /// 약, 처방, 복용은 콩이네에만 있다.
    /// 약과 복용의 목 데이터는 콩이네에만 있다. 내가 속한 다른 가족은 비어 있고, 모르는 가족은 404다(#21).
    private func hasSeed(_ familyId: String) throws -> Bool {
        if familyId == MockData.ID.family {
            return true
        }
        try requireMember(of: familyId)
        return false
    }

    private var kongine: Family {
        seed.families.first { $0.id == MockData.ID.family } ?? seed.families[0]
    }

    private func isMine(_ family: Family) -> Bool {
        family.members.contains { $0.id == currentMemberId }
    }

    /// 구성원이 아니거나 없는 가족이면 404다(백엔드 spec 107 AC-9).
    private func requireMember(of familyId: String) throws {
        guard let family = seed.families.first(where: { $0.id == familyId }), isMine(family) else {
            throw ApiError.notFound
        }
    }

    private func failIfSimulated() throws {
        if isSessionExpired {
            throw ApiError.unauthorized
        }
        if let simulatedFailure {
            throw simulatedFailure
        }
    }

    private func newId(_ prefix: String) -> String {
        defer { nextId += 1 }
        return "\(prefix)-new-\(nextId)"
    }

    private func isBanned(from familyId: String) -> Bool {
        seed.bans[familyId]?.contains { $0.memberId == currentMemberId } == true
    }

    /// 가족장이 아니면 403, 구성원이 아니면 404다(FAM-9, 백엔드 spec 62 AC-4·AC-5).
    private func requireLeader(of familyId: String) throws {
        try requireMember(of: familyId)
        guard seed.families.first(where: { $0.id == familyId })?.leaderId == currentMemberId else {
            throw ApiError.forbidden
        }
    }

    /// 구성원에서 빼고 차단하고 안내를 남긴다(FAM-14, NOTI-6).
    private func remove(_ memberId: String, from familyId: String) {
        guard let index = seed.families.firstIndex(where: { $0.id == familyId }) else { return }
        let family = seed.families[index]
        seed.families[index] = Family(
            id: family.id,
            name: family.name,
            leaderId: family.leaderId,
            members: family.members.filter { $0.id != memberId }
        )
        seed.bans[familyId, default: []].append(MockData.Ban(memberId: memberId, bannedAt: clock.now))
        notices[memberId, default: []].append(RemovalNotice(familyId: familyId, familyName: family.name))
    }

    /// 지금 쓸 수 있는 그 가족의 코드. 만료됐으면 nil이다(FAM-5).
    private func usableCode(of familyId: String) -> String? {
        guard let invite = seed.invites[familyId], clock.now < invite.expiresAt else { return nil }
        return invite.code
    }

    /// 풀리는 시각이 되면 풀린다(백엔드 spec 63 AC-6).
    private func requireNotLimited() throws {
        guard let until = inviteBlockedUntil[currentMemberId] else { return }
        guard clock.now < until else {
            inviteBlockedUntil[currentMemberId] = nil
            return
        }
        throw ApiError.inviteLimited(until: until)
    }

    /// 최근 10분 안의 틀린 입력이 5번이 되면 10분 동안 막는다. 막으면 앞의 입력은 세지 않는다(FAM-21, 백엔드 spec 63 AC-2·3·7).
    private func inviteFailure() -> ApiError {
        let now = clock.now
        let recent = (inviteFailures[currentMemberId] ?? []).filter { now.timeIntervalSince($0) < Self.inviteWindow }
        guard recent.count + 1 >= Self.inviteMaxFailures else {
            inviteFailures[currentMemberId] = recent + [now]
            return .notFound
        }
        inviteFailures[currentMemberId] = []
        let until = now.addingTimeInterval(Self.inviteWindow)
        inviteBlockedUntil[currentMemberId] = until
        return .inviteLimited(until: until)
    }

    /// FAM-5: 24시간
    private static let inviteLifetime: TimeInterval = 24 * 3600
    private static let codeCharacters = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789")

    /// FAM-21: 10분 동안 5번
    private static let inviteWindow: TimeInterval = 10 * 60
    private static let inviteMaxFailures = 5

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

private extension Pet {
    func with(starredAt: Date?) -> Pet {
        Pet(id: id, familyId: familyId, species: species, name: name, icon: icon, starredAt: starredAt)
    }
}

private extension Prescription {
    func with(hasRecords: Bool? = nil, endDate: LocalDate? = nil, endedAt: Date? = nil) -> Prescription {
        Prescription(
            id: id, petId: petId, medicationId: medicationId, repeat: self.repeat, times: times,
            startDate: startDate, endDate: endDate ?? self.endDate, endedAt: endedAt ?? self.endedAt,
            hasRecords: hasRecords ?? self.hasRecords, intervalStartDate: intervalStartDate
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
