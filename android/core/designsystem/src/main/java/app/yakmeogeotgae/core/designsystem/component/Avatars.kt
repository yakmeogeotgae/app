package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 반려동물 아바타 (14-components.md 9절). 원, 크기 16~64(줄 44). 고르면 accent 2.5 링. 장식 그림이다. */
@Composable
fun PetAvatar(
    icon: PetIcon,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.petAvatarRow,
    selected: Boolean = false,
) {
    Box(
        modifier =
            if (selected) {
                modifier
                    .border(Strokes.avatarRing, YakTheme.colors.accent, CircleShape)
                    .padding(Strokes.avatarRing * 2)
            } else {
                modifier
            },
    ) {
        Image(
            painter = painterResource(icon.drawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    }
}

/** 회원 아바타 (14-components.md 9절). 원, 크기 16~48. 탈퇴한 회원(`icon == null`)은 점선 원이다. 장식 그림이다. */
@Composable
fun MemberAvatar(
    icon: MemberIcon?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    if (icon != null) {
        Image(
            painter = painterResource(icon.drawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape),
        )
    } else {
        val color = YakTheme.colors.hint
        Canvas(modifier = modifier.size(size)) {
            val stroke = Strokes.card.toPx()
            val dash = ComponentSize.hairlineGap.toPx()
            drawCircle(
                color = color,
                radius = (this.size.minDimension - stroke) / 2,
                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
            )
        }
    }
}

/** 마스코트 (14-components.md 9절, 12절 `Mascot(MascotMood.Sad, 110)`). 코랄 면 위에서는 `sticker = true`. 장식 그림이다. */
@Composable
fun Mascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.mascotEmpty,
    sticker: Boolean = false,
) {
    Image(
        painter = painterResource(mood.drawable(sticker)),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

@Composable
private fun AvatarsPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s8)) {
                PetAvatar(PetIcon.Dog1)
                PetAvatar(PetIcon.Cat1, selected = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s8)) {
                MemberAvatar(MemberIcon.Sun, Sizes.icon)
                MemberAvatar(null, Sizes.icon)
            }
            Mascot(MascotMood.Happy)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AvatarsLightPreview() = AvatarsPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AvatarsDarkPreview() = AvatarsPreview(darkTheme = true)
