package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/**
 * 목록 줄 (14-components.md 8절).
 * [왼쪽 아이콘·아바타] 12 [제목 16/700, 보조 13.5 sub] [오른쪽] [›], 위아래 13, 아래 line.
 * 지우는 일의 줄(가족 삭제)은 제목을 miss 색으로 둔다(App-5-Family). [titleColor]가 null이면 text 색이다.
 */
@Composable
fun ListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleColor: Color? = null,
    showsChevron: Boolean = true,
    showsDivider: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val line = colors.line
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).drawBehind {
                    if (showsDivider) {
                        val stroke = Strokes.card.toPx()
                        drawLine(line, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
                    }
                }.padding(vertical = Space.rowVertical),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
            Text(text = title, style = AppType.rowTitle, color = titleColor ?: colors.text)
            if (subtitle != null) {
                Text(text = subtitle, style = AppType.sub13_5, color = colors.sub)
            }
        }
        trailing?.invoke()
        if (showsChevron) {
            Icon(painterResource(AppIcons.chevR), null, tint = colors.hint, modifier = Modifier.size(Sizes.iconButton))
        }
    }
}

@Composable
private fun ListRowPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.page).padding(horizontal = Space.screen)) {
            ListRow(title = "콩이", subtitle = "강아지 · 약 2개", onClick = {}, leading = { PetAvatar(PetIcon.Dog1) })
            ListRow(
                title = "누나",
                subtitle = "가족장",
                onClick = {},
                leading = { MemberAvatar(MemberIcon.Sun, Sizes.petAvatarRow) },
                trailing = { StatusBadge("가족장", StatusBadgeKind.Accent, icon = AppIcons.crown) },
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun ListRowLightPreview() = ListRowPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun ListRowDarkPreview() = ListRowPreview(darkTheme = true)
