package app.yakmeogeotgae.core.designsystem.component

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 흔들림, 발도장, 닫히는 다이얼로그의 실제 부품 동작 [#14 AC-15, AC-17, AC-23, AC-24] */
@RunWith(RobolectricTestRunner::class)
class MotionBehaviorTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setReduceMotion(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 0f else 1f)
    }

    private var isError by mutableStateOf(false)

    private fun cellsLeft(): Float =
        compose
            .onNodeWithTag("CodeInputCells")
            .fetchSemanticsNode()
            .positionInRoot.x

    /** 오류가 된 뒤 0.3초 동안 프레임마다 칸 줄의 왼쪽 위치를 모은다. */
    private fun cellsLeftWhileShaking(): Pair<Float, List<Float>> {
        compose.setContent { YakTheme(darkTheme = false) { CodeInput("초대 코드", "KG4A2X", {}, isError, {}) } }
        val before = cellsLeft()
        compose.mainClock.autoAdvance = false
        isError = true
        val during =
            (1..20).map {
                compose.mainClock.advanceTimeByFrame()
                cellsLeft()
            }
        return before to during
    }

    @Test
    fun `코드 칸이 오류가 되면 칸 줄이 좌우로 흔들린다 #14 AC-15`() {
        setReduceMotion(false)

        val (before, during) = cellsLeftWhileShaking()

        assertTrue("before=$before during=$during", during.any { it != before })
    }

    @Test
    fun `동작 줄이기면 코드 칸이 오류가 돼도 흔들리지 않는다 #14 AC-15 AC-24`() {
        setReduceMotion(true)

        val (before, during) = cellsLeftWhileShaking()

        assertTrue("before=$before during=$during", during.all { it == before })
    }

    @Test
    fun `발도장을 틀면 버튼 양옆에 두 개가 찍힌다 #14 AC-23`() {
        setReduceMotion(false)
        var trigger by mutableIntStateOf(0)
        compose.setContent { YakTheme(darkTheme = false) { Box { PawBurst(trigger) } } }
        compose.onAllNodesWithTag("PawBurstPaw").assertCountEquals(0)

        trigger++
        compose.waitForIdle()

        compose.onAllNodesWithTag("PawBurstPaw").assertCountEquals(2)
    }

    @Test
    fun `동작 줄이기면 발도장을 틀어도 찍히지 않는다 #14 AC-23 AC-24`() {
        setReduceMotion(true)
        var trigger by mutableIntStateOf(0)
        compose.setContent { YakTheme(darkTheme = false) { Box { PawBurst(trigger) } } }

        trigger++
        compose.waitForIdle()

        compose.onAllNodesWithTag("PawBurstPaw").assertCountEquals(0)
    }

    @Test
    fun `닫히는 중인 다이얼로그의 버튼을 다시 눌러도 행동은 한 번만 불린다 #14 AC-17`() {
        setReduceMotion(false)
        var confirmed = 0
        var content: AppDialogContent? by mutableStateOf(null)
        compose.setContent { YakTheme(darkTheme = false) { AppDialog(content, onDismiss = { content = null }) } }
        content =
            AppDialogContent(
                title = "기록을 취소할까요?",
                message = "기록을 지워요.",
                actions =
                    AppDialogActions.Pair(
                        AppDialogButton("그만두기", ButtonKind.Secondary),
                        AppDialogButton("기록 취소", ButtonKind.Dark) { confirmed++ },
                    ),
            )
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("기록 취소").performClick()
        compose.mainClock.advanceTimeBy(16)
        compose.onNodeWithText("기록 취소").performClick()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(1, confirmed)
    }

    @Test
    fun `같은 다이얼로그 내용을 닫았다가 다시 띄워도 버튼이 행동을 부른다 #14 AC-17`() {
        setReduceMotion(false)
        var confirmed = 0
        val sample =
            AppDialogContent(
                title = "이미 누나가 기록했어요",
                message = "두 번 먹이지 않게 확인해 주세요.",
                actions = AppDialogActions.Single(AppDialogButton("확인", ButtonKind.Primary) { confirmed++ }),
            )
        var content: AppDialogContent? by mutableStateOf(sample)
        compose.setContent { YakTheme(darkTheme = false) { AppDialog(content, onDismiss = { content = null }) } }
        compose.onNodeWithText("확인").performClick()
        compose.waitForIdle()

        content = sample
        compose.waitForIdle()
        compose.onNodeWithText("확인").performClick()
        compose.waitForIdle()

        assertEquals(2, confirmed)
    }
}
