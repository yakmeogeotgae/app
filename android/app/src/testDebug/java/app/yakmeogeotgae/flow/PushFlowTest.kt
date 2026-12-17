package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.push.PushPayload
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 누른 푸시가 여는 화면 [#43 AC-4, AC-5, AC-6, AC-10] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class PushFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var inbox: PushInbox

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(
        screen: String,
        before: () -> Unit = {},
    ) {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", screen)
                .putExtra("yakScenario", "design")
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        before()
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

    private fun receive(payload: PushPayload) = scenario?.onActivity { inbox.receive(payload) }

    private val nudge = PushPayload(PushPayload.Kind.NUDGE, MockData.ID.FAMILY, doseId = MockData.ID.DOSE_HEART_PM)

    @Test
    fun `가족 탭에 화면을 쌓은 채 누르면 닫고 오늘 탭에서 복용 메뉴를 연다 (#43 AC-4, AC-6)`() {
        launch("family")
        waitFor("FamilyBlockedRow")
        compose.onNodeWithTag("FamilyBlockedRow").performScrollTo().performClick()
        waitFor("BlockedScreen")

        receive(nudge)

        waitFor("TodayScreen")
        waitFor("DoseSheet")
    }

    @Test
    fun `탭 화면에 들어가기 전에 누른 푸시는 들어간 뒤에 연다 (#43 AC-10)`() {
        launch("today", before = { receive(nudge) })

        waitFor("DoseSheet")
    }

    @Test
    fun `다른 가족의 푸시는 그 가족의 오늘 화면을 연다 (#43 AC-4)`() {
        launch("family")
        waitFor("FamilyScreen")

        receive(PushPayload(PushPayload.Kind.DOSE_GIVEN, MockData.ID.STUDIO))

        waitFor("TodayScreen")
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasText("자취방")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun `놓침 푸시는 그 시각 묶음으로 스크롤한다 (#43 AC-5)`() {
        launch("today")
        waitFor("TodayMissedBanner")
        compose.onNodeWithTag("TodayMissedBanner").assertIsDisplayed()
        val seoul = ZoneId.of("Asia/Seoul")
        val time =
            LocalDate
                .now(seoul)
                .atTime(20, 0)
                .atZone(seoul)
                .toInstant()

        receive(PushPayload(PushPayload.Kind.DOSE_MISSED, MockData.ID.FAMILY, scheduledAt = time))
        compose.waitForIdle()

        compose.onNodeWithTag("TodayMissedBanner").assertIsNotDisplayed()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
