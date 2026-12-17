package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** 애니메이션 배율이 0이어도 되돌리기 막대는 남은 시간을 보인다 (#154) */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UndoBarMotionTest {
    /** 테스트의 Recomposer는 시스템 설정을 읽지 않아, 기기의 배율 0을 여기서 넣는다. */
    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val compose = createComposeRule(AnimationsOff)

    /** 막대가 덮은 폭의 비율. 맨 아랫줄 가운데 높이에서 accent 색인 칸을 센다. */
    private fun barFraction(): Float {
        val pixels = compose.onNodeWithTag("toast").captureToImage().toPixelMap()
        val y = pixels.height - 2
        val inset = pixels.width / 20 // 둥근 모서리를 뺀다
        val accent = pixels[inset, pixels.height - 2]
        val background = pixels[pixels.width / 2, 2]
        val range = inset until pixels.width - inset
        return range.count { pixels[it, y] == accent && accent != background }.toFloat() / range.count()
    }

    @Test
    fun `애니메이션을 꺼도 AppToast의 되돌리기 막대는 5초에 걸쳐 줄어든다 (#154)`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            YakTheme(darkTheme = false) {
                AppToast(
                    AppToastItem(AppIcons.check, "먹였어요", AppToastAction("되돌리기", isUndo = true) {}),
                    onAction = {},
                    modifier = Modifier.testTag("toast"),
                )
            }
        }

        compose.mainClock.advanceTimeBy(Motion.UNDO_WINDOW / 2)

        assertEquals(0.5f, barFraction(), 0.1f)
    }
}
