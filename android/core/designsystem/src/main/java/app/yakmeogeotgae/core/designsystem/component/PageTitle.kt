package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 큰 제목 (14-components.md 8절). 26/800 자간 -4%, 아래 설명 15 sub. */
@Composable
fun PageTitle(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val colors = YakTheme.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        Text(text = title, style = AppType.largeTitle, color = colors.text, modifier = Modifier.semantics { heading() })
        if (message != null) {
            Text(text = message, style = AppType.body, color = colors.sub)
        }
    }
}

/** 섹션 제목 (14-components.md 8절). 17/800 + 오른쪽 13/700 sub(선택). */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val colors = YakTheme.colors
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s8)) {
        Text(
            text = title,
            style = AppType.sectionTitle,
            color = colors.text,
            modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = AppType.label,
                color = colors.sub,
                textAlign = TextAlign.End,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

@Composable
private fun PageTitlePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier.background(YakTheme.colors.page).padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s24),
        ) {
            PageTitle("함께 돌볼 가족을 만들어요", message = "가족을 만들거나 초대 코드로 참여해요.")
            SectionTitle("반려동물", trailing = "2마리")
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun PageTitleLightPreview() = PageTitlePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun PageTitleDarkPreview() = PageTitlePreview(darkTheme = true)
