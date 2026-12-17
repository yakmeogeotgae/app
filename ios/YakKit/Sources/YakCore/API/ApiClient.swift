import Foundation

/// 서버의 API. 구현은 `MockApiClient`이고, 실제 연결 단계에서 `LiveApiClient`를 더한다.
/// 실패하면 `ApiError`를 던진다.
public protocol ApiClient: Sendable {
    /// 로그인 만료(401)를 알리는 곳
    var sessionExpiry: SessionExpiry { get }
    /// 최소 버전과 약관 변경. 로그인하지 않아도 읽는다
    func appNotice() async throws -> AppNotice
    /// 소셜 토큰으로 로그인. 가입한 회원이 없으면 `.needsSignup`이다(MEM-1, MEM-3)
    func login(provider: SocialProvider, providerToken: String) async throws -> LoginResult
    /// 가입. 동의, 닉네임, 아이콘까지 마쳐야 회원이 생긴다(MEM-3)
    func signup(_ request: SignupRequest) async throws -> SignupResult

    /// 로그인한 회원
    func me() async throws -> Member
    /// 내가 속한 가족
    func families() async throws -> [Family]
    /// 가족의 반려동물. 별로 보낸 반려동물도 있다
    func pets(familyId: String) async throws -> [Pet]
    func medications(familyId: String) async throws -> [Medication]
    func prescriptions(familyId: String) async throws -> [Prescription]
    /// 그날(가족 시간대)의 복용, 예정 시각 순서
    func doses(familyId: String, date: LocalDate) async throws -> [Dose]
    /// 그 달에서 표시가 있는 날(DOSE-10, 백엔드 spec 168). `petId`가 없으면 함께 있는 모든 반려동물이다
    func doseMarks(familyId: String, month: YearMonth, petId: String?) async throws -> [DoseDayMark]
    /// 가족의 쓸 수 있는 초대 코드. 만든 적이 없거나 만료됐으면 nil이다. 가족장만 본다(FAM-9, 백엔드 spec 89)
    func invite(familyId: String) async throws -> Invite?
    /// 가족의 구성원. 순서는 정하지 않았다(FAM-20, 백엔드 spec 59)
    func members(familyId: String) async throws -> [FamilyMember]

    /// 그 가족에서 지금 잔소리를 받을 수 없는 사람과 남은 초(NOTI-16, 백엔드 #197)
    func nudgeWaits(familyId: String) async throws -> [NudgeWait]
    /// 먹였어요. `givenAt`은 따로 고른 실제 먹인 시각이다(DOSE-13)
    func give(doseId: String, givenAt: Date?) async throws -> Dose
    /// 건너뛰기(DOSE-15)
    func skip(doseId: String, reason: String?) async throws -> Dose
    /// 내 기록의 취소(DOSE-7)
    func cancelRecord(doseId: String) async throws -> Dose
    /// 잔소리(NOTI-4, NOTI-16)
    func nudge(doseId: String, recipientIds: [String], message: String) async throws
    /// 약 등록. 같은 가족에 같은 이름이 있으면 `medicationNameDuplicated`다(RX-10, RX-16)
    func createMedication(familyId: String, name: String, unit: DoseUnit, memo: String?) async throws -> Medication
    /// 약 수정. 처방한 적이 있는 약의 이름과 단위를 바꾸면 409다(RX-22)
    func updateMedication(medicationId: String, name: String, unit: DoseUnit, memo: String?) async throws -> Medication
    /// 약 삭제. 가족장만 한다(RX-18, RX-19)
    func deleteMedication(medicationId: String) async throws

