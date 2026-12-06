package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.max
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/** 하단 탭 하나의 값. 부품은 이름과 아이콘만 받는다. */
@Immutable
data class AppTabBarItem<T>(
    val id: T,
    val title: String,
    @param:DrawableRes val icon: Int,
)

/**
 * 하단 탭 바 (14-components.md 8절). Material NavigationBar 대신 직접 그린다.
 * 탭을 바꿀 때 애니메이션은 없다(12-motion-and-interactions.md "탭 바꾸기").
 * 내비게이션 바 자리까지 덮는다. 아래 여백은 `max(내비게이션 바 높이, Space.s4)`다. iOS와 달리 Space.s8을 빼지 않는다.
 * Android 제스처 막대(24dp)는 iOS 홈 인디케이터 자리(34pt)보다 낮아서, 빼면 탭 이름이 막대에 닿는다.
 * [items]는 바뀌지 않는 목록을 넘긴다. 목록 인스턴스가 같으면 다시 그리지 않는다.
 */
@Composable
fun <T> AppTabBar(
    items: List<AppTabBarItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.tab)
                .drawBehind {
                    val stroke = Strokes.card.toPx()
                    drawLine(colors.line, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
                }
                // 가로 화면(큰 화면)의 옆쪽 내비게이션 바와 컷아웃 밑에 탭이 깔리지 않게 한다.
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
                ).padding(top = Space.s8, bottom = max(navigationBar, Space.s4))
                .selectableGroup(),
        verticalAlignment = Alignment.Top,
    ) {
        items.forEach { item ->
            AppTabBarButton(
                item = item,
                isSelected = item.id == selected,
                onClick = { onSelect(item.id) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun <T> AppTabBarButton(
    item: AppTabBarItem<T>,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val color = if (isSelected) YakTheme.colors.accent else YakTheme.colors.hint
    Column(
        modifier =
            modifier
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .selectable(
                    selected = isSelected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Icon(
            painter = painterResource(item.icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(Sizes.iconTab),
        )
        Text(
            text = item.title,
            style = if (isSelected) AppType.tabOn else AppType.tabOff,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}

private val previewItems =
    listOf(
        AppTabBarItem(0, "오늘", AppIcons.clock),
        AppTabBarItem(1, "약", AppIcons.pill),
        AppTabBarItem(2, "기록", AppIcons.cal),
        AppTabBarItem(3, "가족", AppIcons.users),
    )

@Composable
private fun AppTabBarPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        var selected by remember { mutableIntStateOf(0) }
        Box(Modifier.fillMaxSize().background(YakTheme.colors.page), contentAlignment = Alignment.BottomCenter) {
            AppTabBar(items = previewItems, selected = selected, onSelect = { selected = it })
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppTabBarLightPreview() = AppTabBarPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppTabBarDarkPreview() = AppTabBarPreview(darkTheme = true)
