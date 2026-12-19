package app.yakmeogeotgae

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.feature.family.FamilyTabToast
import app.yakmeogeotgae.feature.family.FamilyTabToastMessage
import app.yakmeogeotgae.feature.family.PetToast
import app.yakmeogeotgae.feature.family.toItem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 서버가 거절한(403) 토스트는 check가 아니라 warn 아이콘이다 [#163] */
@RunWith(RobolectricTestRunner::class)
class ForbiddenToastTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun `가족 탭의 403 토스트는 warn이다 #163`() {
        val toast = FamilyTabToast(FamilyTabToastMessage.Forbidden, id = 1)
        assertEquals(AppIcons.warn, toast.toItem(resources) {}.icon)
    }

    @Test
    fun `반려동물 화면의 403 토스트는 warn이다 #163`() {
        val toast = PetToast(PetToast.Kind.FORBIDDEN, id = 1)
        assertEquals(AppIcons.warn, toast.toItem(resources) {}.icon)
    }
}
