package app.yakmeogeotgae.feature.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.util.lerp
import androidx.hilt.navigation.compose.hiltViewModel
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.Mascot
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.launch

private const val DOT_COUNT = 3

/** H1-Splash. 로그인 상태를 확인하는 동안 보인다. 확인이 끝나면 바로 넘어간다(M13-Splash). 확인은 뷰모델이 만들어질 때 시작한다. */
@Composable
fun SplashScreen(
    // 뷰모델은 만들어지면 확인한다. 오류 상태는 #37의 전체 화면 오류가 쓴다. 그때까지 스플래시에 머문다.
    @Suppress("UNUSED_PARAMETER") viewModel: SplashViewModel = hiltViewModel(),
) {
    SplashContent()
}

/** 마스코트 팝 0.6 → 1.05 → 1배 0.5초, 이름과 소개 0.3초 페이드업(M13). 동작 줄이기면 정지 화면이다. */
@Composable
fun SplashContent(modifier: Modifier = Modifier) {
    val colors = YakTheme.colors
    val reduceMotion = rememberReduceMotion()
    val pop = remember { Animatable(if (reduceMotion) 1f else StartLayout.POP_FROM) }
    val appear = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        launch { appear.animateTo(1f, Motion.enter(Motion.NORMAL)) }
        pop.animateTo(StartLayout.POP_OVER, tween(StartLayout.POP_RISE, easing = Motion.Enter))
        pop.animateTo(1f, tween(StartLayout.POP_SETTLE, easing = Motion.Enter))
    }
    Box(modifier.fillMaxSize().testTag("SplashScreen")) {
        IntroBackground(hillHeight = StartLayout.splashHillTop)
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Space.screen),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Mascot(
                mood = MascotMood.Happy,
                size = StartLayout.splashMascot,
                sticker = true,
                modifier =
                    Modifier
                        .padding(bottom = StartLayout.mascotToTitle)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }.testTag("SplashMascot"),
            )
            val fadeUp = StartLayout.fadeUpOffset
            Column(
                modifier =
                    Modifier
                        .graphicsLayer {
                            alpha = appear.value
                            translationY = (1f - appear.value) * fadeUp.toPx()
                        }.semantics(mergeDescendants = true) {}
                        .testTag("SplashIntro"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s8),
            ) {
                Text(
                    stringResource(R.string.app_name),
                    style = StartFont.splashBrand,
                    color = colors.onAccent,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.splash_intro),
                    style = AppType.bodyStrong,
                    color = colors.onAccent,
                    textAlign = TextAlign.Center,
                )
            }
            SplashDots(Modifier.padding(top = Space.s28))
        }
    }
}

/** [phase](0~3)에서 [index]번째 점의 불투명도. 켜진 점이 0.3초에 걸쳐 다음 점으로 옮겨 간다(iOS easeInOut). */
internal fun splashDotAlpha(
    index: Int,
    phase: Float,
): Float {
    val from = phase.toInt()

    fun alphaWhenLit(lit: Int) = if (lit % DOT_COUNT == index) 1f else ComponentMotion.SPLASH_DOT_DIM
    return lerp(alphaWhenLit(from), alphaWhenLit(from + 1), EaseInOut.transform(phase - from))
}

/** 로그인 확인을 기다리는 점 세 개(M13). 차례로 짙어지고, 동작 줄이기면 멈춘다. */
@Composable
private fun SplashDots(modifier: Modifier = Modifier) {
    val color = YakTheme.colors.onAccent
    val lit: State<Float>? =
        if (rememberReduceMotion()) {
            null
        } else {
            rememberInfiniteTransition(label = "splashDots").animateFloat(
                initialValue = 0f,
                targetValue = DOT_COUNT.toFloat(),
                animationSpec = infiniteRepeatable(tween(ComponentMotion.SPLASH_DOT_PERIOD, easing = LinearEasing)),
                label = "litDot",
            )
        }
    Row(modifier.testTag("SplashDots"), horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
        repeat(DOT_COUNT) { index ->
            Box(
                Modifier
                    .size(ComponentSize.splashDot)
                    .graphicsLayer {
                        alpha = lit?.let { splashDotAlpha(index, it.value) } ?: 1f
                    }.background(color, CircleShape),
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun SplashLightPreview() {
    YakTheme(darkTheme = false) { SplashContent() }
}

@Preview(name = "다크")
@Composable
private fun SplashDarkPreview() {
    YakTheme(darkTheme = true) { SplashContent() }
}
