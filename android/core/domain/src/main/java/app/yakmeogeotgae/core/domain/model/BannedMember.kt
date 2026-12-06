@file:UseSerializers(ServerDateTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 가족장이 내보내 그 가족에서 차단된 회원(FAM-14, FAM-15, 백엔드 spec 62). iOS `BannedMember`와 같다. */
@Serializable
data class BannedMember(
    val id: String,
    val nickname: String?,
    val icon: String?,
    /** 내보낸 시각. 백엔드가 아직 내려 주지 않아 없는 경우가 있다(spec #33 "AI가 정한 것") */
    val bannedAt: Instant?,
) {
    /** 닉네임을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "BannedMember(id=$id, <redacted>)"
}
