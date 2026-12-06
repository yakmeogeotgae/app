package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.Mascot

/**
 * 가족 시작(B1)과 내보내짐(B6)의 몸통: 마스코트, 큰 제목, 설명. iOS `FamilyMessage`와 같다.
 * 묶음을 남은 높이의 위 3분의 1에 둔다(시안 B1, B6). 글자가 커지면 스크롤한다.
 */
@Composable
fun FamilyMessage(
    mood: MascotMood,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    BoxWithConstraints(modifier.background(colors.page)) {
        val height = maxHeight
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.padding(horizontal = Space.screen),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s8),
            ) {
                // 다크 시안은 흰 테두리 마스코트다(DESIGN.md 마스코트 절)
                Mascot(mood, size = Sizes.mascotHeader, sticker = colors.isDark, modifier = Modifier.padding(bottom = Space.s16))
                Text(
                    text = title,
                    style = AppType.largeTitle,
                    color = colors.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(text = message, style = AppType.body, color = colors.sub, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilyMessageLightPreview() {
    YakTheme(darkTheme = false) { FamilyMessage(MascotMood.Happy, "함께 돌볼 가족을\n만들어요", "가족 모두가 같은 복용 기록을 봐요.") }
}

@Preview(name = "다크")
@Composable
private fun FamilyMessageDarkPreview() {
    YakTheme(darkTheme = true) { FamilyMessage(MascotMood.Sad, "가족에서 내보내졌어요", "콩이네의 기록은 더 볼 수 없어요.") }
}
