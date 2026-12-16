package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic

/** 칩의 햅틱 규칙. iOS `ChoiceChipRules`와 같다. */
internal object ChoiceChipRules {
    /** 다른 칩으로 바꾸면 selection 햅틱 (12-motion 1절 "피커·칩 바꾸기"). 켜진 칩을 다시 누르면 울리지 않는다. */
    fun playsHaptic(isSelected: Boolean): Boolean = !isSelected
}

/**
 * 고르는 칩 (14-components.md 5절). Material `FilterChip` 대신 직접 그린다.
 * 꺼짐 soft/text, 켜짐 tint/accent + accent 1.5 테두리. 누를 곳은 44 높이다.
 */
@Composable
fun ChoiceChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    petIcon: PetIcon? = null,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Box(
        modifier =
            modifier
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .selectable(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                    onClick = {
                        if (ChoiceChipRules.playsHaptic(isSelected)) haptic(Haptic.Selection)
                        onClick()
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .background(if (isSelected) colors.tint else colors.soft, AppShapes.chip)
                    .then(if (isSelected) Modifier.border(Strokes.outline, colors.accent, AppShapes.chip) else Modifier)
                    .padding(ComponentInset.chip),
            horizontalArrangement = Arrangement.spacedBy(Space.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (petIcon != null) PetAvatar(petIcon, size = ComponentSize.chipAvatar)
            Text(text = text, style = AppType.banner, color = if (isSelected) colors.accent else colors.text)
        }
    }
}

@Composable
private fun ChoiceChipPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var selected by remember { mutableIntStateOf(0) }
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            listOf("병원에서 쉬래요", "토해서 못 먹였어요", "약이 떨어졌어요").forEachIndexed { index, title ->
                ChoiceChip(title, isSelected = selected == index, onClick = { selected = index })
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun ChoiceChipLightPreview() = ChoiceChipPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun ChoiceChipDarkPreview() = ChoiceChipPreview(darkTheme = true)
