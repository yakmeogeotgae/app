package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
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
import org.robolectric.shadows.ShadowDialog

/** 종 버튼에서 잔소리 시트, 시스템 뒤로 가기, 보내기 [#30 AC-1, AC-3] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h914dp")
class NudgeFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch() {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScenario", "design")
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun appFlow(): AppFlow {
        lateinit var flow: AppFlow
        scenario?.onActivity { flow = it.flow }
        return flow
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun openNudge() {
        val bell = hasContentDescription("잔소리")
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(bell).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(bell).onFirst().performClick()
        waitFor("NudgeSend")
    }

    @Test
    fun `종 버튼으로 연 시트는 뒤로 가기로 닫히고, 다시 열어 보내면 토스트가 있다 (#30 AC-1, AC-3)`() {
        launch()
        openNudge()

        // 시트는 따로 뜨는 창이라 그 창의 뒤로 가기를 누른다.
        compose.waitForIdle()
        scenario?.onActivity { ShadowDialog.getLatestDialog().onBackPressed() }
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag("NudgeSend")).fetchSemanticsNodes().isEmpty() }

        openNudge()
        compose.onNodeWithTag("NudgeSend").performClick()

        compose.waitUntil(TIMEOUT_MS) {
            compose.onAllNodes(hasText("누나, 엄마, 아빠에게 잔소리를 보냈어요")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
