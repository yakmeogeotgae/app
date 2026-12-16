package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.appShadow
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import kotlinx.coroutines.delay
import java.util.UUID

/** 다이얼로그 위의 아이콘 (Z1): 회원 아이콘, 반려동물 아이콘, soft 칸 안의 아이콘 */
@Immutable
sealed interface AppDialogIcon {
    data class Member(
        val icon: MemberIcon,
    ) : AppDialogIcon

    data class Pet(
        val icon: PetIcon,
    ) : AppDialogIcon

    data class Symbol(
        val icon: Int,
    ) : AppDialogIcon

    /** tint 칸의 accent 아이콘(Z6d 강제 업데이트) */
    data class AccentSymbol(
        @DrawableRes val icon: Int,
    ) : AppDialogIcon
}

/** 다이얼로그 버튼 하나 */
@Immutable
class AppDialogButton(
    val title: String,
    val kind: ButtonKind,
    val action: () -> Unit = {},
)

/** 다이얼로그 버튼은 두 개까지다. 둘이면 같은 너비이고 왼쪽이 그만두기다(10-exceptions-and-copy.md 0절). */
@Immutable
sealed interface AppDialogActions {
    data class Single(
        val button: AppDialogButton,
    ) : AppDialogActions

    data class Pair(
        val cancel: AppDialogButton,
        val confirm: AppDialogButton,
    ) : AppDialogActions
}

/**
 * 다이얼로그에 그릴 값. 버튼의 행동 안에서 다이얼로그를 다시 띄울 때는 새로 만든다.
 * 같은 객체를 그 자리에서 다시 넘기면 이미 누른 다이얼로그로 보고 버튼을 받지 않는다.
 */
@Immutable
class AppDialogContent(
    val title: String,
    val message: String,
    val actions: AppDialogActions,
    val icon: AppDialogIcon? = null,
    /** M4: 등장 뒤에 좌우로 흔들고 warning 햅틱을 한 번 울린다(409 동시 기록) */
    val shakes: Boolean = false,
    /** 버튼 54, 회원 아이콘 44(App-6 동시 기록) */
    val isProminent: Boolean = false,
) {
    val id: String = UUID.randomUUID().toString()
}

/**
 * 다이얼로그 (14-components.md 7절). 시스템 `AlertDialog` 대신 직접 그린 카드를 overlay 위에 띄운다.
 * 0.2초에 0.95→1배와 페이드로 나타나고, 0.15초 페이드로 닫힌다.
 * 바깥 누름과 시스템 뒤로 가기에는 닫히지 않는다(남에게 알림이 가는 확인이라서).
 * 버튼을 누르면 [onDismiss]로 닫고 그 버튼의 행동을 부른다.
 */
@Composable
fun AppDialog(
    content: AppDialogContent?,
    onDismiss: () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = content != null
    // 닫히는 동안에도 마지막 내용을 그린다. 상태가 아닌 보관함이라 조합 중에 써도 다시 그리지 않는다.
    val holder = remember { DialogHolder() }
    // 닫혀 있다가 새로 열리면(같은 내용을 다시 띄워도) 버튼을 다시 받는다.
    if (content != null && holder.requested == null) holder.handledId = null
    holder.requested = content
    if (content != null) holder.shown = content
    val dialog = holder.shown
    if (dialog == null || (!visible.currentState && !visible.targetState)) return
    val entrance = AppEntrance.dialog(reduceMotion)
    OverlayWindow(onBack = null) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(Motion.resolve(Motion.enter(Motion.FAST), reduceMotion)),
            exit = fadeOut(tween(Motion.REDUCED_FADE)),
        ) {
            // 바깥을 눌러도 닫히지 않는다. 누름을 덮개에서 받아 버린다.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(YakTheme.colors.overlay)
                    .clickable(interactionSource = null, indication = null) {}
                    .testTag("AppDialogScrim")
                    .clearAndSetSemantics {},
            )
        }
        AnimatedVisibility(
            visibleState = visible,
            enter = entrance.enter(),
            exit = entrance.exit(),
            modifier = Modifier.align(Alignment.Center).padding(horizontal = Space.s28),
        ) {
            val shake = remember { Animatable(0f) }
            val haptic = rememberHaptic()
            LaunchedEffect(dialog.id) {
                if (!dialog.shakes) return@LaunchedEffect
                delay(Motion.FAST.toLong())
                haptic(Haptic.Warning)
                if (!reduceMotion) shake.animateTo(0f, Motion.shake)
            }
            AppDialogCard(
                content = dialog,
                onButton = { button ->
                    // 닫히는 중(0.15초)에 다시 눌러도 행동은 한 번만 부른다.
                    if (holder.handledId != dialog.id) {
                        holder.handledId = dialog.id
                        onDismiss()
                        button.action()
                    }
                },
                modifier =
                    Modifier
                        .graphicsLayer { translationX = shake.value.dp.toPx() }
                        .testTag("AppDialog")
                        .semantics { paneTitle = dialog.title },
            )
        }
    }
}

