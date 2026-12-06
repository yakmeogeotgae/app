import Foundation

/// 잔소리를 보낸 결과. 일부가 대기 중이면 그 사람은 `waiting`에 있다(NOTI-16).
public struct NudgeResult: Sendable, Codable, Equatable {
    public let sentTo: [String]
    public let waiting: [NudgeWait]

    public init(sentTo: [String], waiting: [NudgeWait]) {
        self.sentTo = sentTo
        self.waiting = waiting
    }
}

/// 서버의 API. 구현은 `MockApiClient`이고, 실제 연결 단계에서 `LiveApiClient`를 더한다.
/// 실패하면 `ApiError`를 던진다.
public protocol ApiClient: Sendable {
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
    /// 가족의 초대 코드. 만든 적이 없으면 nil이다
    func invite(familyId: String) async throws -> Invite?

    /// 먹였어요. `givenAt`은 따로 고른 실제 먹인 시각이다(DOSE-13)
    func give(doseId: String, givenAt: Date?) async throws -> Dose
    /// 건너뛰기(DOSE-15)
    func skip(doseId: String, reason: String?) async throws -> Dose
    /// 내 기록의 취소(DOSE-7)
    func cancelRecord(doseId: String) async throws -> Dose
    /// 잔소리(NOTI-4, NOTI-16)
    func nudge(doseId: String, recipientIds: [String], message: String) async throws -> NudgeResult
    /// 약 삭제. 가족장만 한다(RX-18, RX-19)
    func deleteMedication(medicationId: String) async throws

    /// 가족 만들기. 만든 회원이 가족장이다(FAM-8, FAM-10, 백엔드 spec 58)
    func createFamily(name: String) async throws -> Family
    /// 초대 코드의 가족 확인. 참여하지 않는다(FAM-13, 백엔드 spec 61)
    func checkInvite(code: String) async throws -> InviteCheck
    /// 초대 코드로 가족 참여. 이미 구성원이면 그대로다(FAM-13, 백엔드 spec 61)
    func joinFamily(familyId: String, code: String) async throws -> Family
    /// 반려동물 등록(PET-3, PET-4, PET-8, 백엔드 spec 107)
    func registerPet(familyId: String, species: PetSpecies, name: String, icon: String) async throws -> Pet
    /// 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62)
    func removalNotices() async throws -> [RemovalNotice]
    /// 내보내짐 안내 확인. 차단은 남는다(백엔드 spec 62 AC-15)
    func confirmRemovalNotice(familyId: String) async throws
}
