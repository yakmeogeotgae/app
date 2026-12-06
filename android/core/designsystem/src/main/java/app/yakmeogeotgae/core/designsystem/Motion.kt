// 약먹었개 모션 토큰 (12-motion-and-interactions.md 0절, 성격: 또렷하게)
// 길이·곡선은 이 파일에만 둬요. 화면에서 숫자를 직접 쓰지 않아요.
// 동작 줄이기(개발자 옵션·접근성의 애니메이션 끄기)가 켜지면 이동·크기·흔들림을 0.15초 페이드로 바꿔요. 햅틱은 그대로예요.

package app.yakmeogeotgae.core.designsystem

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

object Motion {
    // 길이 (ms)
    const val PRESS = 80            // 누름 0.96배
    const val RELEASE = 150         // 손 떼면 1배
    const val SWAP = 120            // 배지·상태 바뀜 (M1)
    const val FAST = 200
    const val NORMAL = 300
    const val SHEET = 350
    const val PROGRESS = 500        // 숫자·진행바
    const val REDUCED_FADE = 150
    const val UNDO_WINDOW = 5_000L  // 되돌리기 토스트
    const val SKELETON_DELAY = 300L // 이보다 빠르면 뼈대 안 보여 줌
    const val SPLASH_MAX = 1_200L

    const val PRESS_SCALE = 0.96f

    // 곡선
    /** 들어올 때 cubic-bezier(.2,.8,.2,1) */
    val Enter: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    /** 바뀔 때 cubic-bezier(.3,0,0,1) (M1 배지) */
    val Swap: Easing = CubicBezierEasing(0.3f, 0f, 0f, 1f)
    /** 나갈 때 */
    val Exit: Easing = EaseIn

    fun <T> enter(durationMs: Int = NORMAL): FiniteAnimationSpec<T> = tween(durationMs, easing = Enter)
    fun <T> swap(durationMs: Int = SWAP): FiniteAnimationSpec<T> = tween(durationMs, easing = Swap)
    fun <T> exit(durationMs: Int = FAST): FiniteAnimationSpec<T> = tween(durationMs, easing = Exit)

    /** 시트·토스트·당김 복귀 스프링 (mass 1, stiffness 420, damping 30 → 감쇠비 약 0.73) */
    fun <T> springSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.73f, stiffness = 420f)

    /** 보상 순간(발도장, 마지막 약 마스코트, 다 챙김)만 통통 */
    fun <T> bouncySpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.55f, stiffness = 220f)

    /** 동작 줄이기가 켜져 있으면 페이드 길이로 바꿔요 */
    fun <T> resolve(spec: FiniteAnimationSpec<T>, reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) tween(REDUCED_FADE, easing = EaseOut) else spec

    /** 흔들림 (M4 충돌, M12 코드 틀림): 0 → -8 → 8 → -6 → 6 → 0 (dp), 0.3초 */
    val shake: FiniteAnimationSpec<Float> = keyframes {
        durationMillis = NORMAL
        0f at 0
        -8f at 60
        8f at 120
        -6f at 180
        6f at 240
        0f at 300
    }
}

/** 시스템에서 애니메이션을 껐는지 (iOS의 동작 줄이기에 해당) */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** 누름 효과 (모든 버튼·줄): 0.08초 동안 0.96배, 손을 떼면 0.15초에 1배 */
fun Modifier.pressScale(interactionSource: InteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = rememberReduceMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) Motion.PRESS_SCALE else 1f,
        animationSpec = tween(if (pressed) Motion.PRESS else Motion.RELEASE, easing = EaseOut),
        label = "pressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (pressed && reduce) 0.7f else 1f
    }
}
