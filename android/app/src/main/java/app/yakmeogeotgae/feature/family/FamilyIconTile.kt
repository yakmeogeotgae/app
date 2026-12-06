package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 가족 그림 칸: 둥근 네모 안의 사람들 아이콘 (B5, B7). 지금 가족이면 tint, 아니면 soft. 장식 그림이다. */
@Composable
fun FamilyIconTile(
    size: Dp,
    isAccent: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Box(
        modifier = modifier.size(size).background(if (isAccent) colors.tint else colors.soft, AppShapes.field),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(AppIcons.users),
            contentDescription = null,
            tint = if (isAccent) colors.accent else colors.sub,
            modifier = Modifier.size(Sizes.icon),
        )
    }
}

@Composable
private fun FamilyIconTilePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Row {
            FamilyIconTile(FamilyLayout.familyIcon, isAccent = true)
            FamilyIconTile(FamilyLayout.switchIcon, isAccent = false)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilyIconTileLightPreview() = FamilyIconTilePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun FamilyIconTileDarkPreview() = FamilyIconTilePreview(darkTheme = true)