    /// 처방 걸기. 같은 약의 진행 중인 처방이 있으면 `prescriptionAlreadyActive`다(RX-12, RX-17, 백엔드 spec 123)
    func createPrescription(petId: String, medicationId: String, draft: PrescriptionDraft) async throws -> Prescription
    /// 처방 수정. 시각, 양, 반복은 다음 날부터 적용한다. 며칠마다이면 `nextDoseDate`가 있다(RX-14, 백엔드 spec 125)
    func updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?
    ) async throws -> Prescription
    /// 처방 끝내기(RX-6, RX-21, 백엔드 spec 126)
    func endPrescription(prescriptionId: String) async throws
    /// 다시 먹이기. 내일부터 시작하고, 앞선 끝나는 날은 비운다(RX-8, 백엔드 spec 127)
    func reactivatePrescription(prescriptionId: String, endDate: LocalDate?) async throws
    /// 기록이 없는 처방의 삭제(RX-20, 백엔드 spec 128)
    func deletePrescription(prescriptionId: String) async throws

    /// 가족 만들기. 만든 회원이 가족장이다(FAM-8, FAM-10, 백엔드 spec 58)
    func createFamily(name: String) async throws -> Family
    /// 초대 코드의 가족 확인. 참여하지 않는다(FAM-13, 백엔드 spec 61)
    func checkInvite(code: String) async throws -> InviteCheck
    /// 초대 코드로 가족 참여. 이미 구성원이면 그대로다(FAM-13, 백엔드 spec 61)
    func joinFamily(familyId: String, code: String) async throws -> Family
    /// 반려동물 등록(PET-3, PET-4, PET-8, 백엔드 spec 107)
    func registerPet(familyId: String, species: PetSpecies, name: String, icon: String) async throws -> Pet
    /// 반려동물 정보 수정. 모든 구성원이 한다(PET-5, 백엔드 spec 108)
    func updatePet(familyId: String, petId: String, species: PetSpecies, name: String, icon: String) async throws -> Pet
    /// 반려동물 삭제. 처방도 함께 지운다. 기록이 있으면 `petHasRecords`다(PET-9, 백엔드 spec 108·133)
    func deletePet(familyId: String, petId: String) async throws
    /// 별로 보내기. 가족장만 한다(PET-6, 백엔드 spec 109)
    func starPet(familyId: String, petId: String) async throws
    /// 별로 보낸 것 되돌리기. 가족장만 한다(PET-7, 백엔드 spec 109)
    func unstarPet(familyId: String, petId: String) async throws
    /// 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62)
    func removalNotices() async throws -> [RemovalNotice]
    /// 내보내짐 안내 확인. 차단은 남는다(백엔드 spec 62 AC-15)
    func confirmRemovalNotice(familyId: String) async throws

    /// 초대 코드 만들기. 이전 코드는 쓸 수 없다. 가족장만 한다(FAM-12, 백엔드 spec 89 AC-3)
    func createInvite(familyId: String) async throws -> Invite
    /// 구성원 내보내기. 내보낸 회원은 차단된다. 가족장만 한다(FAM-14, 백엔드 spec 62)
    func removeMember(familyId: String, memberId: String) async throws
    /// 내보낸 사람. 가족장만 본다(FAM-20, 백엔드 spec 62 AC-8)
    func bans(familyId: String) async throws -> [BannedMember]
    /// 차단 해제. 구성원이 되지는 않는다(FAM-15, 백엔드 spec 62 AC-9)
    func unban(familyId: String, memberId: String) async throws

    /// 가족 이름 바꾸기. 가족장만 한다(FAM-9, FAM-10, 백엔드 spec 64 AC-1~AC-4)
    func renameFamily(familyId: String, name: String) async throws -> Family
    /// 가족 삭제. 가족장만, 다른 구성원이 없을 때만 한다. 있으면 409다(FAM-16, 백엔드 spec 64 AC-5·AC-6)
    func deleteFamily(familyId: String) async throws

    /// 내 닉네임과 아이콘 바꾸기. 두 값 모두 보낸다(MEM-10, MEM-11, 백엔드 spec 18)
    func updateProfile(nickname: String, icon: String) async throws -> Member
    /// 이 기기의 로그아웃. 다른 기기는 그대로다(MEM-5, 백엔드 spec 17 AC-6)
    func logout(refreshToken: String) async throws
    /// 이 로그인의 FCM 토큰을 등록한다. 로그아웃과 탈퇴에서는 서버가 지운다(백엔드 spec 193)
    func registerDeviceToken(refreshToken: String, deviceToken: String) async throws
    /// 탈퇴. 구성원이 있는 가족의 가족장은 그 가족마다 다음 가족장을 담는다(MEM-14, FAM-22, 백엔드 spec 20·65)
    /// `apple`은 Apple 회원이 Apple 토큰을 해지할 때 담는다(백엔드 spec 68)
    func withdraw(nextLeaders: [NextLeader], apple: AppleCredential?) async throws
}
