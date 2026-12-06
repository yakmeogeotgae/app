package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62). */
@Serializable
data class RemovalNotice(
    val familyId: String,
    val familyName: String,
) {
    /** 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "RemovalNotice(familyId=$familyId, <redacted>)"
}
