package app.yakmeogeotgae

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.gallery.GalleryHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 상태 바와 내비게이션 바 뒤까지 그린다. 아이콘 색은 시스템 모드를 따른다(화이트는 어둡게, 다크는 밝게).
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // 탭 바가 내비게이션 바 자리를 덮으므로 시스템이 반투명 막을 따로 그리지 않게 한다.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            YakTheme {
                // 디버그 빌드는 부품 갤러리를 덮을 수 있고, 릴리스 빌드는 RootScreen만 그린다(src/debug, src/release).
                GalleryHost(intent) { RootScreen() }
            }
        }
    }
}
