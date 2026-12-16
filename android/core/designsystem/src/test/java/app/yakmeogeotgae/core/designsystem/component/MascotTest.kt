package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** 마스코트의 바닥 그림자 [#62 AC-1, AC-2] */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MascotTest {
    @get:Rule
    val compose = createComposeRule()

    /** 그림 틀 120의 (26, 105). 그림이 닿지 않고 그림자 타원 안인 점이다 */
    private fun floorPixel(mascot: @Composable () -> Unit): Color {
        compose.setContent { Box(Modifier.background(Color.White).testTag("frame")) { mascot() } }
        val pixels = compose.onNodeWithTag("frame").captureToImage().toPixelMap()
        return pixels[pixels.width * 26 / 120, pixels.height * 105 / 120]
    }

    @Test
    fun `마스코트는 바닥 그림자를 그린다 (#62 AC-1)`() {
        assertNotEquals(Color.White, floorPixel { Mascot(MascotMood.Happy, size = Sizes.mascotError) })
    }

    @Test
    fun `shadow를 끄면 그림자가 없다 (#62 AC-2)`() {
        assertEquals(Color.White, floorPixel { Mascot(MascotMood.Happy, size = Sizes.mascotError, shadow = false) })
    }
}
