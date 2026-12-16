package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 그날 마지막 약의 완료 효과 (12-motion-and-interactions.md 3절 M3c). 먹였어요 완료 효과에만 쓴다.
 * 배지와 같은 `Box` 안에 넣는다. [trigger]가 바뀔 때마다 cheer 마스코트가 배지 위로 통통 튀어나와 웃고 내려가며
 * 사라진다(0.6초). 동작 줄이기가 켜져 있으면 그리지 않는다. 장식이라 읽지 않는다. iOS `DoneMascotPop`과 같다.
 */
@Composable
fun DoneMascotPop(
    trigger: Int,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val initialTrigger = remember { trigger }
    if (reduceMotion || trigger == initialTrigger) return
    val rise = remember { Animatable(0f) }
    val scale = remember { Animatable(ComponentMotion.PAW_START_SCALE) }
    val alpha = remember { Animatable(0f) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(trigger) {
        playing = true
        rise.snapTo(0f)
        scale.snapTo(ComponentMotion.PAW_START_SCALE)
        alpha.snapTo(0f)
        val half = ComponentMotion.DONE_POP / 2
        // 스프링이 가라앉기를 기다리면 0.6초를 넘는다. 절반에서 끊고 내려간다.
        withTimeoutOrNull(half.toLong()) {
            launch { alpha.animateTo(1f, tween(Motion.PRESS, easing = LinearEasing)) }
            launch { scale.animateTo(1f, Motion.bouncySpec()) }
            launch { rise.animateTo(1f, tween(half, easing = Motion.Enter)) }
        }
        coroutineScope {
            launch { alpha.animateTo(0f, tween(half, easing = LinearEasing)) }
            launch { scale.animateTo(ComponentMotion.PAW_START_SCALE, tween(half, easing = Motion.Exit)) }
            launch { rise.animateTo(0f, tween(half, easing = Motion.Exit)) }
        }
        playing = false
    }
    if (!playing) return
    Mascot(
        MascotMood.Cheer,
        size = Sizes.mascotEmpty,
        shadow = false,
        modifier =
            modifier
                // 줄의 높이를 늘리지 않고 배지 위에 겹쳐 그린다.
                .wrapContentSize(unbounded = true)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleX = scale.value
                    scaleY = scale.value
                    translationY = -rise.value * Sizes.mascotEmpty.toPx()
                    this.alpha = alpha.value
                }.clearAndSetSemantics {},
    )
}

@Composable
private fun DoneMascotPopPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.background(YakTheme.colors.page).padding(Space.s28 * 4), contentAlignment = Alignment.TopCenter) {
            StatusBadge("먹임", StatusBadgeKind.Done)
            DoneMascotPop(trigger = 0)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun DoneMascotPopLightPreview() = DoneMascotPopPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun DoneMascotPopDarkPreview() = DoneMascotPopPreview(darkTheme = true)
