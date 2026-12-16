package app.yakmeogeotgae.feature.today

import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 잔소리 시트의 종이비행기(M6)와 동작 줄이기 [#30 AC-1] */
@RunWith(RobolectricTestRunner::class)
class NudgeSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<TodayAction>()

    private fun show(
        animatorScale: Float,
        isSent: Boolean,
    ) {
        val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, animatorScale)
        val nudge =
            NudgeUiState(
                recipients = listOf(NudgeUiState.Recipient("1", "누나", null, isSelected = true, waitMinutes = null)),
                messages = listOf("약 먹일 시간이에요"),
                selectedMessage = 0,
                isSending = isSent,
                isSent = isSent,
                banner = null,
            )
        compose.setContent {
            YakTheme(darkTheme = false) { Column { NudgeForm("콩이 심장약", nudge) { actions += it } } }
        }
    }

    private fun planes() =
        compose.onAllNodes(
            androidx.compose.ui.test
                .hasTestTag("NudgePlane"),
            useUnmergedTree = true,
        )

    @Test
    fun `보내면 비행기를 날려 달라고 알리고 서버가 받으면 비행기를 그린다`() {
        show(animatorScale = 1f, isSent = false)

        compose.onNodeWithTag("NudgeSend").performClick()

        assertEquals(listOf<TodayAction>(TodayAction.ConfirmNudge(flies = true)), actions)
    }

    @Test
    fun `서버가 받으면 종이비행기가 있다`() {
        show(animatorScale = 1f, isSent = true)

        assertEquals(1, planes().fetchSemanticsNodes().size)
    }

    @Test
    fun `동작 줄이기면 비행기 없이 닫아 달라고 알린다`() {
        show(animatorScale = 0f, isSent = false)

        compose.onNodeWithTag("NudgeSend").performClick()

        assertEquals(listOf<TodayAction>(TodayAction.ConfirmNudge(flies = false)), actions)
    }

    @Test
    fun `동작 줄이기면 서버가 받아도 버튼이 그대로이고 비행기가 없다`() {
        show(animatorScale = 0f, isSent = true)

        compose.onNodeWithTag("NudgeSend").assertIsDisplayed()
        assertEquals(0, planes().fetchSemanticsNodes().size)
    }
}
