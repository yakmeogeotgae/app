package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.EffectImages
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** 발도장 하나: 버튼의 앞쪽(왼쪽)인지와 찍히기 전 기다리는 시간(ms) */
@Immutable
data class Paw(
    val isStart: Boolean,
    val delayMillis: Int,
)

/** 발도장을 몇 개, 언제 찍을지 정한다 (12-motion 3절 M3b). 동작 줄이기면 찍지 않는다. */
object PawBurstPlan {
    fun paws(reduceMotion: Boolean): List<Paw> =
        if (reduceMotion) {
            emptyList()
        } else {
            listOf(Paw(isStart = true, delayMillis = 0), Paw(isStart = false, delayMillis = ComponentMotion.PAW_STAGGER))
        }
}

/**
 * 발도장 효과 (12-motion-and-interactions.md 3절 M3b). 먹였어요 완료 효과에만 쓴다.
 * 버튼과 같은 `Box` 안에 넣는다. [trigger]가 바뀔 때마다 버튼 양옆에 발도장 두 개가
 * 0.1초 차이로 찍히고 0.6초에 사라진다. 동작 줄이기가 켜져 있으면 그리지 않는다. 장식이라 읽지 않는다.
 */
@Composable
fun BoxScope.PawBurst(trigger: Int) {
    val paws = PawBurstPlan.paws(rememberReduceMotion())
    // 처음 그릴 때의 trigger는 찍지 않는다. 한 번이라도 튼 뒤에만 발도장을 조합한다.
    val initialTrigger = remember { trigger }
    if (trigger == initialTrigger) return
    // 발도장 그림은 contentDescription이 없어 TalkBack이 읽지 않는다.
    Box(modifier = Modifier.matchParentSize()) {
        paws.forEach { paw -> PawStamp(trigger = trigger, paw = paw) }
    }
}

@Composable
private fun BoxScope.PawStamp(
    trigger: Int,
    paw: Paw,
) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(ComponentMotion.PAW_START_SCALE) }
    LaunchedEffect(trigger) {
        alpha.snapTo(0f)
        scale.snapTo(ComponentMotion.PAW_START_SCALE)
        delay(paw.delayMillis.toLong())
        coroutineScope {
            listOf(
                async { scale.animateTo(1f, Motion.bouncySpec()) },
                async {
                    alpha.animateTo(1f, tween(Motion.PRESS, easing = LinearEasing))
                    alpha.animateTo(0f, tween(ComponentMotion.PAW_FADE, easing = LinearEasing))
                },
            ).awaitAll()
        }
    }
    val sideOffset = ComponentSize.pawSize
    Image(
        painter = painterResource(EffectImages.paw),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier =
            Modifier
                .testTag("PawBurstPaw")
                .align(if (paw.isStart) Alignment.CenterStart else Alignment.CenterEnd)
                .offset { IntOffset(if (paw.isStart) -sideOffset.roundToPx() else sideOffset.roundToPx(), 0) }
                .size(ComponentSize.pawSize)
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
    )
}

@Composable
private fun PawBurstPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var count by remember { mutableIntStateOf(0) }
        Box(Modifier.background(YakTheme.colors.page).padding(Space.s28 * 2)) {
            Box {
                AppButton("먹였어요", onClick = { count++ }, size = ButtonSize.Small, width = ButtonWidth.Hug)
                PawBurst(trigger = count)
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun PawBurstLightPreview() = PawBurstPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun PawBurstDarkPreview() = PawBurstPreview(darkTheme = true)
