package app.yakmeogeotgae.platform

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

private val CONFIG = AppleConfig("app.yakmeogeotgae.web", "https://api.example.com/apple/callback")

private object OtherLoginClient : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String = "other"
}

/** 액티비티, 매니페스트, 클라이언트의 연결(#42 AC-1, AC-2, AC-4) */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class AppleWiringTest {
    @get:Rule
    val hilt = HiltAndroidRule(this)

    @Inject lateinit var web: AppleWebLogin

    private var url = ""

    private fun signingIn(): Deferred<Result<String>> {
        val scope = CoroutineScope(Dispatchers.Unconfined) // lint-ui: allow 대기 지점까지 바로 실행한다
        return scope.async {
            runCatching {
                web.signIn(CONFIG) {
                    url = it
                    true
                }
            }
        }
    }

    @Test
    fun `콜백 주소는 AppleRedirectActivity가 열고 기다리던 로그인이 ID 토큰을 받는다 - #42 AC-1`() {
        hilt.inject()
        val result = signingIn()
        val state = url.substringAfter("state=")
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse("yakmeogeotgae://apple-callback?state=$state&id_token=id-token"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(ApplicationProvider.getApplicationContext<android.content.Context>().packageName)
        val resolved =
            ApplicationProvider
                .getApplicationContext<android.content.Context>()
                .packageManager
                .queryIntentActivities(intent, 0)
        assertEquals(listOf(AppleRedirectActivity::class.java.name), resolved.map { it.activityInfo.name })

        ActivityScenario
            .launch<AppleRedirectActivity>(
                intent.setClass(ApplicationProvider.getApplicationContext(), AppleRedirectActivity::class.java),
            ).close()

        assertEquals("id-token", result.getCompleted().getOrNull())
    }

    @Test
    fun `로그인을 기다리다 앱으로 돌아오면 취소다 - #42 AC-2`() {
        hilt.inject()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val result = signingIn()
            scenario.moveToState(Lifecycle.State.STARTED)
            assertTrue(result.isActive)

            scenario.moveToState(Lifecycle.State.RESUMED)

            assertSame(SocialLoginError.Canceled, result.getCompleted().exceptionOrNull())
        }
    }

    @Test
    fun `설정이 있을 때만 Apple 클라이언트다 - #42 AC-1, AC-4`() {
        assertTrue(appleLoginClientFor(CONFIG, AppleWebLogin(), { true }, OtherLoginClient) is AppleSocialLoginClient)
        assertSame(OtherLoginClient, appleLoginClientFor(null, AppleWebLogin(), { true }, OtherLoginClient))
    }
}
