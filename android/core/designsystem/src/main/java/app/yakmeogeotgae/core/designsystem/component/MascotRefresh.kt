@file:OptIn(ExperimentalMaterial3Api::class)

package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.R
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

/** 당겨서 새로고침 표시의 상태(12-motion M10) */
enum class MascotRefreshState {
    IDLE,
    LOADING,
    DONE,
    ;

    companion object {
        /** 불러오기가 끝난 뒤의 상태. 실패하면 문구 없이 돌아간다 */
        fun finished(success: Boolean): MascotRefreshState = if (success) DONE else IDLE
    }
}

/**
 * 당겨서 새로고침(12-motion M10). [content]의 세로 스크롤을 넘겨 당기면 [onRefresh]를 부른다.
 * 불러오는 동안 마스코트가 ±8° 흔들리고, `DONE`이면 `방금 새로 불러왔어요`를 보인다. 그동안 목록은 내려가 있다.
 * 임계점을 넘으면 light 햅틱이 한 번 울린다.
 */
@Composable
fun MascotRefresh(
    state: MascotRefreshState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pull = rememberPullToRefreshState()
    ThresholdHaptic(pull, state)
    Box(
        modifier.pullToRefresh(
            isRefreshing = state != MascotRefreshState.IDLE,
            state = pull,
            threshold = ComponentSize.refreshGap,
            onRefresh = onRefresh,
        ),
    ) {
        RefreshIndicator(state, pull, Modifier.align(Alignment.TopCenter))
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = pull.distanceFraction.coerceIn(0f, 1f) * ComponentSize.refreshGap.toPx()
            },
        ) { content() }
    }
}

@Composable
private fun ThresholdHaptic(
    pull: PullToRefreshState,
    state: MascotRefreshState,
) {
    val haptic by rememberUpdatedState(rememberHaptic())
    val isIdle by rememberUpdatedState(state == MascotRefreshState.IDLE)
    LaunchedEffect(pull) {
        snapshotFlow { pull.distanceFraction >= 1f }
            .distinctUntilChanged()
            .drop(1)
            .collect { passed -> if (passed && isIdle) haptic(Haptic.Light) }
    }
}

@Composable
private fun RefreshIndicator(
    state: MascotRefreshState,
    pull: PullToRefreshState,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val isShown by remember(pull) { derivedStateOf { pull.distanceFraction > 0f } }
    if (state == MascotRefreshState.IDLE && !isShown) return
    Box(modifier.fillMaxWidth().height(ComponentSize.refreshGap), contentAlignment = Alignment.Center) {
        Crossfade(
            targetState = state == MascotRefreshState.DONE,
            animationSpec = Motion.resolve(Motion.enter(Motion.FAST), reduceMotion),
            label = "refresh",
        ) { isDone ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (isDone) {
                    Text(
                        text = stringResource(R.string.refresh_done),
                        style = AppType.waitNote,
                        color = YakTheme.colors.hint,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("RefreshDone"),
                    )
                } else {
                    SwayingMascot(sways = state == MascotRefreshState.LOADING && !reduceMotion)
                }
            }
        }
    }
}

@Composable
private fun SwayingMascot(sways: Boolean) {
    val angle =
        if (sways) {
            rememberInfiniteTransition(label = "sway").animateFloat(
                initialValue = -ComponentMotion.REFRESH_SWAY,
                targetValue = ComponentMotion.REFRESH_SWAY,
                animationSpec = infiniteRepeatable(tween(Motion.NORMAL), RepeatMode.Reverse),
                label = "swayAngle",
            )
        } else {
            null
        }
    Mascot(
        mood = MascotMood.Happy,
        size = ComponentSize.refreshMascot,
        sticker = true,
        shadow = false,
        modifier = Modifier.graphicsLayer { rotationZ = angle?.value ?: 0f }.testTag("RefreshMascot"),
    )
}

@Composable
private fun MascotRefreshPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        MascotRefresh(MascotRefreshState.DONE, {}, Modifier.background(YakTheme.colors.page)) {
            Text("콩이", Modifier.padding(top = Space.s28 * 2, start = Space.screen), color = YakTheme.colors.text)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun MascotRefreshLightPreview() = MascotRefreshPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun MascotRefreshDarkPreview() = MascotRefreshPreview(darkTheme = true)
