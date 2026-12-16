package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppColors
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 배지 종류 (14-components.md 5절) */
enum class StatusBadgeKind {
    Done,
    Miss,
    Skip,
    Neutral,
    Accent,
    Info,
    Warn,
    ;

    fun foreground(c: AppColors): Color =
        when (this) {
            Done -> c.done
            Miss -> c.miss
            Skip -> c.skip
            Neutral -> c.sub
            Accent -> c.accent
            Info -> c.info
            Warn -> c.warn
        }

    fun background(c: AppColors): Color =
        when (this) {
            Done -> c.doneBg
            Miss -> c.missBg
            Skip -> c.skipBg
            Neutral -> c.soft
            Accent -> c.tint
            Info -> c.infoBg
            Warn -> c.warnBg
        }
}

/** 배지 아이콘이 드러난 정도(0~1). 방금 기록한 줄만 0에서 1로 바꾼다. 그릴 때 읽는다. */
internal val LocalBadgeCheckProgress = compositionLocalOf<() -> Float> { { 1f } }

/** 상태 배지. 모서리 999, 위아래 4 좌우 9, 12/700, 앞 아이콘 12. */
@Composable
fun StatusBadge(
    text: String,
    kind: StatusBadgeKind,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    val color = kind.foreground(YakTheme.colors)
    Row(
        modifier =
            modifier
                .background(kind.background(YakTheme.colors), AppShapes.chip)
                .padding(ComponentInset.badge),
        horizontalArrangement = Arrangement.spacedBy(Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val checkProgress = LocalBadgeCheckProgress.current
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = color,
                // M1 ③: 왼쪽부터 드러내 체크 선을 긋는 것처럼 보인다
                modifier =
                    Modifier
                        .size(ComponentSize.badgeIcon)
                        .drawWithContent { clipRect(right = size.width * checkProgress()) { this@drawWithContent.drawContent() } },
            )
        }
        Text(text = text, style = AppType.badge, color = color)
    }
}

@Composable
private fun StatusBadgePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            StatusBadge("먹임", StatusBadgeKind.Done, icon = AppIcons.check)
            StatusBadge("건너뜀", StatusBadgeKind.Skip, icon = AppIcons.skip)
            StatusBadge("놓침", StatusBadgeKind.Miss)
            StatusBadge("가족장", StatusBadgeKind.Accent, icon = AppIcons.crown)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun StatusBadgeLightPreview() = StatusBadgePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun StatusBadgeDarkPreview() = StatusBadgePreview(darkTheme = true)
