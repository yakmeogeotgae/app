package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 초대 코드로 확인한 가족. `joined`는 이미 그 가족의 구성원인지다(FAM-13, 백엔드 spec 61). */
@Serializable
data class InviteCheck(
    val familyId: String,
    val familyName: String,
    val joined: Boolean,
) {
    /** 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "InviteCheck(familyId=$familyId, joined=$joined, <redacted>)"
}
