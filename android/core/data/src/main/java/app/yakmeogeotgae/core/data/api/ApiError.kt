package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.domain.model.DoseRecord
import kotlinx.serialization.Serializable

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
)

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
