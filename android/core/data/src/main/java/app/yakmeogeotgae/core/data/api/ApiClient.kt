package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.data.auth.SignupResult
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate

/** 잔소리를 보낸 결과. 일부가 대기 중이면 그 사람은 `waiting`에 있다(NOTI-16). */
@Serializable
data class NudgeResult(
    val sentTo: List<String>,
    val waiting: List<NudgeWait>,
)

/**
 * 서버의 API. 구현은 [MockApiClient]이고, 실제 연결 단계에서 `LiveApiClient`를 더한다.
 * 실패하면 [ApiError]를 던진다.
 */
interface ApiClient {
    /** 소셜 토큰으로 로그인. 가입한 회원이 없으면 [LoginResult.NeedsSignup]이다(MEM-1, MEM-3) */
    suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginResult

    /** 가입. 동의, 닉네임, 아이콘까지 마쳐야 회원이 생긴다(MEM-3) */
    suspend fun signup(request: SignupRequest): SignupResult

    /** 로그인한 회원 */
    suspend fun me(): Member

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

    /** 가족의 초대 코드. 만든 적이 없으면 null이다 */
    suspend fun invite(familyId: String): Invite?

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

    /** 잔소리(NOTI-4, NOTI-16) */
    suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    ): NudgeResult

    /** 약 삭제. 가족장만 한다(RX-18, RX-19) */
    suspend fun deleteMedication(medicationId: String)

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

    /** 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62) */
    suspend fun removalNotices(): List<RemovalNotice>

    /** 내보내짐 안내 확인. 차단은 남는다(백엔드 spec 62 AC-15) */
    suspend fun confirmRemovalNotice(familyId: String)
}
