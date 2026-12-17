import Foundation
import os
import YakCore

/// 목 API에 기록 요청의 실패와 기다림을 더한 가짜. 나머지는 목 API에 넘긴다.
final class ControlledApi: ApiClient {
    private struct State {
        var giveError: (any Error)?
        var deleteFamilyError: (any Error)?
        var cancelError: (any Error)?
        var skipError: (any Error)?
        var skipReasons: [String?] = []
        var medicationError: (any Error)?
        var deleteCount = 0
        var medicationsError: (any Error)?
        var loadError: (any Error)?
        var giveGate: Gate?
        var loadGate: Gate?
        var loadCount = 0
        var membersGate: (open: Gate, read: Gate)?
        var giveCount = 0
        var cancelCount = 0
        var nudgeError: (any Error)?
        var nudgeGate: Gate?
        var nudgeCount = 0
        var lastNudge: (recipientIds: [String], message: String)?
        var petError: (any Error)?
        var petLoadError: (any Error)?
        var petWriteCount = 0
    }

    let mock: MockApiClient
    private let state = OSAllocatedUnfairLock(initialState: State())

    var sessionExpiry: SessionExpiry {
        mock.sessionExpiry
    }

    func appNotice() async throws -> AppNotice {
        try await mock.appNotice()
    }

    init(mock: MockApiClient) {
        self.mock = mock
    }

    /// 가족 삭제만 실패한다. 다른 요청은 그대로다
    func failDeleteFamily(_ error: any Error) {
        state.withLock { $0.deleteFamilyError = error }
    }

    var giveCount: Int {
        state.withLock { $0.giveCount }
    }

    /// 오늘 복용을 읽은 횟수(오늘과 내일을 함께 읽어 한 번 불러오면 2)
    var loadCount: Int {
        state.withLock { $0.loadCount }
    }

    /// 다음 복용 읽기 하나가 문이 열릴 때까지 기다린다. 읽기는 기다리기 전에 한다(서버가 그때의 값을 읽음)
    func holdLoad(_ gate: Gate?) {
        state.withLock { $0.loadGate = gate }
    }

    /// 다음 구성원 읽기 하나가 `gate`가 열릴 때까지 기다린다. 읽기는 기다리기 전에 하고, 읽으면 `read`를 연다
    func holdMembers(_ gate: Gate, read: Gate) {
        state.withLock { $0.membersGate = (gate, read) }
    }

    var cancelCount: Int {
        state.withLock { $0.cancelCount }
    }

    /// 반려동물 저장, 삭제, 별로 보내기, 되돌리기의 횟수
    var petWriteCount: Int {
        state.withLock { $0.petWriteCount }
    }

    func failPetWrite(with error: (any Error)?) {
        state.withLock { $0.petError = error }
    }

    func failLoadPets(with error: (any Error)?) {
        state.withLock { $0.petLoadError = error }
    }

    private func petWrite() throws {
        let error = state.withLock { state in
            state.petWriteCount += 1
            return state.petError
        }
        if let error {
            throw error
        }
    }

    func failGive(with error: (any Error)?) {
        state.withLock { $0.giveError = error }
    }

    func failCancel(with error: (any Error)?) {
        state.withLock { $0.cancelError = error }
    }

    var skipReasons: [String?] {
        state.withLock { $0.skipReasons }
    }

    func failSkip(with error: (any Error)?) {
        state.withLock { $0.skipError = error }
    }

    /// 약 저장과 삭제가 던질 오류
    func failMedicationWrite(with error: (any Error)?) {
        state.withLock { $0.medicationError = error }
    }

    /// 약 목록 읽기가 던질 오류
    func failLoadMedications(with error: (any Error)?) {
        state.withLock { $0.medicationsError = error }
    }

    var deleteCount: Int {
        state.withLock { $0.deleteCount }
    }

    func failLoad(with error: (any Error)?) {
        state.withLock { $0.loadError = error }
    }

    /// 다음 기록 요청들이 문이 열릴 때까지 기다린다
    func holdGive(_ gate: Gate?) {
        state.withLock { $0.giveGate = gate }
    }

    func give(doseId: String, givenAt: Date?) async throws -> Dose {
        let (error, gate) = state.withLock { state in
            state.giveCount += 1
            return (state.giveError, state.giveGate)
        }
        try await gate?.wait()
        if let error {
            throw error
        }
        return try await mock.give(doseId: doseId, givenAt: givenAt)
    }

