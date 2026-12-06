package app.yakmeogeotgae.feature.start

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 소개 화면(H1-Splash, App-1-Login)의 주색 단색 배경과 아래쪽 옅은 언덕(DESIGN.md 규칙 1). 장식이라 읽지 않는다. */
@Composable
fun IntroBackground(
    hillHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    LightSystemBarIcons()
    Box(modifier.fillMaxSize().background(colors.accent)) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = StartLayout.hillRadius.toPx()
            drawCircle(
                color = colors.onAccent.copy(alpha = StartLayout.HILL_ALPHA),
                radius = radius,
                center = Offset(size.width / 2, size.height - hillHeight.toPx() + radius),
            )
        }
    }
}

/** 주색 위라 상태 바와 내비게이션 바 아이콘을 밝게 한다(android/CLAUDE.md). 화면을 떠나면 되돌린다. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val beforeStatus = controller?.isAppearanceLightStatusBars
        val beforeNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (beforeStatus != null) controller.isAppearanceLightStatusBars = beforeStatus
            if (beforeNavigation != null) controller.isAppearanceLightNavigationBars = beforeNavigation
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun IntroBackgroundLightPreview() {
    YakTheme(darkTheme = false) { IntroBackground(StartLayout.loginHillHeight) }
}

@Preview(name = "다크")
@Composable
private fun IntroBackgroundDarkPreview() {
    YakTheme(darkTheme = true) { IntroBackground(StartLayout.loginHillHeight) }
}
