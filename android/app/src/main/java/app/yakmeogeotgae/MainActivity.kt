package app.yakmeogeotgae

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.PushInbox
import app.yakmeogeotgae.flow.SituationRunner
import app.yakmeogeotgae.gallery.GalleryHost
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.readLaunchOptions
import app.yakmeogeotgae.platform.AppleWebLogin
import app.yakmeogeotgae.platform.LegalLinks
import app.yakmeogeotgae.platform.PushNotifications
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var flow: AppFlow

    @Inject lateinit var launchOptions: LaunchOptionsStore

    @Inject lateinit var legalLinks: LegalLinks

    @Inject lateinit var appleWebLogin: AppleWebLogin

    /** 목 API와 시계를 쓰므로 시작 인자를 읽은 뒤에 만든다 */
    @Inject lateinit var situationRunner: Lazy<SituationRunner>

    @Inject lateinit var pushInbox: PushInbox

    /** 앱이 켜져 있을 때 누른 알림 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        PushNotifications.payload(intent)?.let(pushInbox::receive)
    }

    /** Apple 로그인 탭을 결과 없이 닫고 돌아오면 취소다(#42 AC-2). 결과가 오면 그 액티비티가 먼저 전달한다. */
    override fun onResume() {
        super.onResume()
        appleWebLogin.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 상태 바와 내비게이션 바 뒤까지 그린다. 아이콘 색은 시스템 모드를 따른다(화이트는 어둡게, 다크는 밝게).
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // 처음 열 때만 디버그 시작 인자를 읽는다(릴리스 빌드는 기본값). 뷰모델과 API는 이 뒤에 만들어진다.
        if (savedInstanceState == null) {
            launchOptions.options = readLaunchOptions(intent)
            flow.start(launchOptions.options.screen)
            launchOptions.options.situation?.let { situationRunner.get().request(it) }
            PushNotifications.payload(intent)?.let(pushInbox::receive)
        }
        // 탭 바가 내비게이션 바 자리를 덮으므로 시스템이 반투명 막을 따로 그리지 않게 한다.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val situations = situationRunner.get()
        setContent {
            YakTheme {
                // 디버그 빌드는 부품 갤러리를 덮을 수 있고, 릴리스 빌드는 앱 화면만 그린다(src/debug, src/release).
                GalleryHost(intent, situations) { AppRoot(flow = flow, links = legalLinks, situations = situations) }
            }
        }
    }
}
