package app.yakmeogeotgae.core.data.api

import kotlinx.coroutines.CancellationException
import java.io.IOException

/**
 * 화면이 다루는 오류(architecture.md 상태와 데이터 흐름). Repository가 [ApiError]와 네트워크 오류를 바꾼다.
 * 보여 줄 것은 `docs/04-native-spec.md` 9절과 `10-exceptions-and-copy.md` 7절이다. iOS `AppError`와 같다.
 */
sealed class AppError : Exception(null, null, false, false) {
    data class Conflict(
        val conflict: ApiConflict,
    ) : AppError() {
        override fun toString(): String = "AppError.Conflict(${conflict::class.simpleName})"
    }

    data class Cooldown(
        val waits: List<NudgeWait>,
    ) : AppError() {
        override fun toString(): String = "AppError.Cooldown(${waits.size})"
    }

    data object Forbidden : AppError()

    data object NotFound : AppError()

    data object Unauthorized : AppError()

    data object Offline : AppError()

    data object Server : AppError()

    companion object {
        /**
         * 오류를 [AppError]로 바꾼다. [CancellationException]은 바꾸지 않고 다시 던진다(코루틴의 취소를 지킨다).
         * 연결 실패와 시간 초과(`IOException`)는 [Offline]이다. iOS의 `URLError` 변환과 같은 뜻이다.
         */
        fun from(error: Throwable): AppError =
            when (error) {
                is CancellationException -> throw error
                is AppError -> error
                is ApiError -> from(error)
                is IOException -> Offline
                else -> Server
            }

        private fun from(error: ApiError): AppError =
            when (error) {
                is ApiError.Conflict -> Conflict(error.conflict)
                // 삭제는 Repository가 먼저 결과로 바꾼다.
                ApiError.PetHasRecords -> Conflict(ApiConflict.Stale)
                is ApiError.NudgeCooldown -> Cooldown(error.waits)
                ApiError.Forbidden, ApiError.FamilyBanned -> Forbidden
                ApiError.NotFound -> NotFound
                ApiError.Unauthorized -> Unauthorized
                // 앱이 입력을 먼저 검사하므로 400과 가입 충돌은 서버의 문제로 본다.
                // 가입 충돌, 입력 제한, 같은 이름은 Repository가 먼저 결과로 바꾼다. 여기 오면 서버의 문제로 본다.
                ApiError.BadRequest,
                ApiError.AlreadySignedUp,
                is ApiError.InviteLimited,
                ApiError.PetNameDuplicated,
                ApiError.MedicationNameDuplicated,
                ApiError.PrescriptionAlreadyActive,
                ApiError.NextLeaderRequired,
                ApiError.Server,
                -> Server
            }
    }
}
