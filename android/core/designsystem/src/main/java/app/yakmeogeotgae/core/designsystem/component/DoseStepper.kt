package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/**
 * 처방 시각 하나의 양 (14-components.md 6절, Z5b).
 * field 바탕 줄 안에 시각 16/700 + surface 칸 [− 수량 +], 오른쪽 지우기 x.
 */
@Composable
fun DoseStepper(
    timeText: String,
    amountText: String,
    decrementLabel: String,
    incrementLabel: String,
    removeLabel: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.field, AppShapes.field)
                .padding(start = Space.s20, top = Space.s4, bottom = Space.s4),
        horizontalArrangement = Arrangement.spacedBy(Space.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = timeText, style = AppType.button, color = colors.text, modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier.background(colors.surface, AppShapes.field),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", decrementLabel, amountText, onDecrement)
            Text(
                text = amountText,
                style = AppType.button,
                color = colors.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.defaultMinSize(minWidth = Sizes.touch).clearAndSetSemantics {},
            )
            StepButton("+", incrementLabel, amountText, onIncrement)
        }
        IconTapTarget(removeLabel, onRemove) {
            Icon(painterResource(AppIcons.x), null, tint = colors.hint, modifier = Modifier.size(Sizes.icon))
        }
    }
}

@Composable
private fun StepButton(
    symbol: String,
    label: String,
    amountText: String,
    onClick: () -> Unit,
) {
    IconTapTarget(label, onClick, stateText = amountText) {
        Text(text = symbol, style = AppType.button, color = YakTheme.colors.sub)
    }
}

/** 44×44 누를 곳 하나. 이름과 상태를 TalkBack이 읽는다. */
@Composable
internal fun IconTapTarget(
    label: String,
    onClick: () -> Unit,
    stateText: String? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(Sizes.touch)
                .pressScale(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    if (stateText != null) stateDescription = stateText
                },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DoseStepperPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            DoseStepper(
                timeText = "오전 8:00",
                amountText = "1정",
                decrementLabel = "양 줄이기",
                incrementLabel = "양 늘리기",
                removeLabel = "오전 8:00 지우기",
                onDecrement = {},
                onIncrement = {},
                onRemove = {},
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun DoseStepperLightPreview() = DoseStepperPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun DoseStepperDarkPreview() = DoseStepperPreview(darkTheme = true)
