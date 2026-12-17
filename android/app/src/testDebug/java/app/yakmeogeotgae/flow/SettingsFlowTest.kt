package app.yakmeogeotgae.flow

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import javax.inject.Inject

/** 설정의 화면 이동, 시스템 뒤로 가기, 돌아올 때 다시 불러오기 [#36 AC-1, AC-4, AC-6, AC-11, AC-13, AC-21, AC-24, AC-25] */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class SettingsFlowTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var api: MockApiClient

    private var scenario: ActivityScenario<MainActivity>? = null

    private fun launch(
        screen: String = "family",
        destination: LaunchDestination = LaunchDestination.MAIN,
    ) {
        hilt.inject()
        val intent =
            Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
                .putExtra("yakScreen", screen)
        scenario = ActivityScenario.launch(intent)
        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING || appFlow().phase.value == AppPhase.MAIN }
        scenario?.onActivity { it.flow.go(destination) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForGone(tag: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty() }

    private fun waitForText(text: String) =
        compose.waitUntil(TIMEOUT_MS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun appFlow(): AppFlow {
        lateinit var flow: AppFlow
        scenario?.onActivity { flow = it.flow }
        return flow
    }

    private fun pressSystemBack() = scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun openSettings() {
        waitFor("GalleryEntry")
        compose.onNodeWithTag("GalleryEntry").performClick()
        waitFor("SettingsProfileCard")
    }

    @Test
    fun `톱니바퀴로 설정을 열고 시스템 뒤로 가기는 가족 탭이다 (#36 AC-1)`() {
        launch()
        openSettings()

        pressSystemBack()

        waitForGone("SettingsScreen")
        waitFor("FamilyScreen")
    }

    @Test
    fun `가족 시작의 톱니바퀴로 설정을 열고 뒤로 가면 가족 시작이다 (#36 AC-1)`() {
        launch(destination = LaunchDestination.FAMILY_START)
        waitFor("FamilyStartSettings")
        compose.onNodeWithTag("FamilyStartSettings").performClick()
        waitFor("SettingsScreen")

        pressSystemBack()

        waitForGone("SettingsScreen")
        waitFor("FamilyStartSettings")
    }

    @Test
    fun `알림 줄은 이 앱의 알림 설정을 연다 (#36 AC-4)`() {
        launch()
        openSettings()

        compose.onNodeWithTag("SettingsNotificationRow").performClick()

        scenario?.onActivity {
            val started = shadowOf(it).nextStartedActivity
            assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started.action)
            assertEquals(it.packageName, started.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        }
    }

    @Test
    fun `내 프로필의 저장은 바꾼 값이 없으면 꺼져 있다 (#34)`() {
        launch()
        openSettings()
        compose.onNodeWithTag("SettingsProfileCard").performClick()
        waitFor("MyProfileScreen")

        compose.onNodeWithText("저장").assertIsNotEnabled()
    }

    @Test
    fun `설정에 다시 돌아오면 내 정보를 다시 불러온다 (#36 AC-6, AC-11)`() {
        launch()
        openSettings()
        compose.onNodeWithTag("SettingsProfileCard").performClick()
        waitFor("MyProfileScreen")

        runTest { api.updateProfile("새 태풍", "star") }
        pressSystemBack()

        waitForGone("MyProfileScreen")
        waitForText("새 태풍")
    }

    @Test
    fun `로그아웃 다이얼로그는 그만두면 그대로이고, 로그아웃하면 로그인 화면이다 (#36 AC-13, AC-14)`() {
        launch()
        openSettings()
        compose.onNodeWithTag("SettingsLogoutRow").performScrollTo().performClick()
        waitForText("로그아웃할까요?")
        compose.onNodeWithText("그만두기").performClick()
        waitFor("SettingsScreen")

        compose.onNodeWithTag("SettingsLogoutRow").performClick()
        waitForText("로그아웃할까요?")
        compose.onAllNodes(hasText("로그아웃")).onLast().performClick()

        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING }
        waitForGone("SettingsScreen")
    }

    @Test
    fun `탈퇴는 다음 가족장, 확인을 거치고 그만두면 설정이다 (#36 AC-21, AC-24)`() {
        launch()
        openSettings()
        compose.onNodeWithTag("SettingsWithdrawRow").performScrollTo().performClick()
        waitFor("NextLeaderContinue")
        compose.onNodeWithTag("NextLeaderRow-${MockData.ID.MOM}").performClick()
        compose.onNodeWithTag("NextLeaderContinue").performClick()
        waitFor("WithdrawScreen")

        pressSystemBack()
        waitForText("엄마에게 맡기고 계속하기")
        compose.onNodeWithTag("NextLeaderContinue").performClick()
        waitFor("WithdrawCancel")
        compose.onNodeWithTag("WithdrawCancel").performClick()

        waitForGone("WithdrawScreen")
        waitFor("SettingsScreen")
    }

    @Test
    fun `탈퇴하면 로그인 화면에 토스트가 뜬다 (#36 AC-25)`() {
        launch()
        openSettings()
        compose.onNodeWithTag("SettingsWithdrawRow").performScrollTo().performClick()
        waitFor("NextLeaderContinue")
        compose.onNodeWithTag("NextLeaderContinue").performClick()
        waitFor("WithdrawConfirm")
        compose.onNodeWithTag("WithdrawConfirm").performClick()
        compose.onNodeWithTag("WithdrawButton").performClick()

        compose.waitUntil(TIMEOUT_MS) { appFlow().phase.value == AppPhase.ONBOARDING }
        waitForText("탈퇴했어요. 그동안 함께해 줘서 고마워요")
    }

    @Test
    fun `디버그 시작 화면은 설정 위의 화면을 연다`() {
        launch("withdraw")

        waitFor("WithdrawScreen")
        pressSystemBack()

        waitFor("SettingsScreen")
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}
