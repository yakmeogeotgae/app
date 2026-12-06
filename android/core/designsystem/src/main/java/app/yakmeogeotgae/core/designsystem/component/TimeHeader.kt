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

/**
 * 시각 머리글 (14-components.md 4절). 왼쪽 `오후 8:00 · 지금` 14/700 sub,
 * 오른쪽 안내 12.5/600 hint(놓침이면 miss). 위 여백 10.
 */
@Composable
fun TimeHeader(
    title: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    isMissed: Boolean = false,
) {
    val colors = YakTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().padding(top = Space.s10),
        horizontalArrangement = Arrangement.spacedBy(Space.s8),
    ) {
        Text(
            text = title,
            style = AppType.timeHeader,
            color = colors.sub,
            modifier = Modifier.alignByBaseline().semantics { heading() },
        )
        if (note != null) {
            Text(
                text = note,
                style = AppType.note12_5,
                color = if (isMissed) colors.miss else colors.hint,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }
    }
}

@Composable
private fun TimeHeaderPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            TimeHeader("오후 7:00", note = "밤 12시까지 늦게 기록할 수 있어요", isMissed = true)
            TimeHeader("오후 8:00 · 지금")
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun TimeHeaderLightPreview() = TimeHeaderPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun TimeHeaderDarkPreview() = TimeHeaderPreview(darkTheme = true)
