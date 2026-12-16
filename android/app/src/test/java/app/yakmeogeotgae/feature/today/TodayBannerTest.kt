package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 놓침 배너가 0.2초에 접힌다(12-motion "배너") [#40 AC-11] */
@RunWith(RobolectricTestRunner::class)
class TodayBannerTest {
    @get:Rule
    val compose = createComposeRule()

    private fun stateOf(banner: String?) =
        TodayUiState(
            familyId = "f",
            familyName = "콩이네",
            phase = TodayPhase.LOADED,
            content =
                TodayContent(
                    header = TodayContent.Header("12월 4일 금요일", "오늘 3/6", "챙겼어요", 0.5f, MascotMood.Happy, 3, 6),
                    missedBanner = banner,
                    fold = null,
                    groups = emptyList(),
                    dawn = null,
                    finished = null,
                    empty = null,
                ),
        )

    @Test
    fun `사라지는 배너는 0,2초에 접힌다 (#40 AC-11)`() {
        var state by mutableStateOf(stateOf("놓친 약이 있어요"))
        compose.setContent { YakTheme(darkTheme = false) { TodayScreen(state, {}, {}) } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { state = stateOf(null) }

        // 프레임마다 그려야 접힘이 끝난 것이 트리에 반영된다. 9프레임은 약 0.15초, 17프레임은 약 0.27초다.
        fun advance(frames: Int) =
            repeat(frames) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
            }
        advance(9)
        compose.onNodeWithTag("TodayMissedBanner", useUnmergedTree = true).assertExists()
        advance(8)
        compose.onNodeWithTag("TodayMissedBanner", useUnmergedTree = true).assertDoesNotExist()
    }
}
