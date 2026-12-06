package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 복용의 상태(04 9절). 취소는 상태가 아니라 기록에 남는 흔적이다. */
@Serializable
enum class DoseStatus {
    /** 아직 먹이지 않음 */
    PENDING,

    /** 먹임 */
    GIVEN,

    /** 건너뜀 */
    SKIPPED,

    /** 놓침 */
    MISSED,
}
