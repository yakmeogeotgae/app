package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.data.auth.SignupResult
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.AppNotice
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseDayMark
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * 서버의 API. 구현은 [MockApiClient]이고, 실제 연결 단계에서 `LiveApiClient`를 더한다.
 * 실패하면 [ApiError]를 던진다.
 */
interface ApiClient {
    /** 로그인 만료(401)를 알리는 곳 */
    val sessionExpiry: SessionExpiry

    /** 최소 버전과 약관 변경. 로그인하지 않아도 읽는다 */
    suspend fun appNotice(): AppNotice

    /** 소셜 토큰으로 로그인. 가입한 회원이 없으면 [LoginResult.NeedsSignup]이다(MEM-1, MEM-3) */
    suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginResult

    /** 가입. 동의, 닉네임, 아이콘까지 마쳐야 회원이 생긴다(MEM-3) */
    suspend fun signup(request: SignupRequest): SignupResult

    /** 로그인한 회원 */
    suspend fun me(): Member

    /** 내 닉네임과 아이콘 바꾸기(MEM-10, MEM-11, 백엔드 spec 18) */
    suspend fun updateProfile(
        nickname: String,
        icon: String,
    ): Member

    /** 이 기기의 로그아웃(MEM-5, 백엔드 spec 17) */
    suspend fun logout(refreshToken: String)

    /** 이 로그인의 FCM 토큰을 등록한다. 로그아웃과 탈퇴에서는 서버가 지운다(백엔드 spec 193) */
    suspend fun registerDeviceToken(
        refreshToken: String,
        deviceToken: String,
    )

    /** 탈퇴. 가족장인 가족은 [nextLeaders]에 다음 가족장을 담는다(MEM-14, FAM-22, 백엔드 spec 20·65) */
    suspend fun withdraw(nextLeaders: List<NextLeader>)

    /** 내가 속한 가족 */
    suspend fun families(): List<Family>

    /** 가족의 반려동물. 별로 보낸 반려동물도 있다 */
    suspend fun pets(familyId: String): List<Pet>

    suspend fun medications(familyId: String): List<Medication>

    suspend fun prescriptions(familyId: String): List<Prescription>

    /** 그날(가족 시간대)의 복용, 예정 시각 순서 */
    suspend fun doses(
        familyId: String,
        date: LocalDate,
    ): List<Dose>

    /** 그 달에서 표시가 있는 날(DOSE-10, 백엔드 spec 168). [petId]가 없으면 함께 있는 모든 반려동물이다 */
    suspend fun doseMarks(
        familyId: String,
        month: YearMonth,
        petId: String?,
    ): List<DoseDayMark>

    /** 가족의 쓸 수 있는 초대 코드. 만든 적이 없거나 만료됐으면 null이다. 가족장만 본다(FAM-9, 백엔드 spec 89) */
    suspend fun invite(familyId: String): Invite?

    /** 가족의 구성원. 순서는 정하지 않았다(FAM-20, 백엔드 spec 59) */
    suspend fun members(familyId: String): List<FamilyMember>

    /** 먹였어요. `givenAt`은 따로 고른 실제 먹인 시각이다(DOSE-13) */
    suspend fun give(
        doseId: String,
        givenAt: Instant?,
    ): Dose

    /** 건너뛰기(DOSE-15) */
    suspend fun skip(
        doseId: String,
        reason: String?,
    ): Dose

    /** 내 기록의 취소(DOSE-7) */
    suspend fun cancelRecord(doseId: String): Dose

    /** 그 가족에서 지금 잔소리를 받을 수 없는 사람과 남은 초(NOTI-16, 백엔드 #197) */
    suspend fun nudgeWaits(familyId: String): List<NudgeWait>

