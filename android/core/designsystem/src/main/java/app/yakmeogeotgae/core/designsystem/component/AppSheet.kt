package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.max
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.appShadow
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 끌어서 닫을지 정한다 (12-motion M5). iOS `SheetDrag`와 같다. */
object SheetDrag {
    /** 닫히는 끌기 비율 (높이의 30%) */
    const val DISMISS_RATIO = 0.3f

    /** 닫히는 튕김 속도 (dp/s, 시안의 px/s) */
    const val DISMISS_VELOCITY = 700f

    fun shouldDismiss(
        translation: Float,
        velocity: Float,
        height: Float,
    ): Boolean {
        if (height <= 0f) return false
        return translation > height * DISMISS_RATIO || velocity > DISMISS_VELOCITY
    }
}

/**
 * 바텀시트 (14-components.md 7절, 12-motion M5). `ModalBottomSheet`은 끌어 닫기 기준이 M5와 달라 직접 그린다.
 * 화면 너비를 채워 아래에 붙고, sheet 바탕, 위 모서리 28, 손잡이 40×5 line, 안쪽 14·20·34.
 * 0.35초 스프링으로 올라오고, 끌어서 높이의 30% 또는 속도 700 넘게 내리면 0.2초 easeIn으로 닫힌다.
 * 바깥을 누르거나 시스템 뒤로 가기를 하면 닫힌다. 동작 줄이기가 켜지면 0.15초 페이드로 열고 닫는다.
 */
@Composable
fun AppSheet(
    isPresented: Boolean,
    onDismiss: () -> Unit,
    handleSpacing: Dp = Space.s20,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = isPresented
    if (!visible.currentState && !visible.targetState) return
    val dismiss by rememberUpdatedState(onDismiss)
    val entrance = AppEntrance.sheet(reduceMotion)
    OverlayWindow(onBack = { dismiss() }) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(Motion.resolve(tween(Motion.FAST), reduceMotion)),
            exit = fadeOut(Motion.resolve(tween(Motion.FAST), reduceMotion)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(YakTheme.colors.overlay)
                    .clickable(interactionSource = null, indication = null) { dismiss() }
                    .testTag("AppSheetScrim")
                    .clearAndSetSemantics {},
            )
        }
        AnimatedVisibility(
            visibleState = visible,
            enter = entrance.enter(),
            exit = entrance.exit(),
            modifier = Modifier.align(Alignment.BottomCenter).statusBarsPadding(),
        ) {
            SheetPanel(onDismiss = { dismiss() }, handleSpacing = handleSpacing, content = content)
        }
    }
}

@Composable
private fun SheetPanel(
    onDismiss: () -> Unit,
    handleSpacing: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = YakTheme.colors
    val density = LocalDensity.current
    val haptic = rememberHaptic()
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var height by remember { mutableIntStateOf(0) }
    var isPast by remember { mutableStateOf(false) }
    // 닫힘 임계점을 넘을 때와 돌아올 때 selection 햅틱(M5, iOS sensoryFeedback과 같다)
    LaunchedEffect(Unit) { snapshotFlow { isPast }.drop(1).collect { haptic(Haptic.Selection) } }
    val dragState =
        rememberDraggableState { delta ->
            val next = (offset.value + delta).coerceAtLeast(0f)
            isPast = SheetDrag.shouldDismiss(next, 0f, height.toFloat())
            scope.launch { offset.snapTo(next) }
        }
    // 키보드가 올라오면 내비게이션 바 대신 키보드 위에 붙는다(건너뛰기 사유 입력).
    val navigationBar =
        WindowInsets.navigationBars
            .union(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
    val sheetInset = ComponentInset.sheet
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .onSizeChanged { height = it.height }
                .offset { IntOffset(0, offset.value.roundToInt()) }
                .appShadow(AppShapes.sheet, colors)
                .background(colors.sheet, AppShapes.sheet)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        val dpPerSecond = with(density) { velocity.toDp().value }
                        if (SheetDrag.shouldDismiss(offset.value, dpPerSecond, height.toFloat())) {
                            // 닫힐 때는 isPast를 그대로 둬 햅틱이 한 번 더 울리지 않게 한다(iOS와 같다).
                            onDismiss()
                        } else {
                            isPast = false
                            // 동작 줄이기면 옮겨 가지 않고 바로 제자리다
                            if (reduceMotion) offset.snapTo(0f) else offset.animateTo(0f, Motion.springSpec())
                        }
                    },
                ).semantics(mergeDescendants = false) {
                    dismiss {
                        onDismiss()
                        true
                    }
                }.testTag("AppSheet")
                // 아래 34는 제스처 막대 자리를 포함한다. 세 버튼 내비게이션 바처럼 더 높으면 그 위에 8을 둔다.
                .padding(sheetInset.withBottom(max(sheetInset.calculateBottomPadding(), navigationBar + Space.s8))),
    ) {
        Box(
            Modifier
                .padding(bottom = handleSpacing)
                .size(Sizes.sheetHandle)
                .background(colors.line, CircleShape)
                .align(Alignment.CenterHorizontally)
                .clearAndSetSemantics {},
        )
        content()
    }
}

private fun PaddingValues.withBottom(bottom: Dp): PaddingValues =
    PaddingValues(
        start = calculateLeftPadding(LayoutDirection.Ltr),
        top = calculateTopPadding(),
        end = calculateRightPadding(LayoutDirection.Ltr),
        bottom = bottom,
    )

@Composable
private fun AppSheetPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.fillMaxSize().background(YakTheme.colors.page)) {
            AppSheet(isPresented = true, onDismiss = {}) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s12)) {
                    Text("이번 약을 건너뛸까요?", style = AppType.sheetTitle, color = YakTheme.colors.text)
                    AppButton("건너뛰기", onClick = {}, kind = ButtonKind.Dark)
                }
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppSheetLightPreview() = AppSheetPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppSheetDarkPreview() = AppSheetPreview(darkTheme = true)
