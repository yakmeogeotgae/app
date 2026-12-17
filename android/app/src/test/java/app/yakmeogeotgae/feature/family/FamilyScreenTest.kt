package app.yakmeogeotgae.feature.family

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.domain.model.BannedMember
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** 가족 탭, 구성원 메뉴, 내보낸 사람의 화면(#35). 상태는 뷰모델 테스트가, 여기서는 그리기와 누름을 본다. */
@RunWith(RobolectricTestRunner::class)
class FamilyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<FamilyAction>()
    private var blocked = 0
    private var petRegister = 0

    @Test
    fun `새 코드 확인 다이얼로그는 코드에 조사를 붙인 문장이다 (#68)`() {
        compose.setContent {
            YakTheme(darkTheme = false) {
                FamilyDialogHost(FamilyDialog.NewCode("K7Q2XM"), {})
            }
        }

        compose.onNodeWithText("지금 코드 K7Q2XM은 바로 쓸 수 없게 돼요.").assertIsDisplayed()
    }

    private fun show(state: FamilyUiState) {
        compose.setContent {
            YakTheme(darkTheme = false) {
                FamilyContent(
                    state,
                    { actions += it },
                    onFamilyTap = {},
                    onBlocked = { blocked += 1 },
                    onPetRegister = { petRegister += 1 },
                )
            }
        }
    }

    @Test
    fun `가족장은 초대 코드를 한 칸씩 읽고 남은 시간과 버튼 셋이 있다 (#35 AC-1·AC-3)`() {
        show(FamilyTabSamples.leader())

        compose.onNodeWithContentDescription("K 7 Q 2 M X").assertIsDisplayed()
        compose.onNodeWithText("23시간 12분 남았어요").assertIsDisplayed()
        compose.onNodeWithTag("InviteCopy").performClick()
        compose.onNodeWithTag("InviteShare").performClick()
        compose.onNodeWithTag("InviteNewCode").performClick()

        assertEquals(listOf(FamilyAction.CopyCode, FamilyAction.ShareCode, FamilyAction.RequestNewCode), actions)
    }

    @Test
    fun `구성원은 나에 (나)가 붙고 가족장 배지가 있고, 다른 사람의 메뉴는 이름이 있는 44dp 버튼이다 (#35 AC-11·AC-12)`() {
        show(FamilyTabSamples.leader())

        compose.onNodeWithText("구성원 3명").assertIsDisplayed()
        compose.onNodeWithText("태풍 (나)").assertIsDisplayed()
        compose.onNodeWithText("가족장").assertIsDisplayed()
        compose.onNodeWithTag("MemberMenu-member-taepung").assertDoesNotExist()
        compose
            .onNodeWithContentDescription("아빠 메뉴")
            .performScrollTo()
            .assertWidthIsAtLeast(44.dp)
            .assertHeightIsAtLeast(44.dp)
            .performClick()

        assertEquals(listOf(FamilyAction.OpenMenu(FamilyTabSamples.dad)), actions)
    }

    @Test
    fun `가족장은 더 보기의 내보낸 사람과 반려동물 등록으로 간다 (#35 AC-19·AC-20·AC-21)`() {
        show(FamilyTabSamples.leader())

        compose.onNodeWithText("강아지 · 약 3개").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("FamilyPetAdd").performScrollTo().performClick()
        compose.onNodeWithText("1명 · 가족장에게만 보여요").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("FamilyBlockedRow").performScrollTo().performClick()
        compose.onNodeWithText("가족 삭제").performScrollTo().assertIsDisplayed()

        assertEquals(1, petRegister)
        assertEquals(1, blocked)
    }

    @Test
    fun `가족장이 아니면 가족장 배너이고 메뉴와 관리 줄이 없다 (#35 AC-10, FAM-9)`() {
        show(FamilyTabSamples.member())

        compose.onNodeWithText("초대 코드는 가족장 태풍이 만들고 보내 줘요.").assertIsDisplayed()
        compose.onNodeWithText("엄마 (나)").assertIsDisplayed()
        compose.onNodeWithTag("MemberMenu-member-taepung").assertDoesNotExist()
        compose.onNodeWithTag("FamilyBlockedRow").assertDoesNotExist()
        compose.onNodeWithTag("FamilyRenameRow").assertDoesNotExist()
        compose.onNodeWithTag("FamilyDeleteRow").assertDoesNotExist()
        compose.onNodeWithText("더 보기").assertDoesNotExist()
        compose.onNodeWithTag("FamilyStarRow").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `반려동물이 없으면 점선 카드의 등록하기가 등록으로 간다 (#35 AC-18)`() {
        show(FamilyTabSamples.leader().copy(pets = FamilyPetItems(), invite = InviteCardState.Empty(expired = false)))

        compose.onNodeWithText("가족을 초대해요").assertIsDisplayed()
        compose.onNodeWithTag("InviteCreate").performClick()
        compose.onNodeWithText("아직 등록한 반려동물이 없어요").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("반려동물 등록하기").performScrollTo().performClick()

        assertEquals(listOf(FamilyAction.CreateInvite), actions)
        assertEquals(1, petRegister)
    }

    @Test
    fun `불러오지 못하면 전체 화면 오류이고 다시 시도는 다시 불러온다 (#35 AC-23)`() {
        show(FamilyTabSamples.leader().copy(loadState = LoadState.FAILED))

        compose.onNodeWithText("잠시 문제가 생겼어요").assertIsDisplayed()
        compose.onNodeWithText("다시 시도").performClick()

        assertEquals(listOf(FamilyAction.Load), actions)
    }

    @Test
    fun `구성원 메뉴는 참여한 날과 가족 이름의 내보내기가 있다 (#35 AC-13)`() {
        var kicked = 0
        var closed = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                MemberMenuSheet(
                    item = MemberMenuItem(FamilyTabSamples.dad, "아빠", LocalDate.of(2026, 11, 20)),
                    familyName = "콩이네",
                    onKick = { kicked += 1 },
                    onClose = { closed += 1 },
                )
            }
        }

        compose.onNodeWithText("11월 20일에 참여했어요").assertIsDisplayed()
        compose.onNodeWithText("콩이네에서 내보내기").performClick()
        compose.onNodeWithText("닫기").performClick()

        assertEquals(1, kicked)
        assertEquals(1, closed)
    }

    @Test
    fun `내보낸 사람은 내보낸 날과 차단 풀기가 있고 뒤로 가기로 돌아간다 (#35 AC-21·AC-22)`() {
        val minsu = BannedMember("member-minsu", "민수", "star", bannedAt = null)
        val blockedActions = mutableListOf<BlockedAction>()
        var back = 0
        compose.setContent {
            YakTheme(darkTheme = false) {
                BlockedContent(
                    state =
                        BlockedUiState(
                            loadState = LoadState.LOADED,
                            items = BlockedItems(listOf(BlockedItem(minsu, "민수", LocalDate.of(2026, 12, 1)))),
                        ),
                    onAction = { blockedActions += it },
                    onBack = { back += 1 },
                )
            }
        }

        compose.onNodeWithText("12월 1일에 내보냈어요").assertIsDisplayed()
        compose.onNodeWithText("차단 풀기").performClick()
        compose.onNodeWithContentDescription("뒤로").performClick()

        assertEquals(listOf(BlockedAction.RequestUnban(minsu)), blockedActions)
        assertEquals(1, back)
    }
}
