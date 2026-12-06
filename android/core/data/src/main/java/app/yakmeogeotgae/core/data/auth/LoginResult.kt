package app.yakmeogeotgae.core.data.auth

import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.model.Member

/** 로그인의 결과. 그 소셜 계정으로 가입한 회원이 없으면 [NeedsSignup]이다(백엔드 spec 21 AC-3 `MEMBER_NOT_SIGNED_UP`). */
sealed interface LoginResult {
    data class SignedIn(
        val tokens: AuthTokens,
    ) : LoginResult

    data object NeedsSignup : LoginResult
}

/** 가입의 결과(백엔드 spec 15 AC-1). */
data class SignupResult(
    val tokens: AuthTokens,
    val member: Member,
) {
    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "SignupResult(<redacted>)"
}
