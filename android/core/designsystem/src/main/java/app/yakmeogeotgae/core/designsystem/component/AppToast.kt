package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.appShadow
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** 토스트 오른쪽의 행동 글자. 되돌리기면 토스트가 5초 보인다. */
class AppToastAction(
    val title: String,
    val isUndo: Boolean = false,
    val handler: () -> Unit,
)

/** 토스트 하나 */
@Stable
class AppToastItem(
    val icon: Int,
    val message: String,
    val action: AppToastAction? = null,
) {
    val id: String = UUID.randomUUID().toString()

    /** 3초, 되돌리기가 있으면 5초 (10-exceptions-and-copy.md 0절) */
    val durationMillis: Long get() = if (action?.isUndo == true) Motion.UNDO_WINDOW else ComponentMotion.TOAST_DURATION
}

/**
 * 앱의 토스트 하나를 든다. 새 토스트가 오면 앞 토스트의 타이머를 취소하고 바로 바꾼다
 * (12-motion "시트·다이얼로그·토스트"). iOS `ToastCenter`와 같다.
 */
@Stable
class ToastState(
    private val scope: CoroutineScope,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {
    var current: AppToastItem? by mutableStateOf(null)
        private set
    private var timer: Job? = null

    fun show(item: AppToastItem) {
        timer?.cancel()
        current = item
        timer =
            scope.launch {
                wait(item.durationMillis)
                expire(item.id)
            }
    }

    fun dismiss() {
        timer?.cancel()
        timer = null
        current = null
    }

    /**
     * 행동 글자를 눌렀을 때: 닫고 행동을 부른다.
     * 새 토스트로 바뀌어 내려가는 중인 토스트([id]가 지금 것이 아님)의 누름은 버린다.
     */
    fun performAction(id: String) {
        val item = current
        if (item?.id != id) return
        val action = item.action
        dismiss()
        action?.handler?.invoke()
    }

    /** 그 토스트의 시간이 다 됐을 때. 이미 바뀐 토스트는 닫지 않는다. */
    internal fun expire(id: String) {
        if (current?.id == id) current = null
    }
}

@Composable
fun rememberToastState(): ToastState {
    val scope = rememberCoroutineScope()
    return remember(scope) { ToastState(scope) }
}

/** 아래 화면이 토스트를 띄울 때 쓴다. `ToastHost`가 넣는다. */
val LocalToastState = staticCompositionLocalOf<ToastState?> { null }

/**
 * 토스트를 띄울 자리 (14-components.md 7절, 12절 `ToastHost` + `ToastState`).
 * 화면 아래에서 [bottomOffset](탭 바 위 104) 위에, 좌우 16 여백으로 띄운다.
 * 아래에서 스프링으로 올라오고, 동작 줄이기면 페이드만 한다. TalkBack은 토스트를 바로 읽는다.
 */
@Composable
fun ToastHost(
    state: ToastState,
    modifier: Modifier = Modifier,
    bottomOffset: Dp = Sizes.toastAboveTabBar,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    Box(modifier = modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(LocalToastState provides state) { content() }
        AnimatedContent(
            targetState = state.current,
            contentKey = { it?.id },
            transitionSpec = {
                val entrance = AppEntrance.toast(reduceMotion)
                entrance.enter() togetherWith entrance.exit()
            },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = Space.s16, end = Space.s16, bottom = bottomOffset),
            label = "toast",
        ) { item ->
            if (item != null) {
                AppToast(item = item, onAction = { state.performAction(item.id) }, modifier = Modifier.testTag("AppToast"))
            }
        }
    }
}

/** 남은 시간 막대는 시간 표시라, 애니메이션 배율이 0이거나 달라도 타이머와 같은 속도로 줄인다(iOS와 같다, #154). */
private object RealTimeScale : MotionDurationScale {
    override val scaleFactor = 1f
}

/**
 * 토스트 한 장. toast 바탕, 모서리 16, 안쪽 14×16, 아이콘 18 + 14/700, 오른쪽 행동(accent).
 * 되돌리기가 있으면 아래 막대가 5초에 걸쳐 줄어든다.
 */
@Composable
fun AppToast(
    item: AppToastItem,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val remaining = remember(item.id) { Animatable(1f) }
    val isUndo = item.action?.isUndo == true
    if (isUndo) {
        LaunchedEffect(item.id) {
            // lint-motion: allow 남은 시간을 보이는 진행 막대라 옮기는 움직임이 아니다
            withContext(RealTimeScale) { remaining.animateTo(0f, tween(Motion.UNDO_WINDOW.toInt(), easing = LinearEasing)) }
        }
    }
    val accent = colors.accent
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .appShadow(AppShapes.button, colors)
                .clip(AppShapes.button)
                .background(colors.toast)
                .drawBehind {
                    if (isUndo) {
                        val bar = ComponentSize.toastUndoBar.toPx()
                        drawRect(accent, topLeft = Offset(0f, size.height - bar), size = Size(size.width * remaining.value, bar))
                    }
                }.semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }
                .padding(ComponentInset.toast),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(item.icon), null, tint = colors.toastText, modifier = Modifier.size(Sizes.iconButton))
        Text(text = item.message, style = AppType.toast, color = colors.toastText, modifier = Modifier.weight(1f))
        val action = item.action
        if (action != null) {
            val interactionSource = remember { MutableInteractionSource() }
            Text(
                text = action.title,
                style = AppType.toast,
                color = colors.accent,
                modifier =
                    Modifier
                        .pressScale(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onAction),
            )
        }
    }
}

@Composable
private fun AppToastPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s10),
        ) {
            AppToast(AppToastItem(AppIcons.copy, "초대 코드를 복사했어요"), onAction = {})
            AppToast(
                AppToastItem(AppIcons.check, "콩이 심장약을 먹였어요. 가족에게 알렸어요", AppToastAction("되돌리기", isUndo = true) {}),
                onAction = {},
            )
            Box(Modifier.height(Space.s4))
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppToastLightPreview() = AppToastPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppToastDarkPreview() = AppToastPreview(darkTheme = true)
