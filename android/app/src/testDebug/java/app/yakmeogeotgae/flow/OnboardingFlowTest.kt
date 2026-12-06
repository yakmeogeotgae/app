package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 로그인 → 약관 → 가입 프로필 경로와 뒤로 가기 [#19 AC-3, AC-12, AC-25] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class OnboardingFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        hilt.inject()
        // 디버그 시작 인자로 로그인 화면부터 연다. 소셜 계정은 회원이 아니다(목 API 기본값).
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", "login")
        scenario = ActivityScenario.launch(intent)
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    private fun waitFor(tag: String) = compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun hasTag(tag: String) =
        androidx.compose.ui.test
            .hasTestTag(tag)

    private fun pressSystemBack() = scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun `회원이 아닌 소셜 계정으로 로그인하면 약관으로 가고 모두 동의하면 가입 프로필로 간다 (#19 AC-3, AC-13)`() {
        compose.onNodeWithTag("LoginKakao").performClick()
        waitFor("TermsAll")

        compose.onNodeWithTag("TermsAll").performClick()
        compose.onNodeWithTag("TermsContinue").performClick()

        waitFor("SignupProfileScreen")
    }

    @Test
    fun `가입 프로필에서 시스템 뒤로 가기로 약관에 돌아오면 체크가 그대로다 (#19 AC-25)`() {
        compose.onNodeWithTag("LoginKakao").performClick()
        waitFor("TermsAll")
        compose.onNodeWithTag("TermsService").performClick()
        compose.onNodeWithTag("TermsPrivacy").performClick()
        compose.onNodeWithTag("TermsAge").performClick()
        compose.onNodeWithTag("TermsContinue").performClick()
        waitFor("SignupProfileScreen")

        pressSystemBack()

        waitFor("TermsAll")
        compose.onNodeWithTag("TermsService").assertIsOn()
        compose.onNodeWithTag("TermsPrivacy").assertIsOn()
        compose.onNodeWithTag("TermsAge").assertIsOn()
    }

    @Test
    fun `약관에서 시스템 뒤로 가기로 로그인에 돌아가고 다시 오면 체크가 비어 있다 (#19 AC-25, AC-11)`() {
        compose.onNodeWithTag("LoginKakao").performClick()
        waitFor("TermsAll")
        compose.onNodeWithTag("TermsService").performClick()

        pressSystemBack()
        waitFor("LoginKakao")
        compose.onNodeWithTag("LoginKakao").performClick()

        waitFor("TermsAll")
        compose.onNodeWithTag("TermsService").assertIsOff()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
