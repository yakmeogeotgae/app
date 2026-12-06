@file:UseSerializers(ServerDateTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 가족 안의 구성원(백엔드 spec 59). [leader]는 가족장인지다(FAM-20). iOS `FamilyMember`와 같다. */
@Serializable
data class FamilyMember(
    val id: String,
    val nickname: String?,
    val icon: String?,
    val leader: Boolean,
    /** 그 가족에 참여한 시각. 백엔드가 아직 내려 주지 않아 없는 경우가 있다(spec #33 "AI가 정한 것") */
    val joinedAt: Instant?,
) {
    /** 닉네임을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "FamilyMember(id=$id, leader=$leader, <redacted>)"
}
