package app.yakmeogeotgae.feature.start

import android.provider.Settings
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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

/** 스플래시의 팝과 동작 줄이기(12-motion) [#19 AC-5] */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SplashContentTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setReduceMotion(on: Boolean) {
        val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 0f else 1f)
    }

    private fun introTop() = compose.onNodeWithTag("SplashIntro").getBoundsInRoot().top

    /** 제자리의 소개 위: 마스코트 아래 끝 + 마스코트와 이름 사이 간격 */
    private fun introRestTop() = compose.onNodeWithTag("SplashMascot").getBoundsInRoot().bottom + StartLayout.mascotToTitle

    private fun mascotWidth() = compose.onNodeWithTag("SplashMascot").getBoundsInRoot().width

    @Test
    fun `점은 켜진 점이 다음 점으로 서서히 옮겨 간다 (#40 AC-9)`() {
        assertEquals(1f, splashDotAlpha(0, 0f), 0.001f)
        assertEquals(1f, splashDotAlpha(1, 1f), 0.001f)
        // 옮겨 가는 중간에는 두 점이 반씩이다
        assertEquals(0.7f, splashDotAlpha(0, 0.5f), 0.01f)
        assertEquals(0.7f, splashDotAlpha(1, 0.5f), 0.01f)
        // 마지막 점에서 첫 점으로 이어진다
        assertEquals(splashDotAlpha(0, 0f), splashDotAlpha(0, 3f), 0.001f)
    }

    private fun dotsChange(): Boolean {
        compose.mainClock.autoAdvance = false
        compose.setContent { YakTheme(darkTheme = false) { SplashContent() } }
        compose.mainClock.advanceTimeBy(SETTLED_MS)

        fun shot() = compose.onNodeWithTag("SplashDots", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        val first = shot()
        compose.mainClock.advanceTimeBy(300)
        return !first.sameAs(shot())
    }

    @Test
    fun `동작 줄이기면 점이 멈춰 있다 (#40 AC-10)`() {
        setReduceMotion(true)

        assertFalse(dotsChange())
    }

    @Test
    fun `점은 차례로 짙어진다 (#40 AC-9)`() {
        setReduceMotion(false)

        assertTrue(dotsChange())
    }

    @Test
    fun `처음 그릴 때 마스코트는 작게 시작해 팝으로 커진다 (#19 AC-5)`() {
        setReduceMotion(false)
        compose.mainClock.autoAdvance = false
        compose.setContent { YakTheme(darkTheme = false) { SplashContent() } }

        assertTrue("처음 폭 ${mascotWidth()}", mascotWidth() < StartLayout.splashMascot)
        val startTop = introTop()

        compose.mainClock.advanceTimeBy(SETTLED_MS)
        assertEquals(StartLayout.splashMascot.value, mascotWidth().value, 0.5f)
        // 이름과 소개는 아래에서 올라와 제자리에 선다(페이드업).
        assertTrue("소개 위치 ${introTop()} < $startTop", introTop() < startTop)
        assertEquals(introRestTop().value, introTop().value, 0.5f)
    }

    @Test
    fun `동작 줄이기가 켜져 있으면 처음부터 제 크기로 멈춰 있다 (#19 AC-5)`() {
        setReduceMotion(true)
        compose.mainClock.autoAdvance = false
        compose.setContent { YakTheme(darkTheme = false) { SplashContent() } }

        assertEquals(StartLayout.splashMascot.value, mascotWidth().value, 0.5f)
        // 이름과 소개도 처음부터 제자리에 있다.
        assertEquals(introRestTop().value, introTop().value, 0.5f)
    }

    private companion object {
        /** 팝(0.6 → 1.05 → 1)이 끝나고도 남는 시간 */
        const val SETTLED_MS = 2_000L
    }
}
