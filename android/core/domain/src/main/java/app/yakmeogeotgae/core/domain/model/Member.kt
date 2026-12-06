package app.yakmeogeotgae.core.domain.model

import kotlinx.serialization.Serializable

/** 회원. 다른 모델은 회원을 `id`로 가리킨다. */
@Serializable
data class Member(
    val id: String,
    /** 탈퇴한 회원은 없다(MEM-15). */
    val nickname: String?,
    /** 준비된 아이콘의 이름(`sun`, `flower` …). 화면이 `MemberIcon`으로 바꾼다. 탈퇴한 회원은 없다. */
    val icon: String?,
) {
    /** 탈퇴한 회원의 기록에는 닉네임과 아이콘이 남지 않는다(MEM-15, R-MEMBER-4). */
    val isWithdrawn: Boolean
        get() = nickname == null
}
