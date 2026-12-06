package app.yakmeogeotgae

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppSetupTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `런처에 보이는 앱 이름은 약먹었개다 #13 AC-1`() {
        val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)

        assertEquals("약먹었개", context.packageManager.getApplicationLabel(info).toString())
    }

    @Test
    fun `앱 아이콘은 적응형 아이콘이다 #13 AC-1`() {
        val info = context.packageManager.getApplicationInfo(context.packageName, 0)

        val icon = context.getDrawable(info.icon)

        assertTrue("런처 아이콘이 적응형이 아니다: $icon", icon is AdaptiveIconDrawable)
        val adaptive = icon as AdaptiveIconDrawable
        assertTrue(adaptive.foreground.intrinsicWidth > 0)
        assertTrue(adaptive.background.intrinsicWidth > 0)
    }

    @Test
    fun `앱 화면은 iOS와 같이 세로로 고정된다 #13 AI가 정한 것`() {
        val activity = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.screenOrientation)
    }
}