    func cancelRecord(doseId: String) async throws -> Dose {
        let error = state.withLock { state in
            state.cancelCount += 1
            return state.cancelError
        }
        if let error {
            throw error
        }
        return try await mock.cancelRecord(doseId: doseId)
    }

    func doses(familyId: String, date: LocalDate) async throws -> [Dose] {
        let (error, gate) = state.withLock { state in
            state.loadCount += 1
            // 문은 한 번에 한 읽기만 기다린다(Gate는 기다리는 쪽이 하나다)
            defer { state.loadGate = nil }
            return (state.loadError, state.loadGate)
        }
        if let error {
            throw error
        }
        let doses = try await mock.doses(familyId: familyId, date: date)
        try await gate?.wait()
        return doses
    }

    func doseMarks(familyId: String, month: YearMonth, petId: String?) async throws -> [DoseDayMark] {
        if let error = state.withLock({ $0.loadError }) {
            throw error
        }
        return try await mock.doseMarks(familyId: familyId, month: month, petId: petId)
    }

    func login(provider: SocialProvider, providerToken: String) async throws -> LoginResult {
        try await mock.login(provider: provider, providerToken: providerToken)
    }

    func signup(_ request: SignupRequest) async throws -> SignupResult {
        try await mock.signup(request)
    }

    func me() async throws -> Member {
        try await mock.me()
    }

    func families() async throws -> [Family] {
        try await mock.families()
    }

    func pets(familyId: String) async throws -> [Pet] {
        if let error = state.withLock({ $0.petLoadError }) {
            throw error
        }
        return try await mock.pets(familyId: familyId)
    }

    func medications(familyId: String) async throws -> [Medication] {
        if let error = state.withLock({ $0.medicationsError }) {
            throw error
        }
        return try await mock.medications(familyId: familyId)
    }

    func prescriptions(familyId: String) async throws -> [Prescription] {
        try await mock.prescriptions(familyId: familyId)
    }

    func invite(familyId: String) async throws -> Invite? {
        try await mock.invite(familyId: familyId)
    }

    func skip(doseId: String, reason: String?) async throws -> Dose {
        let error = state.withLock { state in
            state.skipReasons.append(reason)
            return state.skipError
        }
        if let error {
            throw error
        }
        return try await mock.skip(doseId: doseId, reason: reason)
    }

    var nudgeCount: Int {
        state.withLock { $0.nudgeCount }
    }

    var lastNudge: (recipientIds: [String], message: String)? {
        state.withLock { $0.lastNudge }
    }

    func failNudge(with error: (any Error)?) {
        state.withLock { $0.nudgeError = error }
    }

    /// 다음 잔소리 요청들이 문이 열릴 때까지 기다린다
    func holdNudge(_ gate: Gate?) {
        state.withLock { $0.nudgeGate = gate }
    }

    func nudgeWaits(familyId: String) async throws -> [NudgeWait] {
        try await mock.nudgeWaits(familyId: familyId)
    }

    func nudge(doseId: String, recipientIds: [String], message: String) async throws {
        let (error, gate) = state.withLock { state in
            state.nudgeCount += 1
            state.lastNudge = (recipientIds, message)
            return (state.nudgeError, state.nudgeGate)
        }
        try await gate?.wait()
        if let error {
            throw error
        }
        try await mock.nudge(doseId: doseId, recipientIds: recipientIds, message: message)
    }

    func createMedication(familyId: String, name: String, unit: DoseUnit, memo: String?) async throws -> Medication {
        if let error = state.withLock({ $0.medicationError }) {
            throw error
        }
        return try await mock.createMedication(familyId: familyId, name: name, unit: unit, memo: memo)
    }

