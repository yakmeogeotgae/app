package app.yakmeogeotgae

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** `저장하지 못했어요`의 `다시 시도`(#161). */
@RunWith(RobolectricTestRunner::class)
class SaveFailureDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `다시 시도가 같은 프레임에 다시 실패해도 버튼을 받는다 (#161)`() {
        var shows by mutableStateOf(true)
        var retries = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                SaveFailureDialog(
                    shows = shows,
                    onDismiss = { shows = false },
                    onRetry = {
                        retries++
                        shows = true
                    },
                )
            }
        }

        compose.onNodeWithText("다시 시도").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("다시 시도").performClick()
        compose.waitForIdle()

        assertEquals(2, retries)
    }
}
