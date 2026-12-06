package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppColors
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/** 배너 종류 (14-components.md 5절) */
enum class InfoBannerKind {
    Info,
    Warn,
    Miss,
    Accent,
    Neutral,
    ;

    fun iconColor(c: AppColors): Color =
        when (this) {
            Info -> c.info
            Warn -> c.warn
            Miss -> c.miss
            Accent -> c.accent
            Neutral -> c.sub
        }

    fun background(c: AppColors): Color =
        when (this) {
            Info -> c.infoBg
            Warn -> c.warnBg
            Miss -> c.missBg
            Accent -> c.tint
            Neutral -> c.soft
        }
}

/**
 * 안내 배너. 모서리 14, 안쪽 12×14, 아이콘 18 + 본문 13.5/600(text), 오른쪽 행동 글자(선택).
 * 행동 글자가 있으면 누를 곳 44가 위아래 여백을 대신한다(iOS와 같다).
 */
@Composable
fun InfoBanner(
    text: String,
    kind: InfoBannerKind,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    actionTitle: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = YakTheme.colors
    val hasAction = actionTitle != null && onAction != null
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(kind.background(colors), AppShapes.field)
                .padding(if (hasAction) PaddingValues(horizontal = Space.s14) else ComponentInset.banner),
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = kind.iconColor(colors),
            modifier = Modifier.size(Sizes.iconButton),
        )
        Text(text = text, style = AppType.banner, color = colors.text, modifier = Modifier.weight(1f))
        if (actionTitle != null && onAction != null) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = Sizes.touch, minHeight = Sizes.touch)
                        .pressScale(interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = onAction,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = actionTitle, style = AppType.label, color = colors.accent)
            }
        }
    }
}

@Composable
private fun InfoBannerPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            InfoBanner("고른 사람이 모두 10분 안에 이미 잔소리를 받았어요.", InfoBannerKind.Warn, AppIcons.hourglass)
            InfoBanner("오후 7:00 약 1개를 놓쳤어요.", InfoBannerKind.Miss, AppIcons.warn, actionTitle = "보기", onAction = {})
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun InfoBannerLightPreview() = InfoBannerPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun InfoBannerDarkPreview() = InfoBannerPreview(darkTheme = true)
