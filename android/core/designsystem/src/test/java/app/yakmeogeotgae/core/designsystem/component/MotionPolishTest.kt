package app.yakmeogeotgae.core.designsystem.component

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** 당겨서 새로고침, 뼈대, 체크 선, 코드 글자의 실제 부품 동작 [#40 AC-1, AC-2, AC-5, AC-6, AC-7, AC-10] */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MotionPolishTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setReduceMotion(on: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 0f else 1f)
    }

    private var refresh by mutableStateOf(MascotRefreshState.IDLE)
    private var pulls = 0

    private fun setRefreshList() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                MascotRefresh(refresh, { pulls++ }) {
                    LazyColumn(Modifier.fillMaxSize().testTag("list")) { item { Text("콩이", Modifier.testTag("row")) } }
                }
            }
        }
    }

    private fun rowTop() = compose.onNodeWithTag("row").getBoundsInRoot().top

    private fun mascotWidths(): List<Float> {
        compose.mainClock.autoAdvance = false
        return (1..12).map {
            compose.mainClock.advanceTimeBy(50)
            compose
                .onNodeWithTag("RefreshMascot", useUnmergedTree = true)
                .getBoundsInRoot()
                .width.value
        }
    }

    @Test
    fun `목록을 당기면 새로고침을 한 번 부르고, 끝나면 문구를 보인다 (#40 AC-1, AC-2)`() {
        setReduceMotion(false)
        setRefreshList()

        compose.onNodeWithTag("list").performTouchInput { swipeDown(startY = top, endY = bottom) }
        compose.waitForIdle()
        assertEquals(1, pulls)

        refresh = MascotRefreshState.DONE
        compose.onNodeWithText("방금 새로 불러왔어요").assertExists()
    }

    @Test
    fun `상태가 바뀌지 않고 끝난 새로고침은 목록이 제자리로 돌아온다 (#40 AC-3)`() {
        setReduceMotion(false)
        setRefreshList()
        val rest = rowTop()

        compose.onNodeWithTag("list").performTouchInput { swipeDown(startY = top, endY = bottom) }
        compose.waitForIdle()

        assertEquals(rest, rowTop())
    }

    @Test
    fun `불러오는 동안 마스코트가 흔들린다 (#40 AC-1)`() {
        setReduceMotion(false)
        refresh = MascotRefreshState.LOADING
        compose.mainClock.autoAdvance = false
        setRefreshList()

        assertTrue(mascotWidths().distinct().size > 1)
    }

    @Test
    fun `동작 줄이기면 마스코트가 흔들리지 않는다 (#40 AC-10)`() {
        setReduceMotion(true)
        refresh = MascotRefreshState.LOADING
        compose.mainClock.autoAdvance = false
        setRefreshList()

        assertEquals(1, mascotWidths().distinct().size)
    }

    private fun skeletonChanges(): Boolean {
        compose.mainClock.autoAdvance = false
        compose.setContent { YakTheme(darkTheme = false) { SkeletonList() } }
        compose.mainClock.advanceTimeBy(500)

        fun shot() = compose.onNodeWithTag("Skeleton", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        val first = shot()
        compose.mainClock.advanceTimeBy(600)
        return !first.sameAs(shot())
    }

    @Test
    fun `뼈대는 옅어졌다 짙어진다 (#40 AC-5)`() {
        setReduceMotion(false)

        assertTrue(skeletonChanges())
    }

    @Test
    fun `동작 줄이기면 뼈대가 멈춰 있다 (#40 AC-10)`() {
        setReduceMotion(true)

        assertFalse(skeletonChanges())
    }

    private var trigger by mutableIntStateOf(0)

    /** 횟수를 올리고 [frames] 프레임 뒤의 진행을 읽는다. */
    private fun checkProgressAfterTrigger(frames: Int): Float {
        var progress: () -> Float = { -1f }
        compose.setContent { progress = rememberCheckDraw(trigger) }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { trigger++ }
        repeat(frames) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        return progress()
    }

    @Test
    fun `체크는 0,3초에 걸쳐 그려진다 (#40 AC-6)`() {
        setReduceMotion(false)

        val half = checkProgressAfterTrigger(6)

        assertTrue("progress=$half", half > 0f && half < 1f)
    }

    @Test
    fun `동작 줄이기면 체크를 다 그린 채로 둔다 (#40 AC-10)`() {
        setReduceMotion(true)

        assertEquals(1f, checkProgressAfterTrigger(6))
    }

    @Test
    fun `코드 글자는 커지며 들어오고, 동작 줄이기면 페이드만 한다 (#40 AC-7, AC-10)`() {
        assertEquals(CodePop.SCALE, CodePop.of(reduceMotion = false))
        assertEquals(CodePop.FADE, CodePop.of(reduceMotion = true))
    }
}
