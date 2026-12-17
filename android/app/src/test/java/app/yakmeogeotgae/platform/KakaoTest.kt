package app.yakmeogeotgae.platform

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchScreen
import com.kakao.sdk.common.model.AuthError
import com.kakao.sdk.common.model.AuthErrorCause
import com.kakao.sdk.common.model.AuthErrorResponse
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private class Cancel : Exception()

private class FakeKakao : KakaoGateway {
    var talk: Result<String> = Result.success("talk-token")
    var account: Result<String> = Result.success("account-token")
    var shareFails = false
    var holdsShare = false
    val calls = mutableListOf<String>()

    override suspend fun loginWithTalk(): String {
        calls += "talk"
        return talk.getOrThrow()
    }

    override suspend fun loginWithAccount(): String {
        calls += "account"
        return account.getOrThrow()
    }

    override fun clearToken() {
        calls += "clear"
    }

    override fun isCancel(error: Throwable): Boolean = error is Cancel

    override fun shareText(
        text: String,
        onDone: (sent: Boolean) -> Unit,
    ) {
        calls += "share $text"
        if (!holdsShare) onDone(!shareFails)
    }
}

private class OtherLogin : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String = "other-${provider.name}"
}

@RunWith(RobolectricTestRunner::class)
class KakaoTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val kakao = FakeKakao()
    private val client = KakaoSocialLoginClient(kakao, OtherLogin())

    private suspend fun error(): SocialLoginError? =
        try {
            client.signIn(SocialProvider.KAKAO)
            null
        } catch (e: SocialLoginError) {
            e
        }

    @Test
    fun `카카오톡으로 로그인하고 SDK의 토큰을 지운다 - #41 AC-1, AC-5`() =
        runTest {
            assertEquals("talk-token", client.signIn(SocialProvider.KAKAO))
            assertEquals(listOf("talk", "clear"), kakao.calls)
        }

    @Test
    fun `카카오톡이 없거나 로그인이 실패하면 카카오계정으로 로그인한다 - #41 AC-2`() =
        runTest {
            kakao.talk = Result.failure(IllegalStateException())
            assertEquals("account-token", client.signIn(SocialProvider.KAKAO))
            assertEquals(listOf("talk", "account", "clear"), kakao.calls)
        }

    @Test
    fun `카카오톡에서 취소하면 카카오계정을 열지 않는다 - #41 AC-3`() =
        runTest {
            kakao.talk = Result.failure(Cancel())
            assertEquals(SocialLoginError.Canceled, error())
            assertEquals(listOf("talk"), kakao.calls)
        }

    @Test
    fun `카카오계정에서 취소하면 취소다 - #41 AC-3`() =
        runTest {
            kakao.talk = Result.failure(IllegalStateException())
            kakao.account = Result.failure(Cancel())
            assertEquals(SocialLoginError.Canceled, error())
        }

    @Test
    fun `취소가 아닌 오류는 실패다 - #41 AC-4`() =
        runTest {
            kakao.talk = Result.failure(IllegalStateException())
            kakao.account = Result.failure(IllegalStateException())
            assertEquals(SocialLoginError.Failed, error())
        }

    @Test
    fun `Apple은 카카오 SDK를 부르지 않는다 - #41`() =
        runTest {
            assertEquals("other-APPLE", client.signIn(SocialProvider.APPLE))
            assertTrue(kakao.calls.isEmpty())
        }

    @Test
    fun `SDK의 취소와 동의 거절만 취소로 본다 - #41 AC-3, AC-4`() {
        val gateway = LiveKakaoGateway(application, CurrentActivity())
        val denied = AuthError(302, AuthErrorCause.AccessDenied, AuthErrorResponse("access_denied", ""))
        assertTrue(gateway.isCancel(ClientError(ClientErrorCause.Cancelled)))
        assertTrue(gateway.isCancel(denied))
        assertFalse(gateway.isCancel(ClientError(ClientErrorCause.Unknown)))
        assertFalse(gateway.isCancel(IllegalStateException()))
    }

    @Test
    fun `비었거나 임시 값인 앱 키는 없는 것으로 본다 - #41 AC-6`() {
        assertNull(KakaoAppKey.of(""))
        assertNull(KakaoAppKey.of("PLACEHOLDER_KAKAO_NATIVE_APP_KEY"))
        assertEquals("abc123", KakaoAppKey.of("abc123"))
    }

    @Test
    fun `앱 키가 있고 시작 인자가 없을 때만 실제 SDK를 쓴다 - #41 AC-1, AC-6, AC-8`() {
        val device = "google/pixel"
        assertTrue(usesKakaoSdk("abc123", LaunchOptions(), device))
        assertFalse(usesKakaoSdk(null, LaunchOptions(), device))
        assertFalse(usesKakaoSdk("abc123", LaunchOptions(screen = LaunchScreen.LOGIN), device))
        assertFalse(usesKakaoSdk("abc123", LaunchOptions(), "robolectric"))
    }

    @Test
    fun `실제 SDK를 쓰면 로그인과 공유가 카카오 구현이고, 아니면 목과 시스템 공유다 - #41 AC-1, AC-6, AC-8, AC-9`() {
        val others = OtherLogin()
        val system = SystemInviteSender(application)
        assertTrue(socialLoginClientFor(true, kakao, others) is KakaoSocialLoginClient)
        assertSame(others, socialLoginClientFor(false, kakao, others))
        assertTrue(inviteSenderFor(true, application, kakao, system) is KakaoInviteSender)
        assertSame(system, inviteSenderFor(false, application, kakao, system))
    }

    private fun invite(): KakaoInviteSender = KakaoInviteSender(application, kakao, SystemInviteSender(application))

    private fun openedChooser(): Boolean = shadowOf(application).nextStartedActivity?.action == Intent.ACTION_CHOOSER

    @Test
    fun `카카오톡 공유로 같은 메시지를 보낸다 - #41 AC-8`() {
        invite().share("태풍이", "콩이네", "KG4A2P")
        assertEquals(listOf("share 태풍이 약먹었개 콩이네에 초대했어요. 초대 코드 KG4A2P · 24시간 동안 쓸 수 있어요"), kakao.calls)
        assertFalse(openedChooser())
    }

    @Test
    fun `보내는 중에 다시 누르면 무시한다 - #41 AC-8`() {
        kakao.holdsShare = true
        val sender = invite()
        repeat(2) { sender.share("태풍이", "콩이네", "KG4A2P") }
        assertEquals(1, kakao.calls.size)
    }

    @Test
    fun `카카오톡으로 보내지 못하면 시스템 공유 창을 연다 - #41 AC-9`() {
        kakao.shareFails = true
        invite().share("태풍이", "콩이네", "KG4A2P")
        assertTrue(openedChooser())
    }
}
