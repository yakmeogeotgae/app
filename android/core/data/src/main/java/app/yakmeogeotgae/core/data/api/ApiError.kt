package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.domain.model.DoseRecord
import kotlinx.serialization.Serializable
import java.time.Instant

/** 409 응답의 종류(04 9절). */
sealed interface ApiConflict {
    /** 이미 기록됨. 먼저 기록한 사람, 시각, 먹임인지 건너뜀인지를 담는다(DOSE-3, DOSE-4) */
    data class AlreadyRecorded(
        val record: DoseRecord,
    ) : ApiConflict {
        /** 투약 기록과 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). iOS `ApiConflict.description`과 같다. */
        override fun toString(): String = "AlreadyRecorded"
    }

    /** 그사이 바뀜. 화면은 새로 불러온다 */
    data object Stale : ApiConflict
}

/** 잔소리를 아직 받을 수 없는 사람과 남은 초(NOTI-16). */
@Serializable
data class NudgeWait(
    val memberId: String,
    val remainingSeconds: Int,
) {
    /** 회원 ID를 로그에 남기지 않는다 */
    override fun toString(): String = "NudgeWait(remainingSeconds=$remainingSeconds)"
}

/**
 * ApiClient가 던지는 오류. Repository가 화면용 `AppError`로 바꾼다(architecture.md).
 * 값이 없는 오류는 하나뿐인 객체라 스택 트레이스와 suppressed 목록을 남기지 않는다(쌓이지 않게).
 */
sealed class ApiError : Exception(null, null, false, false) {
    /** 400 입력이 규칙 밖 */
    data object BadRequest : ApiError()

    /** 401 로그인 만료 */
    data object Unauthorized : ApiError()

    /** 403 권한 없음 (가족장 아님, 다른 사람의 기록) */
    data object Forbidden : ApiError()

    /** 404 없음 */
    data object NotFound : ApiError()

    /** 409 */
    data class Conflict(
        val conflict: ApiConflict,
    ) : ApiError() {
        /** 투약 기록과 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). */
        override fun toString(): String = "ApiError.Conflict(${conflict::class.simpleName})"
    }

    /** 409 그 소셜 계정으로 이미 가입함(백엔드 spec 15 `MEMBER_ALREADY_SIGNED_UP`) */
    data object AlreadySignedUp : ApiError()

    /** 403 그 가족에서 차단됨(백엔드 spec 62 `FAMILY_BANNED`, FAM-14) */
    data object FamilyBanned : ApiError()

    /** 429 초대 코드를 여러 번 틀려 [until]까지 막힘(백엔드 spec 63 `FAMILY_INVITE_ATTEMPT_LIMITED`, FAM-21) */
    data class InviteLimited(
        val until: Instant,
    ) : ApiError()

    /** 409 같은 가족에 같은 이름의 반려동물이 있음(백엔드 spec 107 `PET_NAME_DUPLICATED`, PET-8) */
    data object PetNameDuplicated : ApiError()

    /** 409 먹임이나 건너뛰기 기록이 있는 반려동물은 삭제하지 못함(PET-9) */
    data object PetHasRecords : ApiError()

    /** 409 같은 가족에 같은 이름의 약이 있음(RX-16) */
    data object MedicationNameDuplicated : ApiError()

    /** 409 그 반려동물에게 같은 약의 진행 중인 처방이 있음(RX-17, 백엔드 spec 123) */
    data object PrescriptionAlreadyActive : ApiError()

    /** 409 탈퇴하려면 다음 가족장을 정해야 함(백엔드 spec 65 `FAMILY_NEXT_LEADER_REQUIRED`, FAM-22) */
    data object NextLeaderRequired : ApiError()

    /** 429 받는 사람이 모두 잔소리 대기 중 */
    data class NudgeCooldown(
        val waits: List<NudgeWait>,
    ) : ApiError() {
        /** 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). */
        override fun toString(): String = "ApiError.NudgeCooldown(${waits.size})"
    }

    /** 5xx */
    data object Server : ApiError()
}
