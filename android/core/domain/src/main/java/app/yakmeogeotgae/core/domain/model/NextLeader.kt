package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 가족장이 탈퇴하며 정한 그 가족의 다음 가족장(FAM-22, 백엔드 spec 65의 `nextLeaders`). */
@Serializable
data class NextLeader(
    val familyId: String,
    val memberId: String,
) {
    /** 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "NextLeader(<redacted>)"
}
