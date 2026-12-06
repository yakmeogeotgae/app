package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 약의 단위(RX-15). 화면의 글자는 문구 키로 바꾼다. */
@Serializable
enum class DoseUnit {
    /** 정 */
    TABLET,

    /** ml */
    ML,

    /** mg */
    MG,

    /** 포 */
    PACKET,

    /** 캡슐 */
    CAPSULE,

    /** 방울 */
    DROP,

    /** 개 */
    PIECE,

    /** 스푼 */
    SPOON,

    /** 회 */
    TIMES,
}

/** 가족의 약 목록에 있는 약(RX-2). */
@Serializable
data class Medication(
    val id: String,
    val familyId: String,
    val name: String,
    val unit: DoseUnit,
    val memo: String?,
)
