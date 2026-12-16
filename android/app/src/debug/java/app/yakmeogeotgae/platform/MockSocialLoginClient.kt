package app.yakmeogeotgae.platform

import app.yakmeogeotgae.core.domain.auth.SocialProvider

/** SDK를 연결하기 전의 목. 정한 결과를 그대로 준다. 기본은 성공이다. */
class MockSocialLoginClient(
    private val failure: SocialLoginError? = null,
) : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String {
        failure?.let { throw it }
        return "PLACEHOLDER_${provider.name}_TOKEN"
    }
}