/** 닫히는 동안 그릴 마지막 내용과, 버튼을 이미 누른 다이얼로그 */
private class DialogHolder {
    var requested: AppDialogContent? = null
    var shown: AppDialogContent? = null
    var handledId: String? = null
}

/**
 * 다이얼로그 카드. 좌우 28 여백 안, 모서리 24, 안쪽 24·20·18.
 * 아이콘(선택) · 제목 19/800 · 본문 14.5 sub · 버튼.
 */
@Composable
fun AppDialogCard(
    content: AppDialogContent,
    onButton: (AppDialogButton) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .appShadow(AppShapes.dialog, colors)
                .background(colors.sheet, AppShapes.dialog)
                .padding(ComponentInset.dialog),
        verticalArrangement = Arrangement.spacedBy(Space.s8),
    ) {
        content.icon?.let { DialogIcon(it, content.isProminent, Modifier.padding(bottom = Space.s8)) }
        Text(text = content.title, style = AppType.sheetTitle, color = colors.text, modifier = Modifier.semantics { heading() })
        Text(text = content.message, style = AppType.dialogBody, color = colors.sub)
        Box(Modifier.padding(top = Space.s12)) {
            when (val actions = content.actions) {
                is AppDialogActions.Single ->
                    AppButton(
                        actions.button.title,
                        { onButton(actions.button) },
                        kind = actions.button.kind,
                        size = if (content.isProminent) ButtonSize.Large else ButtonSize.Small,
                    )
                is AppDialogActions.Pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
                        AppButton(
                            actions.cancel.title,
                            { onButton(actions.cancel) },
                            kind = actions.cancel.kind,
                            size = ButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            actions.confirm.title,
                            { onButton(actions.confirm) },
                            kind = actions.confirm.kind,
                            size = ButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                    }
            }
        }
    }
}

@Composable
private fun DialogIcon(
    icon: AppDialogIcon,
    isProminent: Boolean,
    modifier: Modifier,
) {
    val colors = YakTheme.colors
    Box(modifier.clearAndSetSemantics {}) {
        when (icon) {
            is AppDialogIcon.Member ->
                MemberAvatar(icon.icon, if (isProminent) ComponentSize.dialogProminentIcon else ComponentSize.dialogIcon)
            is AppDialogIcon.Pet -> PetAvatar(icon.icon, size = ComponentSize.dialogIcon)
            is AppDialogIcon.Symbol -> SymbolBox(icon.icon, colors.sub, colors.soft)
            is AppDialogIcon.AccentSymbol -> SymbolBox(icon.icon, colors.accent, colors.tint)
        }
    }
}

@Composable
private fun SymbolBox(
    @DrawableRes icon: Int,
    color: Color,
    background: Color,
) {
    Box(
        modifier = Modifier.size(ComponentSize.dialogSymbolBox).background(background, AppShapes.field),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(Sizes.icon))
    }
}

@Composable
private fun AppDialogPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.fillMaxSize().background(YakTheme.colors.page).padding(Space.s28), contentAlignment = Alignment.Center) {
            AppDialogCard(
                content =
                    AppDialogContent(
                        title = "기록할 수 있는 시간이 지났어요",
                        message = "어제 약은 밤 12시까지만 기록할 수 있어요. 화면을 새로 불러올게요.",
                        actions = AppDialogActions.Single(AppDialogButton("확인", ButtonKind.Primary)),
                        icon = AppDialogIcon.Symbol(AppIcons.clock),
                    ),
                onButton = {},
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppDialogLightPreview() = AppDialogPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppDialogDarkPreview() = AppDialogPreview(darkTheme = true)
