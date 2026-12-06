package app.yakmeogeotgae.core.designsystem.component

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 부품 안의 고정 문구는 iOS Localizable.xcstrings와 같은 키, 같은 값이다 [#14 AC-25] */
@RunWith(RobolectricTestRunner::class)
class DesignTextTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `부품 문구 키마다 iOS와 같은 문구를 읽는다 #14 AC-25`() {
        val expected =
            mapOf(
                R.string.dose_give to "먹였어요",
                R.string.dose_nudge to "잔소리",
                R.string.dose_wait_record to "기록할 수 있어요",
                R.string.dose_missed to "놓침",
                R.string.badge_done to "먹임",
                R.string.badge_skip to "건너뜀",
                R.string.badge_miss to "놓침",
                R.string.fold_expand to "펼치기",
                R.string.fold_collapse to "접기",
                R.string.common_back to "뒤로",
                R.string.common_close to "닫기",
            )

        expected.forEach { (id, text) -> assertEquals(text, context.getString(id)) }
        assertEquals("오후 9:00부터", context.getString(R.string.dose_wait_from, "오후 9:00"))
    }
}
