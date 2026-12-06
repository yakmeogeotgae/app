package app.yakmeogeotgae

import app.yakmeogeotgae.core.designsystem.AppIcons
import org.junit.Assert.assertEquals
import org.junit.Test

class AppTabTest {
    @Test
    fun `탭은 왼쪽부터 오늘, 약, 기록, 가족이다 #13 AC-2`() {
        assertEquals(
            listOf(R.string.tab_today, R.string.tab_medication, R.string.tab_history, R.string.tab_family),
            AppTab.entries.map { it.titleRes },
        )
    }

    @Test
    fun `탭 아이콘은 clock, pill, cal, users다 #13 AC-2`() {
        assertEquals(
            listOf(AppIcons.clock, AppIcons.pill, AppIcons.cal, AppIcons.users),
            AppTab.entries.map { it.icon },
        )
    }
}
