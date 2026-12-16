package app.yakmeogeotgae.core.designsystem

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import app.yakmeogeotgae.core.designsystem.component.SkeletonList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 뼈대는 0.3초를 넘긴 뒤에만 보인다(12-motion M11) [#40 AC-4, AC-5] */
@RunWith(RobolectricTestRunner::class)
class SkeletonListTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `0,3초 전에는 아무것도 없고 넘으면 뼈대가 보인다 (#40 AC-4, AC-5)`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { YakTheme(darkTheme = false) { SkeletonList() } }

        compose.mainClock.advanceTimeBy(250)
        // 글자 읽기 대상에서 뺐으므로 의미 트리를 합치지 않고 찾는다
        compose.onNodeWithTag("Skeleton", useUnmergedTree = true).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithTag("Skeleton", useUnmergedTree = true).assertExists()
    }
}
