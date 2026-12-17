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
 * 카카오는 [KakaoSocialLoginClient], Apple은 [AppleSocialLoginClient]다.
 */
interface SocialLoginClient {
    suspend fun signIn(provider: SocialProvider): String
}

/** 실제 SDK가 없는 수단. 릴리스의 끝에 두고, 부르면 실패로 알린다 */
class UnavailableSocialLoginClient : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String = throw SocialLoginError.Failed
}