    /** 잔소리(NOTI-4). 고른 사람 중 한 명이라도 대기 중이면 [ApiError.NudgeCooldown]이다(NOTI-16, 백엔드 #196) */
    suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    )

    /** 약 등록(RX-2, RX-10). 같은 이름이면 [ApiError.MedicationNameDuplicated]다(RX-16) */
    suspend fun createMedication(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication

    /** 약 수정. 처방한 적이 있는 약은 메모만 바뀐다(RX-22) */
    suspend fun updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication

    /** 약 삭제. 가족장만 한다(RX-18, RX-19) */
    suspend fun deleteMedication(medicationId: String)

    /** 처방 걸기. 같은 약의 진행 중인 처방이 있으면 `PrescriptionAlreadyActive`다(RX-12, RX-17, 백엔드 spec 123) */
    suspend fun createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft,
    ): Prescription

    /** 처방 수정. 시각, 양, 반복은 다음 날부터 적용한다. 며칠마다이면 [nextDoseDate]가 있다(RX-14, 백엔드 spec 125) */
    suspend fun updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?,
    ): Prescription

    /** 처방 끝내기(RX-6, RX-21, 백엔드 spec 126) */
    suspend fun endPrescription(prescriptionId: String)

    /** 다시 먹이기. 내일부터 시작하고, 앞선 끝나는 날은 비운다(RX-8, 백엔드 spec 127) */
    suspend fun reactivatePrescription(
        prescriptionId: String,
        endDate: LocalDate?,
    )

    /** 기록이 없는 처방의 삭제(RX-20, 백엔드 spec 128) */
    suspend fun deletePrescription(prescriptionId: String)

    /** 가족 만들기. 만든 회원이 가족장이다(FAM-8, FAM-10, 백엔드 spec 58) */
    suspend fun createFamily(name: String): Family

    /** 초대 코드의 가족 확인. 참여하지 않는다(FAM-13, 백엔드 spec 61) */
    suspend fun checkInvite(code: String): InviteCheck

    /** 초대 코드로 가족 참여. 이미 구성원이면 그대로다(FAM-13, 백엔드 spec 61) */
    suspend fun joinFamily(
        familyId: String,
        code: String,
    ): Family

    /** 반려동물 등록(PET-3, PET-4, PET-8, 백엔드 spec 107) */
    suspend fun registerPet(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet

    /** 반려동물 정보 수정. 모든 구성원이 한다(PET-5, 백엔드 spec 108) */
    suspend fun updatePet(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet

    /** 반려동물 삭제. 처방도 함께 지운다. 기록이 있으면 [ApiError.PetHasRecords]다(PET-9, 백엔드 spec 108·133) */
    suspend fun deletePet(
        familyId: String,
        petId: String,
    )

    /** 별로 보내기. 가족장만 한다(PET-6, 백엔드 spec 109) */
    suspend fun starPet(
        familyId: String,
        petId: String,
    )

    /** 별로 보낸 것 되돌리기. 가족장만 한다(PET-7, 백엔드 spec 109) */
    suspend fun unstarPet(
        familyId: String,
        petId: String,
    )

    /** 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62) */
    suspend fun removalNotices(): List<RemovalNotice>

    /** 내보내짐 안내 확인. 차단은 남는다(백엔드 spec 62 AC-15) */
    suspend fun confirmRemovalNotice(familyId: String)

    /** 초대 코드 만들기. 이전 코드는 쓸 수 없다. 가족장만 한다(FAM-12, 백엔드 spec 89 AC-3) */
    suspend fun createInvite(familyId: String): Invite

    /** 구성원 내보내기. 내보낸 회원은 차단된다. 가족장만 한다(FAM-14, 백엔드 spec 62) */
    suspend fun removeMember(
        familyId: String,
        memberId: String,
    )

    /** 내보낸 사람. 가족장만 본다(FAM-20, 백엔드 spec 62 AC-8) */
    suspend fun bans(familyId: String): List<BannedMember>

    /** 차단 해제. 구성원이 되지는 않는다(FAM-15, 백엔드 spec 62 AC-9) */
    suspend fun unban(
        familyId: String,
        memberId: String,
    )

    /** 가족 이름 바꾸기. 가족장만 한다(FAM-9, FAM-10, 백엔드 spec 64 AC-1~AC-4) */
    suspend fun renameFamily(
        familyId: String,
        name: String,
    ): Family

    /** 가족 삭제. 가족장만, 다른 구성원이 없을 때만 한다. 있으면 409다(FAM-16, 백엔드 spec 64 AC-5·AC-6) */
    suspend fun deleteFamily(familyId: String)
}
