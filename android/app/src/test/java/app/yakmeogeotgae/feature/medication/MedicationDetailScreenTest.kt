package app.yakmeogeotgae.feature.medication

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 약 상세(D2)가 값이 없을 때의 그리기(#159). */
@RunWith(RobolectricTestRunner::class)
class MedicationDetailScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var retried = 0

    @Test
    fun `목록을 못 불러오면 실패 문구와 다시 시도를 보인다 (#159)`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                MedicationDetailContent(
                    detail = null,
                    onBack = {},
                    onEdit = {},
                    onDelete = {},
                    phase = MedicationPhase.FAILED,
                    onRetry = { retried += 1 },
                )
            }
        }

        compose.onNodeWithText("약 목록을 불러오지 못했어요.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("다시 시도").performClick()

        assertEquals(1, retried)
    }
}
