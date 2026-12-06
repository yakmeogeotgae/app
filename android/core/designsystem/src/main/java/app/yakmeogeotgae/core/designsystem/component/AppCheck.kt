package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic

private val checkShape = RoundedCornerShape(Space.s6)

/** 체크 (14-components.md 6절). 22, 켜짐 accent 채움 + 흰 체크, 꺼짐 line 2 테두리. */
@Composable
fun AppCheck(
    title: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    ChoiceLabel(
        title = title,
        modifier =
            modifier
                .pressScale(interactionSource)
                .toggleable(
                    value = isOn,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Checkbox,
                    onValueChange = {
                        haptic(Haptic.Selection)
                        onChange(it)
                    },
                ),
    ) {
        Box(
            modifier =
                Modifier
                    .size(Sizes.check)
                    .then(
                        if (isOn) {
                            Modifier.background(colors.accent, checkShape)
                        } else {
                            Modifier.border(Strokes.checkOff, colors.line, checkShape)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (isOn) {
                Icon(painterResource(AppIcons.check), null, tint = colors.onAccent, modifier = Modifier.size(ComponentSize.fieldErrorIcon))
            }
        }
    }
}

/** 라디오 (14-components.md 6절). 22, 켜짐 accent 링 + 가운데 점, 꺼짐 line 2 테두리. */
@Composable
fun AppRadio(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    ChoiceLabel(
        title = title,
        modifier =
            modifier
                .pressScale(interactionSource)
                .selectable(
                    selected = isSelected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                    onClick = onClick,
                ),
    ) {
        Box(
            modifier = Modifier.size(Sizes.check).border(Strokes.checkOff, if (isSelected) colors.accent else colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Box(Modifier.matchParentSize().padding(Space.s6).background(colors.accent, CircleShape))
            }
        }
    }
}

@Composable
private fun ChoiceLabel(
    title: String,
    modifier: Modifier,
    mark: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = Sizes.touch),
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        mark()
        Text(text = title, style = AppType.bodyStrong, color = YakTheme.colors.text, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AppCheckPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var agreed by remember { mutableStateOf(true) }
        var choice by remember { mutableIntStateOf(0) }
        Column(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            AppCheck("위 내용을 확인했어요", agreed, { agreed = it })
            AppRadio("강아지", choice == 0, { choice = 0 })
            AppRadio("고양이", choice == 1, { choice = 1 })
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppCheckLightPreview() = AppCheckPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppCheckDarkPreview() = AppCheckPreview(darkTheme = true)
