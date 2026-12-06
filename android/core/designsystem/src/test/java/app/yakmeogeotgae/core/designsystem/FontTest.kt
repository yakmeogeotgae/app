package app.yakmeogeotgae.core.designsystem

import android.content.Context
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FontTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `Pretendard 네 굵기의 글꼴 파일을 읽는다 #13 AC-7`() {
        val fonts =
            listOf(
                R.font.pretendard_medium,
                R.font.pretendard_semibold,
                R.font.pretendard_bold,
                R.font.pretendard_extrabold,
            )

        fonts.forEach { assertNotNull(context.resources.getFont(it)) }
    }

    @Test
    fun `Pretendard 글꼴 가족은 500, 600, 700, 800을 쓴다 #13 AC-7`() {
        val weights = (Pretendard as FontListFontFamily).fonts.map { it.weight.weight }

        assertEquals(listOf(500, 600, 700, 800), weights)
    }
}
