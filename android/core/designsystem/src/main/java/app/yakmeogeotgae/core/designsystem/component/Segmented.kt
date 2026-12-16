package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic

/** 세그먼트 칸 하나의 값 */
@Immutable
data class SegmentedItem<T>(
    val id: T,
    val title: String,
)

/**
 * 세그먼트 (14-components.md 5절). Material `SegmentedButton` 대신 직접 그린다.
 * soft 바탕, 모서리 14, 안쪽 4. 고른 칸은 surface + 옅은 그림자, 13.5.
 * [items]는 바뀌지 않는 목록을 넘긴다.
 */
@Composable
fun <T> Segmented(
    items: List<SegmentedItem<T>>,
    selection: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = YakTheme.colors
    val haptic = rememberHaptic()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.soft, AppShapes.field)
                .padding(ComponentSize.segmentedInset)
                .selectableGroup(),
    ) {
        items.forEach { item ->
            val isSelected = item.id == selection
            // 칸의 누름 상태를 위치가 아니라 칸의 id로 기억한다.
            val interactionSource = key(item.id) { remember { MutableInteractionSource() } }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = Sizes.touch - ComponentSize.segmentedInset * 2)
                        .pressScale(interactionSource)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .shadow(
                                        ComponentSize.softShadow,
                                        AppShapes.doseButton,
                                        ambientColor = colors.shadow,
                                        spotColor = colors.shadow,
                                    ).background(colors.surface, AppShapes.doseButton)
                            } else {
                                Modifier
                            },
                        ).selectable(
                            selected = isSelected,
                            enabled = enabled,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) haptic(Haptic.Selection)
                                onSelect(item.id)
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.title,
                    style = AppType.banner,
                    color = if (isSelected) colors.text else colors.sub,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private val previewItems =
    listOf(SegmentedItem(0, "매일"), SegmentedItem(1, "요일마다"), SegmentedItem(2, "며칠마다"))

@Composable
private fun SegmentedPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var selection by remember { mutableIntStateOf(0) }
        Box(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            Segmented(items = previewItems, selection = selection, onSelect = { selection = it })
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun SegmentedLightPreview() = SegmentedPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun SegmentedDarkPreview() = SegmentedPreview(darkTheme = true)
