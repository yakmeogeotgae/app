package app.yakmeogeotgae.platform

import app.yakmeogeotgae.core.domain.auth.SocialProvider
import kotlin.coroutines.cancellation.CancellationException

/** 카카오는 SDK로, 그 밖의 수단은 [others]로 로그인한다(spec #41). Apple은 #42에서 붙인다. */
class KakaoSocialLoginClient(
    private val kakao: KakaoGateway,
    private val others: SocialLoginClient,
) : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String {
        if (provider != SocialProvider.KAKAO) return others.signIn(provider)
        return try {
            kakaoToken().also { kakao.clearToken() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw if (kakao.isCancel(e)) SocialLoginError.Canceled else SocialLoginError.Failed
        }
    }

    /** 카카오톡으로 로그인하고, 취소가 아닌 이유로 실패하면 카카오계정(웹)으로 한다(AC-1, AC-2). */
    private suspend fun kakaoToken(): String =
        try {
            kakao.loginWithTalk()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (kakao.isCancel(e)) throw e
            kakao.loginWithAccount()
        }
}
