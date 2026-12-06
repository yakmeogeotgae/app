package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.max
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 카드 (14-components.md 8절). surface, line 1 테두리, 모서리 20, 안쪽 16. 그림자는 없다. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = YakTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(colors.surface, AppShapes.card)
                .border(Strokes.card, colors.line, AppShapes.card)
                .padding(Space.s16),
        content = content,
    )
}

/**
 * 아래 고정 행동 (14-components.md 8절). 좌우 20, 아래 34, 버튼 사이 10. 위쪽은 page로 자연스럽게 덮는다.
 * 아래 34는 제스처 막대 자리를 포함한다(iOS는 홈 인디케이터 안전 영역 34 위에 8). 화면 아래에 붙여 둔다.
 */
@Composable
fun BottomCTA(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val page = YakTheme.colors.page
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fadeStop = Space.s20 / (Space.s20 + Sizes.buttonLarge)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to page.copy(alpha = 0f), fadeStop to page))
                .padding(
                    start = Space.screen,
                    end = Space.screen,
                    top = Space.s20,
                    bottom = max(navigationBar + Space.s8, ComponentSize.bottomCTA),
                ),
        verticalArrangement = Arrangement.spacedBy(Space.s10),
        content = content,
    )
}

@Composable
private fun AppCardPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.fillMaxSize().background(YakTheme.colors.page)) {
            AppCard(Modifier.padding(Space.screen)) {
                Text("가족을 초대해요", style = AppType.sectionTitle, color = YakTheme.colors.text)
            }
            BottomCTA(Modifier.align(Alignment.BottomCenter)) {
                AppButton("등록하기", onClick = {})
                AppButton("나중에 할게요", onClick = {}, kind = ButtonKind.Ghost)
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppCardLightPreview() = AppCardPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppCardDarkPreview() = AppCardPreview(darkTheme = true)