    func updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?
    ) async throws -> Medication {
        if let error = state.withLock({ $0.medicationError }) {
            throw error
        }
        return try await mock.updateMedication(medicationId: medicationId, name: name, unit: unit, memo: memo)
    }

    func deleteMedication(medicationId: String) async throws {
        let error = state.withLock { state in
            state.deleteCount += 1
            return state.medicationError
        }
        if let error {
            throw error
        }
        try await mock.deleteMedication(medicationId: medicationId)
    }

    func createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft
    ) async throws -> Prescription {
        try failMedicationWriteIfSet()
        return try await mock.createPrescription(petId: petId, medicationId: medicationId, draft: draft)
    }

    func updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?
    ) async throws -> Prescription {
        try failMedicationWriteIfSet()
        return try await mock.updatePrescription(
            prescriptionId: prescriptionId,
            draft: draft,
            nextDoseDate: nextDoseDate
        )
    }

    func endPrescription(prescriptionId: String) async throws {
        try failMedicationWriteIfSet()
        try await mock.endPrescription(prescriptionId: prescriptionId)
    }

    func reactivatePrescription(prescriptionId: String, endDate: LocalDate?) async throws {
        try failMedicationWriteIfSet()
        try await mock.reactivatePrescription(prescriptionId: prescriptionId, endDate: endDate)
    }

    func deletePrescription(prescriptionId: String) async throws {
        try failMedicationWriteIfSet()
        try await mock.deletePrescription(prescriptionId: prescriptionId)
    }

    private func failMedicationWriteIfSet() throws {
        if let error = state.withLock({ $0.medicationError }) {
            throw error
        }
    }

    func renameFamily(familyId: String, name: String) async throws -> Family {
        try await mock.renameFamily(familyId: familyId, name: name)
    }

    func deleteFamily(familyId: String) async throws {
        if let error = state.withLock({ $0.deleteFamilyError }) {
            throw error
        }
        try await mock.deleteFamily(familyId: familyId)
    }

    func createFamily(name: String) async throws -> Family {
        try await mock.createFamily(name: name)
    }

    func checkInvite(code: String) async throws -> InviteCheck {
        try await mock.checkInvite(code: code)
    }

    func joinFamily(familyId: String, code: String) async throws -> Family {
        try await mock.joinFamily(familyId: familyId, code: code)
    }

    func registerPet(familyId: String, species: PetSpecies, name: String, icon: String) async throws -> Pet {
        try await mock.registerPet(familyId: familyId, species: species, name: name, icon: icon)
    }

    func updatePet(
        familyId: String, petId: String, species: PetSpecies, name: String, icon: String
    ) async throws -> Pet {
        try petWrite()
        return try await mock.updatePet(familyId: familyId, petId: petId, species: species, name: name, icon: icon)
    }

    func deletePet(familyId: String, petId: String) async throws {
        try petWrite()
        try await mock.deletePet(familyId: familyId, petId: petId)
    }

    func starPet(familyId: String, petId: String) async throws {
        try petWrite()
        try await mock.starPet(familyId: familyId, petId: petId)
    }

    func unstarPet(familyId: String, petId: String) async throws {
        try petWrite()
        try await mock.unstarPet(familyId: familyId, petId: petId)
    }

    func removalNotices() async throws -> [RemovalNotice] {
        try await mock.removalNotices()
    }

    func confirmRemovalNotice(familyId: String) async throws {
        try await mock.confirmRemovalNotice(familyId: familyId)
    }

    func members(familyId: String) async throws -> [FamilyMember] {
        let gate = state.withLock { state in
            defer { state.membersGate = nil }
            return state.membersGate
        }
        let members = try await mock.members(familyId: familyId)
        gate?.read.open()
        try await gate?.open.wait()
        return members
    }

    func createInvite(familyId: String) async throws -> Invite {
        try await mock.createInvite(familyId: familyId)
    }

    func removeMember(familyId: String, memberId: String) async throws {
        try await mock.removeMember(familyId: familyId, memberId: memberId)
    }

    func bans(familyId: String) async throws -> [BannedMember] {
        try await mock.bans(familyId: familyId)
    }

    func unban(familyId: String, memberId: String) async throws {
        try await mock.unban(familyId: familyId, memberId: memberId)
    }

    func updateProfile(nickname: String, icon: String) async throws -> Member {
        try await mock.updateProfile(nickname: nickname, icon: icon)
    }

    func logout(refreshToken: String) async throws {
        try await mock.logout(refreshToken: refreshToken)
    }

    func registerDeviceToken(refreshToken: String, deviceToken: String) async throws {
        try await mock.registerDeviceToken(refreshToken: refreshToken, deviceToken: deviceToken)
    }

    func withdraw(nextLeaders: [NextLeader], apple: AppleCredential?) async throws {
        try await mock.withdraw(nextLeaders: nextLeaders, apple: apple)
    }
}
