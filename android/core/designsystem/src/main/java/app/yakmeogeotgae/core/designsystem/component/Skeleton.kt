package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.delay

private const val SKELETON_ROWS = 4

/**
 * 처음 불러오기의 뼈대(12-motion M11). 0.3초 안에 오면 아무것도 보이지 않는다.
 * 넘으면 soft 면이 1.2초 주기로 옅어졌다 짙어진다. 동작 줄이기면 멈춘 뼈대다.
 */
@Composable
fun SkeletonList(modifier: Modifier = Modifier) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(Motion.SKELETON_DELAY)
        isVisible = true
    }
    Box(modifier.fillMaxSize().clearAndSetSemantics {}) {
        if (isVisible) SkeletonRows()
    }
}

@Composable
private fun SkeletonRows() {
    val pulse: State<Float>? =
        if (rememberReduceMotion()) {
            null
        } else {
            rememberInfiniteTransition(label = "skeleton").animateFloat(
                initialValue = 1f,
                targetValue = ComponentMotion.SKELETON_DIM,
                animationSpec =
                    infiniteRepeatable(tween(ComponentMotion.SKELETON_PULSE / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "skeletonAlpha",
            )
        }
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = pulse?.value ?: 1f }
            .padding(start = Space.screen, end = Space.screen, top = Space.s8)
            .testTag("Skeleton"),
    ) {
        Bar(ComponentSize.skeletonSubtitle, Modifier.padding(vertical = Space.s10))
        repeat(SKELETON_ROWS) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Space.rowVertical),
                horizontalArrangement = Arrangement.spacedBy(Space.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(ComponentSize.skeletonAvatar).background(YakTheme.colors.soft, CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(Space.s6)) {
                    Bar(ComponentSize.skeletonTitle)
                    Bar(ComponentSize.skeletonSubtitle)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(ComponentSize.skeletonButton).background(YakTheme.colors.soft, AppShapes.doseButton))
            }
        }
    }
}

@Composable
private fun Bar(
    size: DpSize,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(size).background(YakTheme.colors.soft, CircleShape))
}

@Composable
private fun SkeletonPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.background(YakTheme.colors.page)) { SkeletonRows() }
    }
}

@Preview(name = "화이트")
@Composable
private fun SkeletonLightPreview() = SkeletonPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun SkeletonDarkPreview() = SkeletonPreview(darkTheme = true)
