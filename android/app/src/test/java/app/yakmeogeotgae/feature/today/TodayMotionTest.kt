package app.yakmeogeotgae.feature.today

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/** 앞 묶음이 빠질 때 남은 묶음이 옮겨 가는 것(M7)과 동작 줄이기 (#135) */
@RunWith(RobolectricTestRunner::class)
class TodayMotionTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setReduceMotion(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 0f else 1f)
    }

    private val morning = TodayContent.Group(Instant.ofEpochSecond(1), "오전 9:00", null, emptyList())
    private val night = TodayContent.Group(Instant.ofEpochSecond(2), "오후 9:00", null, emptyList())

    private fun stateOf(vararg groups: TodayContent.Group) =
        TodayUiState(
            familyId = "f",
            familyName = "콩이네",
            phase = TodayPhase.LOADED,
            content =
                TodayContent(
                    header = TodayContent.Header("12월 4일 금요일", "오늘 3/6", "챙겼어요", 0.5f, MascotMood.Happy, 3, 6),
                    missedBanner = null,
                    fold = null,
                    groups = groups.toList(),
                    dawn = null,
                    finished = null,
                    empty = null,
                ),
        )

    /** 앞 묶음이 빠진 뒤 프레임마다 읽은 남은 묶음의 위쪽 자리. 처음 자리는 뺀다. */
    private fun positionsAfterRemovingFirstGroup(): Set<Float> {
        var state by mutableStateOf(stateOf(morning, night))
        compose.setContent { YakTheme(darkTheme = false) { TodayScreen(state, {}, {}) } }
        compose.waitForIdle()

        fun top() =
            compose
                .onNodeWithText(night.title)
                .getBoundsInRoot()
                .top.value
        val start = top()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state = stateOf(night) }
        return (1..30)
            .map {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                top()
            }.filter { it != start }
            .toSet()
    }

    @Test
    fun `앞 묶음이 빠지면 남은 묶음이 옮겨 간다 (#135)`() {
        setReduceMotion(false)

        val positions = positionsAfterRemovingFirstGroup()

        assertTrue("positions=$positions", positions.size > 2)
    }

    @Test
    fun `동작 줄이기면 남은 묶음이 바로 제자리로 간다 (#135)`() {
        setReduceMotion(true)

        val positions = positionsAfterRemovingFirstGroup()

        assertEquals("positions=$positions", 1, positions.size)
    }
}
