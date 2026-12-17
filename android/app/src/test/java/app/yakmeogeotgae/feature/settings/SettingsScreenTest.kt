package app.yakmeogeotgae.feature.settings

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 설정 화면의 그리기. 상태는 뷰모델 테스트가 본다. */
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(isPreparingWithdraw: Boolean) {
        compose.setContent {
            YakTheme(darkTheme = false) {
                SettingsContent(
                    SettingsUiState(loadState = LoadState.LOADED, isPreparingWithdraw = isPreparingWithdraw),
                    appVersion = "1.0",
                    onAction = {},
                    onBack = {},
                    onOpenNotificationSettings = {},
                    onOpenTerms = {},
                    onOpenPrivacy = {},
                )
            }
        }
    }

    @Test
    fun `탈퇴를 준비하는 동안 탈퇴하기 줄은 비활성이다 (#152, #36 AC-18)`() {
        show(isPreparingWithdraw = true)

        compose.onNodeWithTag("SettingsWithdrawRow").assertIsNotEnabled()
    }

    @Test
    fun `준비 중이 아니면 탈퇴하기 줄을 누를 수 있다 (#152)`() {
        show(isPreparingWithdraw = false)

        compose.onNodeWithTag("SettingsWithdrawRow").assertIsEnabled()
    }
}
