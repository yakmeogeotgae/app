package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.yakmeogeotgae.core.designsystem.ComponentMascot
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme

/**
 * 마스코트 (14-components.md 9절, 12절 `Mascot(MascotMood.Sad, 110)`). 코랄 면 위에서는 `sticker = true`. 장식 그림이다.
 * `shadow`는 바닥 그림자다. 흔들리거나 떠 있는 마스코트는 끈다.
 */
@Composable
fun Mascot(
    mood: MascotMood,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.mascotEmpty,
    sticker: Boolean = false,
    shadow: Boolean = true,
) {
    Image(
        painter = painterResource(mood.drawable(sticker)),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size).then(if (shadow) Modifier.mascotShadow() else Modifier),
    )
}

private fun Modifier.mascotShadow(): Modifier =
    drawBehind {
        val oval = Size(size.width * ComponentMascot.SHADOW_WIDTH, size.height * ComponentMascot.SHADOW_HEIGHT)
        val center = Offset(size.width / 2, size.height * (0.5f + ComponentMascot.SHADOW_OFFSET))
        drawOval(
            color = ComponentMascot.shadow,
            topLeft = Offset(center.x - oval.width / 2, center.y - oval.height / 2),
            size = oval,
        )
    }

@Composable
private fun MascotPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            MascotMood.entries.forEach { Mascot(it) }
            Mascot(
                MascotMood.Happy,
                size = Sizes.mascotError,
                sticker = true,
                modifier = Modifier.background(YakTheme.colors.accent),
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun MascotLightPreview() = MascotPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun MascotDarkPreview() = MascotPreview(darkTheme = true)
