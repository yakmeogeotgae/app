package app.yakmeogeotgae

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.feature.family.FamilyTabForTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 하단 탭 바의 동작과 접근성 [#13 AC-2~5] */
@RunWith(RobolectricTestRunner::class)
class RootScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val tabs = listOf("오늘", "약", "기록", "가족")
    private val screens = listOf("TodayScreen", "MedicationListScreen", "HistoryScreen", "FamilyScreen")

    private val restorationTester by lazy { StateRestorationTester(compose) }

    @Before
    fun setUp() {
        restorationTester.setContent {
            YakTheme(darkTheme = false) {
                RootScreen(
                    today = { Box(it.testTag("TodayScreen")) },
                    familyTab = { FamilyTabForTest(it) },
                    medicationTab = { Box(it.testTag("MedicationListScreen")) },
                    historyTab = { Box(it.testTag("HistoryScreen")) },
                )
            }
        }
    }

    private fun tab(title: String) = compose.onNodeWithText(title, useUnmergedTree = false)

    @Test
    fun `앱을 열면 탭 4개가 순서대로 보이고 오늘이 켜져 있다 #13 AC-2`() {
        val lefts =
            tabs.map { title ->
                tab(title)
                    .assertIsDisplayed()
                    .fetchSemanticsNode()
                    .boundsInRoot.left
            }

        assertTrue("탭 순서가 오늘, 약, 기록, 가족이 아니다: $lefts", lefts.zipWithNext().all { (a, b) -> a < b })
        tab("오늘").assertIsSelected()
        tabs.drop(1).forEach { tab(it).assertIsNotSelected() }
        compose.onNodeWithTag("TodayScreen").assertExists()
    }

    @Test
    fun `꺼진 탭을 누르면 그 탭이 켜지고 그 화면만 보인다 #13 AC-3`() {
        val order = listOf(1, 2, 3, 0)

        for (index in order) {
            tab(tabs[index]).performClick()

            tab(tabs[index]).assertIsSelected()
            tabs.filterIndexed { i, _ -> i != index }.forEach { tab(it).assertIsNotSelected() }
            compose.onNodeWithTag(screens[index]).assertExists()
            screens.filterIndexed { i, _ -> i != index }.forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
        }
    }

    @Test
    fun `켜진 탭을 다시 누르면 그대로다 #13 AC-4`() {
        tab("오늘").performClick()

        tab("오늘").assertIsSelected()
        compose.onNodeWithTag("TodayScreen").assertExists()
    }

    @Test
    fun `프로세스가 다시 만들어져도 고른 탭이 남는다 #13 AI가 정한 것`() {
        tab("약").performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        tab("약").assertIsSelected()
        compose.onNodeWithTag("MedicationListScreen").assertExists()
    }

    @Test
    fun `탭마다 이름과 탭 역할이 있고 누를 곳은 44dp 이상이다 #13 AC-5`() {
        for (title in tabs) {
            tab(title)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                .assertWidthIsAtLeast(44.dp)
                .assertHeightIsAtLeast(44.dp)
        }
    }
}
