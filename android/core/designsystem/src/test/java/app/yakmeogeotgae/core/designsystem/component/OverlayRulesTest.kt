package app.yakmeogeotgae.core.designsystem.component

import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 토스트 시간과 바꾸기, 시트 끌어 닫기, 등장 방식, 발도장 [#14 AC-16, AC-19, AC-23, AC-24] */
@OptIn(ExperimentalCoroutinesApi::class)
class OverlayRulesTest {
    private fun TestScope.toastState() = ToastState(backgroundScope)

    @Test
    fun `토스트는 3초 뒤 사라진다 #14 AC-19`() =
        runTest {
            val state = toastState()
            state.show(AppToastItem(AppIcons.copy, "초대 코드를 복사했어요"))
            runCurrent()

            advanceTimeBy(ComponentMotion.TOAST_DURATION - 1)
            runCurrent()
            assertTrue(state.current != null)
            advanceTimeBy(1)
            runCurrent()
            assertNull(state.current)
        }

    @Test
    fun `되돌리기 토스트는 5초 동안 보인다 #14 AC-19`() =
        runTest {
            val state = toastState()
            state.show(AppToastItem(AppIcons.check, "먹였어요", AppToastAction("되돌리기", isUndo = true) {}))
            runCurrent()

            advanceTimeBy(4_999)
            runCurrent()
            assertTrue(state.current != null)
            advanceTimeBy(1)
            runCurrent()
            assertNull(state.current)
        }

    @Test
    fun `새 토스트가 앞 토스트를 바로 바꾸고 앞 타이머는 새 토스트를 닫지 않는다 #14 AC-19`() =
        runTest {
            val state = toastState()
            state.show(AppToastItem(AppIcons.copy, "첫째"))
            advanceTimeBy(2_000)
            val second = AppToastItem(AppIcons.copy, "둘째")
            state.show(second)
            runCurrent()
            assertSame(second, state.current)

            advanceTimeBy(1_500) // 첫째의 3초가 지난다
            runCurrent()
            assertSame(second, state.current)
        }

    @Test
    fun `행동 글자를 누르면 행동을 부르고 닫는다 #14 AC-19`() =
        runTest {
            val state = toastState()
            var undone = 0
            val item = AppToastItem(AppIcons.check, "먹였어요", AppToastAction("되돌리기", isUndo = true) { undone++ })
            state.show(item)

            state.performAction(item.id)

            assertEquals(1, undone)
            assertNull(state.current)
        }

    @Test
    fun `바뀌어 내려가는 중인 토스트의 행동 글자를 누르면 아무 행동도 부르지 않는다 #14 AC-19`() =
        runTest {
            val state = toastState()
            val calls = mutableListOf<String>()
            val old = AppToastItem(AppIcons.check, "먹였어요", AppToastAction("되돌리기", isUndo = true) { calls += "undo" })
            val new = AppToastItem(AppIcons.cloudOff, "인터넷 연결을 확인해 주세요", AppToastAction("다시 시도") { calls += "retry" })
            state.show(old)
            state.show(new)

            state.performAction(old.id)

            assertEquals(emptyList<String>(), calls)
            assertSame(new, state.current)
        }

    @Test
    fun `높이의 30퍼센트를 넘게 끌거나 속도 700을 넘으면 시트가 닫힌다 #14 AC-16`() {
        assertFalse(SheetDrag.shouldDismiss(translation = 30f, velocity = 0f, height = 100f))
        assertTrue(SheetDrag.shouldDismiss(translation = 31f, velocity = 0f, height = 100f))
        assertFalse(SheetDrag.shouldDismiss(translation = 0f, velocity = 700f, height = 100f))
        assertTrue(SheetDrag.shouldDismiss(translation = 0f, velocity = 701f, height = 100f))
        assertFalse(SheetDrag.shouldDismiss(translation = 50f, velocity = 0f, height = 0f))
    }

    @Test
    fun `동작 줄이기면 시트 다이얼로그 토스트가 페이드로 나타난다 #14 AC-24`() {
        assertEquals(AppEntrance.Fade, AppEntrance.sheet(reduceMotion = true))
        assertEquals(AppEntrance.Fade, AppEntrance.dialog(reduceMotion = true))
        assertEquals(AppEntrance.Fade, AppEntrance.toast(reduceMotion = true))
        assertEquals(AppEntrance.SlideUp, AppEntrance.sheet(reduceMotion = false))
        assertEquals(AppEntrance.ScaleFade, AppEntrance.dialog(reduceMotion = false))
        assertEquals(AppEntrance.SlideUpFade, AppEntrance.toast(reduceMotion = false))
    }

    @Test
    fun `발도장은 두 개가 0점1초 차이로 찍히고 동작 줄이기면 없다 #14 AC-23`() {
        assertEquals(listOf(Paw(isStart = true, delayMillis = 0), Paw(isStart = false, delayMillis = 100)), PawBurstPlan.paws(false))
        assertTrue(PawBurstPlan.paws(true).isEmpty())
    }
}
