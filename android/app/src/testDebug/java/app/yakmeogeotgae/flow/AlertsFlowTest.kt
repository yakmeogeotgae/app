package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 오프라인 표시와 빈 상태 버튼의 화면 이동 [#39 AC-1, AC-9, AC-10, AC-12] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h914dp")
class AlertsFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun open(configure: Intent.() -> Unit) {
        hilt.inject()
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java).apply(configure)
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { phase() == AppPhase.ONBOARDING || phase() == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun phase(): AppPhase {
        lateinit var phase: AppPhase
        scenario?.onActivity { phase = it.flow.phase.value }
        return phase
    }

    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `오프라인이면 띠가 보이고 먹였어요가 꺼진다 (AC-1, AC-12)`() {
        open {
            putExtra("yakScenario", "design")
            putExtra("yakSituation", "offline")
        }

        waitFor(hasTestTag("OfflineBanner"))
        waitFor(hasText("먹였어요") and hasClickAction())

        compose.onAllNodes(hasText("먹였어요") and hasClickAction()).onFirst().assertIsNotEnabled()
    }

    @Test
    fun `반려동물이 없으면 등록 화면을 연다 (AC-10)`() {
        open { putExtra("yakScreen", "familyNew") }
        waitFor(hasTestTag("FamilyScreen"))
        compose.onNodeWithText("오늘").performClick()
        waitFor(hasText("반려동물을 먼저 등록해요"))

        compose.onNodeWithText("반려동물 등록하기").performClick()

        waitFor(hasText("여러 마리라면 한 마리씩 등록해요"))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
