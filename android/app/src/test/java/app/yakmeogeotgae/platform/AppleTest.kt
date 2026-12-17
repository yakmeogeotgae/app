package app.yakmeogeotgae.platform

import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchScreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val CONFIG = AppleConfig("app.yakmeogeotgae.web", "https://api.example.com/apple/callback")

private class OtherSocial : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String = "other-${provider.name}"
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppleTest {
    private val web = AppleWebLogin()
    private val opened = mutableListOf<String>()
    private var opens = true
    private val client =
        AppleSocialLoginClient(CONFIG, web, { url -> opens.also { opened += url } }, OtherSocial())

    private val state: String get() = opened.last().substringAfter("state=")

    private fun TestScope.signingIn() =
        async { runCatching { client.signIn(SocialProvider.APPLE) } }
            .also { runCurrent() }

    @Test
    fun `인가 주소에 Services ID와 콜백을 담고 scope는 담지 않는다 - #42 AC-1`() {
        assertEquals(
            "https://appleid.apple.com/auth/authorize?client_id=app.yakmeogeotgae.web" +
                "&redirect_uri=https%3A%2F%2Fapi.example.com%2Fapple%2Fcallback" +
                "&response_type=code%20id_token&response_mode=form_post&state=s1",
            CONFIG.authorizeUrl("s1"),
        )
    }

    @Test
    fun `돌아온 ID 토큰을 준다 - #42 AC-1`() =
        runTest {
            val result = signingIn()
            assertTrue(web.deliver(state, "id-token", null))
            web.onAppResumed()
            assertEquals("id-token", result.await().getOrNull())
        }

    @Test
    fun `Apple이 아닌 수단은 그대로 맡긴다 - #42 AC-1`() =
        runTest {
            assertEquals("other-KAKAO", client.signIn(SocialProvider.KAKAO))
            assertTrue(opened.isEmpty())
        }

    @Test
    fun `결과 없이 앱으로 돌아오거나 취소 응답이면 취소다 - #42 AC-2`() =
        runTest {
            val closed = signingIn()
            web.onAppResumed()
            assertEquals(SocialLoginError.Canceled, closed.await().exceptionOrNull())

            val canceled = signingIn()
            web.deliver(state, null, "user_cancelled_authorize")
            assertEquals(SocialLoginError.Canceled, canceled.await().exceptionOrNull())
        }

    @Test
    fun `오류 응답, ID 토큰 없음, 열지 못함은 실패다 - #42 AC-3`() =
        runTest {
            val error = signingIn()
            web.deliver(state, null, "invalid_request")
            assertEquals(SocialLoginError.Failed, error.await().exceptionOrNull())

            val missing = signingIn()
            web.deliver(state, null, null)
            assertEquals(SocialLoginError.Failed, missing.await().exceptionOrNull())

            opens = false
            assertEquals(SocialLoginError.Failed, signingIn().await().exceptionOrNull())
        }

    @Test
    fun `state가 다르거나 기다리는 로그인이 없으면 버린다 - #42 AC-6`() =
        runTest {
            assertFalse(web.deliver("any", "id-token", null))
            val result = signingIn()
            assertFalse(web.deliver("forged", "other-token", null))
            assertTrue(web.deliver(state, "id-token", null))
            assertEquals("id-token", result.await().getOrNull())
            assertFalse(web.deliver(state, "id-token", null))
        }

    @Test
    fun `설정이 없거나 임시 값이거나 시작 인자가 있으면 목이다 - #42 AC-4`() {
        assertNull(AppleConfig.of("", CONFIG.redirectUrl))
        assertNull(AppleConfig.of(CONFIG.serviceId, "PLACEHOLDER_APPLE_REDIRECT_URL"))
        assertTrue(usesAppleLogin(CONFIG, LaunchOptions(), "device"))
        assertFalse(usesAppleLogin(null, LaunchOptions(), "device"))
        assertFalse(usesAppleLogin(CONFIG, LaunchOptions(screen = LaunchScreen.LOGIN), "device"))
        assertFalse(usesAppleLogin(CONFIG, LaunchOptions(), "robolectric"))
    }
}
