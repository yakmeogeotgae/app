package app.yakmeogeotgae

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.gallery.GalleryPage
import app.yakmeogeotgae.feature.family.FamilyTabForTest
import app.yakmeogeotgae.gallery.GalleryExtras
import app.yakmeogeotgae.gallery.GalleryHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 디버그 빌드의 부품 갤러리 진입 [#14 AC-1] */
@RunWith(RobolectricTestRunner::class)
class GalleryEntryTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `가족 탭의 오른쪽 위를 길게 누르면 갤러리가 열리고 닫으면 가족 탭으로 돌아온다 #14 AC-1`() {
        compose.setContent {
            YakTheme(
                darkTheme = false,
            ) {
                GalleryHost(
                    intent = null,
                ) { RootScreen(today = { Box(it.testTag("TodayScreen")) }, familyTab = { FamilyTabForTest(it) }) }
            }
        }
        compose.onNodeWithText("가족").performClick()
        compose.onNodeWithTag("ComponentGallery").assertDoesNotExist()

        compose.onNodeWithTag("GalleryEntry").performTouchInput { longClick() }
        compose.onNodeWithTag("ComponentGallery").assertExists()
        // 갤러리가 덮는 동안 탭 바는 읽히지 않는다.
        compose.onNodeWithText("가족").assertDoesNotExist()

        compose.onNodeWithContentDescription("닫기").performClick()
        compose.onNodeWithTag("ComponentGallery").assertDoesNotExist()
        compose.onNodeWithTag("FamilyScreen").assertExists()
        compose.onNodeWithText("가족").assertIsSelected()
    }

    @Test
    fun `가족 탭을 한 번 누르기만 하면 갤러리가 열리지 않는다 #14 AC-1`() {
        compose.setContent {
            YakTheme(
                darkTheme = false,
            ) {
                GalleryHost(
                    intent = null,
                ) { RootScreen(today = { Box(it.testTag("TodayScreen")) }, familyTab = { FamilyTabForTest(it) }) }
            }
        }
        compose.onNodeWithText("가족").performClick()

        compose.onNodeWithTag("GalleryEntry").performClick()

        compose.onNodeWithTag("ComponentGallery").assertDoesNotExist()
    }

    @Test
    fun `실행 인자 gallery가 있으면 그 쪽에서 갤러리를 연다 #14 AC-1`() {
        val intent =
            Intent()
                .putExtra(GalleryExtras.PAGE, "Buttons")
                .putExtra(GalleryExtras.BOTTOM, true)
                .putExtra(GalleryExtras.OPEN, true)

        val launch = GalleryExtras.launch(intent)

        assertEquals(GalleryPage.Buttons, launch?.page)
        assertTrue(launch?.startsAtBottom == true)
        assertTrue(launch?.opensOverlay == true)
        assertNull(GalleryExtras.launch(Intent()))
        assertNull(GalleryExtras.launch(Intent().putExtra(GalleryExtras.PAGE, "List"))?.page)
    }
}
