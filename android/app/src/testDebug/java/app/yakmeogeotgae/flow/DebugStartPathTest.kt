package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 디버그 시작 화면(`yakScreen`)이 그 화면으로 바로 연다. 스크린샷 경로가 깨지지 않게 한다. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DebugStartPathTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private fun open(screen: String): ActivityScenario<MainActivity> {
        hilt.inject()
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).putExtra("yakScreen", screen)
        return ActivityScenario.launch(intent)
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `yakScreen terms로 열면 약관 화면이 보인다`() {
        open("terms").use { waitFor("TermsAll") }
    }

    @Test
    fun `yakScreen signupProfile로 열면 가입 프로필 화면이 보인다`() {
        open("signupProfile").use { waitFor("SignupProfileScreen") }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
