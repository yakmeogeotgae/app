package app.yakmeogeotgae.core.designsystem.component

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** 나타나기, 시트 되돌아가기, 마스코트 팝의 동작 줄이기 (#135) */
@RunWith(RobolectricTestRunner::class)
class ReduceMotionTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setReduceMotion(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 0f else 1f)
    }

    /** 프레임마다 읽은 [tag]의 자리와 크기. 아직 없는 프레임은 뺀다. */
    private fun boundsOverFrames(tag: String): Set<DpRect> =
        (1..30)
            .mapNotNull {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                if (compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) {
                    null
                } else {
                    compose.onNodeWithTag(tag).getBoundsInRoot()
                }
            }.toSet()

    /** [entrance]로 칸이 나타나는 동안의 자리와 크기 */
    private fun boundsWhileAppearing(entrance: (Boolean) -> AppEntrance): Set<DpRect> {
        var visible by mutableStateOf(false)
        compose.setContent {
            val reduceMotion = rememberReduceMotion()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AnimatedVisibility(visible, enter = entrance(reduceMotion).enter()) {
                    Box(Modifier.size(100.dp).testTag("box"))
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { visible = true }
        return boundsOverFrames("box")
    }

    @Test
    fun `토스트는 아래에서 올라온다 (#135)`() {
        setReduceMotion(false)

        assertTrue(boundsWhileAppearing(AppEntrance::toast).size > 1)
    }

    @Test
    fun `동작 줄이기면 AppEntrance의 토스트는 제자리에서 나타난다 (#135)`() {
        setReduceMotion(true)

        assertEquals(1, boundsWhileAppearing(AppEntrance::toast).size)
    }

    @Test
    fun `동작 줄이기면 AppEntrance의 시트는 제자리에서 나타난다 (#135)`() {
        setReduceMotion(true)

        assertEquals(1, boundsWhileAppearing(AppEntrance::sheet).size)
    }

    @Test
    fun `동작 줄이기면 AppEntrance의 다이얼로그는 크기 변화 없이 나타난다 (#135)`() {
        setReduceMotion(true)

        assertEquals(1, boundsWhileAppearing(AppEntrance::dialog).size)
    }

    @Test
    fun `AppEntrance의 다이얼로그는 커지며 나타난다 (#135)`() {
        setReduceMotion(false)

        assertTrue(boundsWhileAppearing(AppEntrance::dialog).size > 1)
    }

    /** 시트를 닫히지 않을 만큼 끌었다 놓은 뒤의 자리들 */
    private fun sheetBoundsAfterShortDrag(): Pair<DpRect, Set<DpRect>> {
        compose.setContent {
            YakTheme(darkTheme = false) {
                AppSheet(isPresented = true, onDismiss = {}) { Box(Modifier.fillMaxWidth().height(400.dp)) }
            }
        }
        compose.waitForIdle()
        val rest = compose.onNodeWithTag("AppSheet").getBoundsInRoot()
        compose.onNodeWithTag("AppSheet").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, 12f), delayMillis = 100) }
        }
        compose.waitForIdle()
        assertNotEquals(rest, compose.onNodeWithTag("AppSheet").getBoundsInRoot())
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("AppSheet").performTouchInput { up() }
        return rest to boundsOverFrames("AppSheet")
    }

    @Test
    fun `AppSheet를 조금 끌었다 놓으면 스프링으로 돌아간다 (#135)`() {
        setReduceMotion(false)

        val (_, bounds) = sheetBoundsAfterShortDrag()

        assertTrue("bounds=$bounds", bounds.size > 2)
    }

    @Test
    fun `동작 줄이기면 AppSheet는 끌었다 놓은 자리에서 바로 돌아간다 (#135)`() {
        setReduceMotion(true)

        val (rest, bounds) = sheetBoundsAfterShortDrag()

        assertEquals(setOf(rest), bounds)
    }

    private fun mascotsAfterTrigger(): Int {
        var trigger by mutableIntStateOf(0)
        compose.setContent {
            YakTheme(darkTheme = false) { Box { DoneMascotPop(trigger, Modifier.testTag("DoneMascotPop")) } }
        }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { trigger++ }
        repeat(3) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        return compose.onAllNodesWithTag("DoneMascotPop", useUnmergedTree = true).fetchSemanticsNodes().size
    }

    @Test
    fun `마지막 약의 마스코트가 튀어나온다 (#135)`() {
        setReduceMotion(false)

        assertEquals(1, mascotsAfterTrigger())
    }

    /** 튀어나온 마스코트의 바닥. 그림 틀 120의 (26, 105)로, 그림자를 그리면 타원 안이다 */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `마지막 약의 마스코트는 바닥 그림자가 없다 (#161)`() {
        setReduceMotion(false)
        var trigger by mutableIntStateOf(0)
        compose.setContent {
            YakTheme(darkTheme = false) {
                Box(Modifier.size(Sizes.mascotEmpty * 3).background(Color.White).testTag("frame"), Alignment.Center) {
                    DoneMascotPop(trigger, Modifier.testTag("DoneMascotPop"))
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { trigger++ }
        repeat(3) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        // 절반(0.3초) 가까이에서 다 커져 떠 있다
        compose.mainClock.advanceTimeBy(ComponentMotion.DONE_POP / 2L - 80)
        compose.waitForIdle()

        val mascot = compose.onNodeWithTag("DoneMascotPop", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val frame = compose.onNodeWithTag("frame").fetchSemanticsNode().boundsInRoot
        val pixels = compose.onNodeWithTag("frame").captureToImage().toPixelMap()
        val x = (mascot.left - frame.left + mascot.width * 26 / 120).toInt()
        // 떠 있으므로 틀보다 마스코트 높이만큼 위에 그려진다
        val y = (mascot.top - frame.top - mascot.height + mascot.height * 105 / 120).toInt()
        val center = (mascot.left - frame.left + mascot.width / 2).toInt()
        // 마스코트가 그 자리에 그려졌는지 먼저 본다
        assertNotEquals(Color.White, pixels[center, y - mascot.height.toInt() * 45 / 120])
        assertEquals(Color.White, pixels[x, y])
    }

    @Test
    fun `동작 줄이기면 DoneMascotPop을 그리지 않는다 (#135)`() {
        setReduceMotion(true)

        mascotsAfterTrigger()

        compose.onAllNodesWithTag("DoneMascotPop", useUnmergedTree = true).assertCountEquals(0)
    }
}
