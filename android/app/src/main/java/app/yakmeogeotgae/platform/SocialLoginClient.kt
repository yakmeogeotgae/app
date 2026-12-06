package app.yakmeogeotgae.platform

import app.yakmeogeotgae.core.domain.auth.SocialProvider

/** 소셜 로그인이 끝나지 않은 이유(MEM-1, 10-exceptions 1절). */
sealed class SocialLoginError : Exception(null, null, false, false) {
    /** 사용자가 취소함. 아무것도 보여 주지 않는다 */
    data object Canceled : SocialLoginError()

    /** 네트워크, SDK 오류. 로그인하지 못했어요 다이얼로그를 보여 준다 */
    data object Failed : SocialLoginError()
}

/**
 * 카카오·Apple SDK의 로그인. 성공하면 서버에 넘길 소셜 토큰을 준다. 실패하면 [SocialLoginError]를 던진다.
 * 실제 구현은 #41(카카오), #42(Apple)의 Android 짝에서 이 인터페이스 뒤에 더한다.
 */
interface SocialLoginClient {
    suspend fun signIn(provider: SocialProvider): String
}

/** SDK를 연결하기 전의 목. 정한 결과를 그대로 준다. 기본은 성공이다. */
class MockSocialLoginClient(
    private val failure: SocialLoginError? = null,
) : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String {
        failure?.let { throw it }
        return "PLACEHOLDER_${provider.name}_TOKEN"
    }
}
