package app.yakmeogeotgae.feature.start

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 로그인 실패와 저장 실패 다이얼로그의 문구와 버튼(10-exceptions 1절, 7절) [#19 AC-9, AC-22] */
@RunWith(RobolectricTestRunner::class)
class StartDialogsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `카카오 로그인에 실패하면 로그인하지 못했어요와 확인 버튼을 보여 주고 확인을 누르면 닫는다 (#19 AC-9)`() {
        val actions = mutableListOf<LoginAction>()
        compose.setContent {
            YakTheme(darkTheme = false) { LoginContent(LoginUiState(failedProvider = SocialProvider.KAKAO), actions::add) }
        }

        compose.onNodeWithText("로그인하지 못했어요").assertIsDisplayed()
        compose.onNodeWithText("카카오 로그인을 마치지 못했어요. 잠시 뒤에 다시 시도해 주세요.").assertIsDisplayed()
        compose.onNodeWithText("확인").performClick()

        assertEquals(listOf<LoginAction>(LoginAction.DismissFailure), actions)
    }

    @Test
    fun `Apple 로그인에 실패하면 Apple 문구를 보여 준다 (#19 AC-9)`() {
        compose.setContent {
            YakTheme(darkTheme = false) { LoginContent(LoginUiState(failedProvider = SocialProvider.APPLE), {}) }
        }

        compose.onNodeWithText("Apple 로그인을 마치지 못했어요. 잠시 뒤에 다시 시도해 주세요.").assertIsDisplayed()
    }

    @Test
    fun `가입 저장에 실패하면 저장하지 못했어요를 보여 주고 다시 시도를 누르면 닫고 다시 보낸다 (#19 AC-22)`() {
        val actions = mutableListOf<SignupProfileAction>()
        compose.setContent {
            YakTheme(darkTheme = false) {
                SignupProfileContent(
                    SignupProfileUiState(selectedIcon = "cloud", nickname = "태풍", showsSaveFailure = true),
                    {},
                    actions::add,
                )
            }
        }

        compose.onNodeWithText("저장하지 못했어요").assertIsDisplayed()
        compose.onNodeWithText("인터넷 연결을 확인하고 다시 시도해 주세요. 적은 내용은 그대로 있어요.").assertIsDisplayed()
        compose.onNodeWithText("닫기").assertIsDisplayed()
        compose.onNodeWithText("다시 시도").performClick()

        // 다이얼로그 버튼은 닫고 나서 그 행동을 부른다(AppDialog).
        assertEquals(listOf(SignupProfileAction.DismissSaveFailure, SignupProfileAction.Retry), actions)
    }

    @Test
    fun `저장 실패 다이얼로그에서 닫기를 누르면 닫는다 (#19 AC-22)`() {
        val actions = mutableListOf<SignupProfileAction>()
        compose.setContent {
            YakTheme(darkTheme = false) {
                SignupProfileContent(SignupProfileUiState(nickname = "태풍", showsSaveFailure = true), {}, actions::add)
            }
        }

        compose.onNodeWithText("닫기").performClick()

        assertEquals(listOf<SignupProfileAction>(SignupProfileAction.DismissSaveFailure), actions)
    }
}
