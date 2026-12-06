package app.yakmeogeotgae.core.designsystem.component

import android.graphics.Color
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.YakTheme

/**
 * 시트·다이얼로그·토스트가 나타나는 방식 (12-motion "시트·다이얼로그·토스트", 0절 동작 줄이기).
 * 동작 줄이기가 켜지면 크기와 이동 없이 0.15초 페이드만 쓴다. iOS `AppEntrance`와 같다.
 */
enum class AppEntrance {
    Fade,

    /** 0.95→1배 + 페이드 0.2초 (다이얼로그 카드) */
    ScaleFade,

    /** 아래에서 스프링으로 올라오며 페이드 (토스트) */
    SlideUpFade,

    /** 아래에서 스프링으로 올라옴 (시트, M5) */
    SlideUp,
    ;

    fun enter(): EnterTransition =
        when (this) {
            Fade -> fadeIn(tween(Motion.REDUCED_FADE))
            ScaleFade -> scaleIn(Motion.enter(Motion.FAST), ComponentMotion.DIALOG_SCALE) + fadeIn(Motion.enter(Motion.FAST))
            SlideUpFade -> slideInVertically(Motion.springSpec()) { it } + fadeIn(Motion.enter(Motion.FAST))
            SlideUp -> slideInVertically(Motion.springSpec()) { it }
        }

    /** 닫기: 다이얼로그는 0.15초 페이드, 시트·토스트는 0.2초 easeIn으로 내려간다. */
    fun exit(): ExitTransition =
        when (this) {
            Fade, ScaleFade -> fadeOut(tween(Motion.REDUCED_FADE))
            SlideUpFade -> slideOutVertically(Motion.exit()) { it / 2 } + fadeOut(Motion.exit())
            SlideUp -> slideOutVertically(Motion.exit()) { it }
        }

    companion object {
        fun dialog(reduceMotion: Boolean): AppEntrance = if (reduceMotion) Fade else ScaleFade

        fun toast(reduceMotion: Boolean): AppEntrance = if (reduceMotion) Fade else SlideUpFade

        fun sheet(reduceMotion: Boolean): AppEntrance = if (reduceMotion) Fade else SlideUp
    }
}

/**
 * 화면 전체를 덮는 창 하나. 시트와 다이얼로그가 쓴다(spec #14 "AI가 정한 것").
 * 어디에서 띄워도 탭 바와 상태 바까지 덮고, TalkBack은 아래 화면을 읽지 않는다.
 * 시스템이 그리는 어둡게와 창 애니메이션은 끄고, 덮개(overlay)와 움직임은 부품이 그린다.
 * [onBack]이 없으면 시스템 뒤로 가기에 닫히지 않는다.
 */
@Composable
internal fun OverlayWindow(
    onBack: (() -> Unit)?,
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { onBack?.invoke() },
        properties =
            DialogProperties(
                dismissOnBackPress = onBack != null,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val lightBars = !YakTheme.colors.isDark
        SideEffect {
            window?.run {
                setDimAmount(0f)
                setWindowAnimations(0)
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                // 창을 상태 바·내비게이션 바·카메라 구멍 자리까지 펼친다. 없으면 그 띠가 검게 남는다.
                // 인셋은 부품이 직접 더한다(시트 아래 여백).
                addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    attributes = attributes.apply { fitInsetsTypes = 0 }
                }
                // 다이얼로그 창은 시스템 바 배경을 직접 그리지 않아 시스템이 검게 칠한다. 직접 그리고 투명하게 둔다.
                addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                @Suppress("DEPRECATION")
                statusBarColor = Color.TRANSPARENT
                @Suppress("DEPRECATION")
                navigationBarColor = Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    isNavigationBarContrastEnforced = false
                    isStatusBarContrastEnforced = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    attributes =
                        attributes.apply {
                            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        }
                }
                WindowCompat.getInsetsController(this, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
        Box(Modifier.fillMaxSize()) { content() }
    }
}
