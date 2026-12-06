// 약먹었개 햅틱 5종 (12-motion-and-interactions.md 0절)
// 이 다섯 가지만 써요. 같은 순간에 두 번 울리지 않아요. 동작 줄이기와 상관없이 울려요.
// View.performHapticFeedback 를 써서 휴대폰의 "터치 진동" 설정을 따라요. 세기는 기종마다 달라요.

package app.yakmeogeotgae.core.designsystem

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

enum class Haptic {
    Success,    // 먹였어요, 다 챙김
    Warning,    // 동시 기록 충돌 (409)
    Error,      // 초대 코드 틀림, 잠김
    Light,      // 잔소리 보냄, 건너뛰기 확정, 당김 새로고침 임계점
    Selection,  // 스와이프 임계점, 피커·칩 바꾸기, 시트 닫힘 임계점
}

fun View.play(haptic: Haptic) {
    val r = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R // API 30
    val constant = when (haptic) {
        Haptic.Success -> if (r) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        Haptic.Warning -> HapticFeedbackConstants.LONG_PRESS
        Haptic.Error -> if (r) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        Haptic.Light -> HapticFeedbackConstants.CONTEXT_CLICK
        Haptic.Selection -> HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

/** 컴포저블 안에서: val haptic = rememberHaptic(); haptic(Haptic.Success) */
@Composable
fun rememberHaptic(): (Haptic) -> Unit {
    val view = LocalView.current
    return remember(view) { { h: Haptic -> view.play(h) } }
}
