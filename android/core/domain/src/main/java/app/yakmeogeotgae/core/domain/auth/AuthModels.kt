package app.yakmeogeotgae.core.domain.auth

import kotlinx.serialization.Serializable

/** 소셜 로그인 수단(MEM-1). JSON 값은 백엔드 spec 15·19의 `provider`다. */
@Serializable
enum class SocialProvider {
    KAKAO,
    APPLE,
}

/** 서버가 준 토큰. Keystore로 암호화한 DataStore에만 둔다(ADR-0010). 로그에 남기지 않는다. */
@Serializable
data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
) {
    /** 실수로 로그에 찍혀도 원문이 나오지 않게 한다. */
    override fun toString(): String = "AuthTokens(<redacted>)"
}

/** 가입 요청(백엔드 spec 15 `POST /v1/members`). 동의 3개는 MEM-13이다. */
@Serializable
data class SignupRequest(
    val provider: SocialProvider,
    val providerToken: String,
    val nickname: String,
    val profileIcon: String,
    val termsAgreed: Boolean,
    val privacyAgreed: Boolean,
    val ageConfirmed: Boolean,
) {
    /** 소셜 토큰과 닉네임을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "SignupRequest(provider=$provider, <redacted>)"
}
