package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import app.yakmeogeotgae.core.designsystem.YakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalTime

/** 시와 분 휠은 끝에서 이어지고, 시 휠이 11시와 12시 사이를 지나면 오전/오후가 바뀐다 [#163] */
@RunWith(RobolectricTestRunner::class)
class TimeWheelTest {
    @get:Rule
    val compose = createComposeRule()

    private var time by mutableStateOf(LocalTime.MIDNIGHT)

    private fun show(initial: LocalTime) {
        time = initial
        compose.setContent { YakTheme(darkTheme = false) { TimeWheel("먹인 시각", time, { time = it }) } }
        compose.waitForIdle()
    }

    private fun scroll(
        tag: String,
        item: Int,
    ) {
        compose.onNodeWithTag(tag).performScrollToIndex(item)
        compose.waitForIdle()
    }

    @Test
    fun `분 00에서 위로 한 칸 돌리면 59분이다 #163`() {
        show(LocalTime.of(9, 0))
        scroll("TimeWheelMinute", TimeWheelLoop.start(0, 60) - 1)
        assertEquals(LocalTime.of(9, 59), time)
    }

    @Test
    fun `오전 11시에서 한 칸 더 돌리면 오후 12시이고 되돌리면 오전 11시다 #163`() {
        show(LocalTime.of(11, 0))
        val eleven = TimeWheelLoop.start(TimeWheelIndex.hour(LocalTime.of(11, 0)), 12)
        scroll("TimeWheelHour", eleven + 1)
        assertEquals(LocalTime.of(12, 0), time)
        scroll("TimeWheelHour", eleven)
        assertEquals(LocalTime.of(11, 0), time)
    }

    @Test
    fun `밖에서 시각을 바꾸면 휠만 따라가고 값은 그대로다 #163`() {
        show(LocalTime.of(11, 0))
        time = LocalTime.of(12, 30)
        compose.waitForIdle()
        assertEquals(LocalTime.of(12, 30), time)
    }
}
