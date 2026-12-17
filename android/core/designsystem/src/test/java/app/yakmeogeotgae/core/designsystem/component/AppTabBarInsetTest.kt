package app.yakmeogeotgae.core.designsystem.component

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 큰 화면 가로의 옆쪽 내비게이션 바와 컷아웃 밑에 탭이 깔리지 않는다(#13, #137). */
@RunWith(RobolectricTestRunner::class)
class AppTabBarInsetTest {
    @get:Rule
    val rule = createComposeRule()

    private var host: View? = null

    private fun show() {
        rule.setContent {
            host = LocalView.current
            YakTheme {
                AppTabBar(
                    items = listOf(AppTabBarItem(0, "오늘", AppIcons.clock), AppTabBarItem(1, "가족", AppIcons.users)),
                    selected = 0,
                    onSelect = {},
                )
            }
        }
    }

    private fun applyInsets(
        type: Int,
        left: Dp,
        right: Dp,
    ) {
        rule.runOnIdle {
            val view = requireNotNull(host)
            val density = view.resources.displayMetrics.density
            val insets =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(type, Insets.of((left.value * density).toInt(), 0, (right.value * density).toInt(), 0))
                    .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()
    }

    private fun tab(title: String) = rule.onNodeWithText(title)

    private fun assertSides(
        left: Dp,
        right: Dp,
    ) {
        val width = rule.onRoot().getUnclippedBoundsInRoot().right
        tab("오늘").assertLeftPositionInRootIsEqualTo(left)
        assertEquals((width - right).value, tab("가족").getUnclippedBoundsInRoot().right.value, 0.5f)
    }

    @Test
    fun `옆쪽 내비게이션 바만큼 탭이 안으로 들어온다`() {
        show()

        applyInsets(WindowInsetsCompat.Type.navigationBars(), left = 0.dp, right = 48.dp)

        assertSides(left = 0.dp, right = 48.dp)
    }

    @Test
    fun `컷아웃만큼 탭이 안으로 들어온다`() {
        show()

        applyInsets(WindowInsetsCompat.Type.displayCutout(), left = 32.dp, right = 0.dp)

        assertSides(left = 32.dp, right = 0.dp)
    }
}
