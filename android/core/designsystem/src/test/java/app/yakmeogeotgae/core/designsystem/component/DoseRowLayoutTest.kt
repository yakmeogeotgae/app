package app.yakmeogeotgae.core.designsystem.component

import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 복용 줄의 상태 7개마다 오른쪽 영역과 읽을 문장 [#14 AC-5, AC-6, AC-8] */
class DoseRowLayoutTest {
    private val texts =
        DoseRowTexts(
            give = "먹였어요",
            nudge = "잔소리",
            waitFrom = { "${it}부터" },
            waitRecord = "기록할 수 있어요",
            missed = "놓침",
            badgeDone = "먹임",
            badgeSkip = "건너뜀",
            badgeMiss = "놓침",
        )

    private fun layout(state: DoseRowState) = DoseRowLayout.of(DoseRowItem("1", PetIcon.Dog1, "콩이", "심장약 0.5정", "오후 8:00", state), texts)

    @Test
    fun `wait는 기록 가능 시각을 두 줄로 쓰고 버튼이 없다 #14 AC-5 AC-6`() {
        val layout = layout(DoseRowState.Wait("오후 9:00"))

        assertEquals(DoseRowLayout.Trailing.WaitNote("오후 9:00부터", "기록할 수 있어요"), layout.trailing)
        assertFalse(layout.hasActions)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00, 오후 9:00부터 기록할 수 있어요", layout.accessibilityText)
    }

    @Test
    fun `ready는 먹였어요만 있고 잔소리가 없다 #14 AC-5 AC-6`() {
        assertEquals(DoseRowLayout.Trailing.Actions(showsNudge = false, giveKind = ButtonKind.Primary), layout(DoseRowState.Ready).trailing)
    }

    @Test
    fun `due는 잔소리와 accent 먹였어요가 있다 #14 AC-5 AC-6`() {
        assertEquals(DoseRowLayout.Trailing.Actions(showsNudge = true, giveKind = ButtonKind.Primary), layout(DoseRowState.Due).trailing)
    }

    @Test
    fun `miss는 잔소리와 tint 먹였어요가 있고 보조 줄 앞에 놓침을 붙인다 #14 AC-5 AC-8`() {
        val layout = layout(DoseRowState.Miss)

        assertEquals(DoseRowLayout.Trailing.Actions(showsNudge = true, giveKind = ButtonKind.Tint), layout.trailing)
        assertTrue(layout.showsMissedPrefix)
        assertEquals("놓침 · ", layout.missedPrefix)
        assertEquals("콩이 · 오후 8:00", layout.subtitle)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00, 놓침", layout.accessibilityText)
    }

    @Test
    fun `done은 먹임 배지와 누가 언제를 보인다 #14 AC-5 AC-8`() {
        val layout = layout(DoseRowState.Done(MemberIcon.Sun, "누나", "오후 8:09"))

        val badge = layout.trailing as DoseRowLayout.Trailing.Badge
        assertEquals(StatusBadgeKind.Done, badge.kind)
        assertEquals("먹임", badge.text)
        assertEquals(AppIcons.check, badge.icon)
        assertEquals("누나 · 오후 8:09", layout.detailText)
        assertFalse(layout.showsMissedPrefix)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00, 먹임, 누나, 오후 8:09", layout.accessibilityText)
    }

    @Test
    fun `탈퇴한 회원의 done도 이름과 시각을 보인다 #14 AC-5`() {
        val layout = layout(DoseRowState.Done(null, "알 수 없음", "오후 8:09"))

        val detail = (layout.trailing as DoseRowLayout.Trailing.Badge).detail
        assertEquals(DoseRowLayout.Detail(null, "알 수 없음", "오후 8:09"), detail)
    }

    @Test
    fun `skip은 건너뜀 배지와 건너뛴 사람, 사유를 보인다 #14 AC-5 AC-8`() {
        val layout = layout(DoseRowState.Skip(MemberIcon.Sun, "누나", "오후 8:09", "병원에서 쉬래요"))

        val badge = layout.trailing as DoseRowLayout.Trailing.Badge
        assertEquals(StatusBadgeKind.Skip, badge.kind)
        assertEquals(AppIcons.skip, badge.icon)
        assertEquals("누나 · 오후 8:09", layout.detailText)
        assertEquals("병원에서 쉬래요", layout.reasonText)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00, 건너뜀, 누나, 오후 8:09, 병원에서 쉬래요", layout.accessibilityText)
    }

    @Test
    fun `사유 없는 skip은 사유 줄이 없다 #14 AC-5`() {
        val layout = layout(DoseRowState.Skip(MemberIcon.Sun, "누나", "오후 8:09", null))

        assertNull(layout.reasonText)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00, 건너뜀, 누나, 오후 8:09", layout.accessibilityText)
    }

    @Test
    fun `closed는 놓침 배지만 있고 버튼이 없다 #14 AC-5 AC-6`() {
        val layout = layout(DoseRowState.Closed)

        assertEquals(DoseRowLayout.Trailing.Badge(StatusBadgeKind.Miss, "놓침", null, null), layout.trailing)
        assertFalse(layout.hasActions)
        assertNull(layout.detailText)
    }

    @Test
    fun `upcoming은 오른쪽이 비어 있다 #31 AC-12`() {
        val layout = layout(DoseRowState.Upcoming)

        assertEquals(DoseRowLayout.Trailing.Empty, layout.trailing)
        assertEquals("심장약 0.5정, 콩이, 오후 8:00", layout.accessibilityText)
    }
}
