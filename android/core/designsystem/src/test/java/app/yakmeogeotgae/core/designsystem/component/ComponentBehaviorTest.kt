package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 부품을 누르고 읽는 동작 [#14 AC-6, AC-8, AC-9, AC-11, AC-14, AC-16, AC-17, AC-19] */
@RunWith(RobolectricTestRunner::class)
class ComponentBehaviorTest {
    @get:Rule
    val compose = createComposeRule()

    private fun item(state: DoseRowState) = DoseRowItem("1", PetIcon.Dog1, "콩이", "심장약 0.5정", "오후 8:00", state)

    @Test
    fun `복용 줄의 버튼 밖, 먹였어요, 잔소리를 누르면 콜백이 한 번씩 불린다 #14 AC-6`() {
        val events = mutableListOf<String>()
        compose.setContent {
            YakTheme(darkTheme = false) {
                DoseRow(item(DoseRowState.Due), onTap = { events += "tap" }, onGive = { events += "give" }, onNudge = { events += "nudge" })
            }
        }

        compose.onNodeWithContentDescription("심장약 0.5정, 콩이, 오후 8:00").performClick()
        compose.onNodeWithText("먹였어요").performClick()
        compose.onNodeWithContentDescription("잔소리").performClick()

        assertEquals(listOf("tap", "give", "nudge"), events)
    }

    @Test
    fun `ready 줄에는 잔소리가 없고, 먹임 줄에는 먹였어요와 잔소리가 없다 #14 AC-6`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                Column {
                    DoseRow(item(DoseRowState.Ready), {}, {}, {})
                    DoseRow(item(DoseRowState.Done(MemberIcon.Sun, "누나", "오후 8:09")), {}, {}, {})
                }
            }
        }

        compose.onAllNodesWithContentDescription("잔소리").assertCountEquals(0)
        compose.onNodeWithText("먹였어요").assertExists() // ready 줄의 버튼 하나뿐
    }

    @Test
    fun `복용 줄을 한 문장으로 읽고 버튼은 이름으로 읽으며 누를 곳은 44 이상이다 #14 AC-8`() {
        compose.setContent { YakTheme(darkTheme = false) { DoseRow(item(DoseRowState.Miss), {}, {}, {}) } }

        compose.onNodeWithContentDescription("심장약 0.5정, 콩이, 오후 8:00, 놓침").assertExists()
        compose
            .onNodeWithContentDescription("잔소리")
            .assertWidthIsAtLeast(44.dp)
            .assertHeightIsAtLeast(44.dp)
        compose.onNodeWithText("먹였어요").assertHeightIsAtLeast(44.dp).assertWidthIsAtLeast(44.dp)
    }

    @Test
    fun `DoneFold의 펼치기를 누르면 내용이 보이고 접기로 바뀐다 #14 AC-9`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                DoneFold(title = "3개 모두 챙겼어요", detail = "오전 8:00") { Text("펼친 내용") }
            }
        }
        compose.onNodeWithText("펼친 내용").assertDoesNotExist()

        compose.onNodeWithText("3개 모두 챙겼어요").performClick()
        compose.onNodeWithText("펼친 내용").assertExists()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "접기")).assertExists()

        compose.onNodeWithText("3개 모두 챙겼어요").performClick()
        compose.onNodeWithText("펼친 내용").assertDoesNotExist()
    }

    @Test
    fun `칩과 세그먼트의 칸을 누르면 그 칸이 선택됨이 된다 #14 AC-11`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                var chip by remember { mutableIntStateOf(0) }
                var segment by remember { mutableIntStateOf(0) }
                Column {
                    ChoiceChip("지금", chip == 0, { chip = 0 })
                    ChoiceChip("예정 시각", chip == 1, { chip = 1 })
                    Segmented(listOf(SegmentedItem(0, "매일"), SegmentedItem(1, "요일마다")), segment, { segment = it })
                }
            }
        }

        compose.onNodeWithText("예정 시각").performClick()
        compose.onNodeWithText("요일마다").performClick()

        compose.onNodeWithText("예정 시각").assertIsSelected()
        compose.onNodeWithText("지금").assertIsNotSelected()
        compose.onNodeWithText("요일마다").assertIsSelected()
        compose.onNodeWithText("매일").assertIsNotSelected()
    }

    @Test
    fun `코드 칸에 글자를 넣으면 대문자 6자로 걸러지고 찰 때 한 번 완료한다 #14 AC-14`() {
        val completed = mutableListOf<String>()
        var code by mutableStateOf("")
        compose.setContent {
            YakTheme(darkTheme = false) {
                CodeInput("초대 코드", code, { code = it }, isError = false, onComplete = { completed += it })
            }
        }

        compose.onNodeWithContentDescription("초대 코드").performTextInput("kg-4a2x9")

        assertEquals("KG4A2X", code)
        assertEquals(listOf("KG4A2X"), completed)
    }

    @Test
    fun `잠긴 코드 칸은 입력을 받지 않고 풀리면 다시 받는다 #20 AC-25`() {
        var code by mutableStateOf("")
        var locked by mutableStateOf(true)
        compose.setContent {
            YakTheme(darkTheme = false) {
                CodeInput("초대 코드", code, { code = it }, isError = false, onComplete = {}, isLocked = locked)
            }
        }

        compose.onNodeWithContentDescription("초대 코드").assertIsNotEnabled()

        locked = false
        compose.onNodeWithContentDescription("초대 코드").assertIsEnabled().performTextInput("kg4")
        assertEquals("KG4", code)
    }

    @Test
    fun `처음부터 포커스를 주는 코드 칸은 열리면 입력할 곳이 된다 #20 AC-18`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                CodeInput("초대 코드", "", {}, isError = false, onComplete = {}, focusesOnAppear = true)
            }
        }

        compose.onNodeWithContentDescription("초대 코드").assertIsFocused()
    }

    @Test
    fun `시트를 열면 시트가 보이고 바깥을 누르면 닫힘을 요청한다 #14 AC-16`() {
        var dismissed = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                AppSheet(isPresented = true, onDismiss = { dismissed++ }) { Text("이번 약을 건너뛸까요?") }
            }
        }

        compose.onNodeWithTag("AppSheet").assertExists()
        compose.onNodeWithText("이번 약을 건너뛸까요?").assertExists()

        compose.onNodeWithTag("AppSheetScrim").performClick()
        assertEquals(1, dismissed)
    }

    @Test
    fun `다이얼로그는 바깥을 눌러도 남고 버튼을 눌러야 닫힌다 #14 AC-17`() {
        val events = mutableListOf<String>()
        var content: AppDialogContent? by mutableStateOf(null)
        compose.setContent { YakTheme(darkTheme = false) { AppDialog(content, onDismiss = { content = null }) } }
        content =
            AppDialogContent(
                title = "기록을 취소할까요?",
                message = "기록을 지워요.",
                actions =
                    AppDialogActions.Pair(
                        cancel = AppDialogButton("그만두기", ButtonKind.Secondary) { events += "cancel" },
                        confirm = AppDialogButton("기록 취소", ButtonKind.Dark) { events += "confirm" },
                    ),
            )
        compose.waitForIdle()

        compose.onNodeWithTag("AppDialog").assertExists()
        compose.onNodeWithTag("AppDialogScrim").performClick()
        compose.onNodeWithTag("AppDialog").assertExists()

        compose.onNodeWithText("기록 취소").performClick()
        compose.waitForIdle()
        assertEquals(listOf("confirm"), events)
        compose.onNodeWithTag("AppDialog").assertDoesNotExist()
    }

    @Test
    fun `토스트의 행동 글자를 누르면 행동이 불리고 토스트가 닫힌다 #14 AC-19`() {
        var undone = 0
        lateinit var state: ToastState
        compose.setContent {
            YakTheme(darkTheme = false) {
                state = rememberToastState()
                ToastHost(state) {}
            }
        }
        // 되돌리기 막대의 5초 애니메이션을 기다리지 않게 시계를 직접 돌린다.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.show(AppToastItem(AppIcons.check, "먹였어요", AppToastAction("되돌리기", isUndo = true) { undone++ })) }
        compose.mainClock.advanceTimeBy(1_000)

        compose.onNodeWithText("되돌리기").performClick()
        compose.mainClock.advanceTimeBy(1_000)

        assertEquals(1, undone)
        compose.onNodeWithTag("AppToast").assertDoesNotExist()
    }
}
