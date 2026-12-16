package app.yakmeogeotgae.flow

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import dagger.Lazy
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject

/** 기록 탭을 열고, 앞으로 돌아오고, 달력을 밀고, 가족 바꾸기를 연다 [#32 AC-1, #31 AC-6, AC-13, AC-15, AC-16] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h914dp")
class HistoryFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    // 목과 시계는 액티비티가 `yakScenario`를 읽은 뒤에 만들어야 그 시각을 쓴다. 먼저 만들면 실제 시각이라 21시 뒤에 실패한다(#121).
    @Inject
    lateinit var api: Lazy<ApiClient>

    @Inject
    lateinit var clock: Lazy<Clock>

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun openHistory() {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScenario", "design")
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(LaunchDestination.MAIN) }
        waitFor(hasText("기록"))
        compose.onNodeWithText("기록").performClick()
        waitFor(hasTestTag("HistoryList"))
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

    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun scrollTo(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onNodeWithTag("HistoryList").performScrollToNode(matcher)

    @Test
    fun `앞으로 돌아오면 다시 불러온다 (#31 AC-15)`() {
        openHistory()
        scrollTo(hasContentDescription("심장약 0.5정, 콩이, 오후 8:00"))

        scenario?.moveToState(Lifecycle.State.CREATED)
        runTest { api.get().give(MockData.ID.DOSE_HEART_PM, null) }
        scenario?.moveToState(Lifecycle.State.RESUMED)

        waitFor(hasContentDescription("오후 8:00, 먹임", substring = true))
    }

    @Test
    fun `달력을 오른쪽으로 밀면 지난달이고 기록이 없다고 알린다 (#31 AC-6, AC-13)`() {
        openHistory()
        val lastMonth = YearMonth.from(FamilyCalendar.date(clock.get().instant())).minusMonths(1)

        compose.onNodeWithTag("HistoryDay1").performTouchInput { swipe(center, center + Offset(SWIPE_PX, 0f)) }

        waitFor(hasText("${lastMonth.year}년 ${lastMonth.monthValue}월"))
        // 고른 말일은 1~3일에 실행하면 목의 지난 기록이 있다. 지난달 1일은 언제나 비어 있다.
        compose.onNodeWithTag("HistoryDay1").performClick()
        scrollTo(hasText("이날은 기록이 없어요"))
    }

    @Test
    fun `가족 이름을 누르면 가족 바꾸기 시트가 뜬다 (#31 AC-16)`() {
        openHistory()

        compose.onNodeWithTag("HistoryFamilyName").performClick()

        waitFor(hasText("자취방"))
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val SWIPE_PX = 300f
    }
}
