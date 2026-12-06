package app.yakmeogeotgae.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 오늘 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md). */
@Composable
fun TodayScreen(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(YakTheme.colors.page)
                .testTag("TodayScreen"),
    )
}

@Preview(name = "화이트")
@Composable
private fun TodayScreenLightPreview() {
    YakTheme(darkTheme = false) { TodayScreen() }
}

@Preview(name = "다크")
@Composable
private fun TodayScreenDarkPreview() {
    YakTheme(darkTheme = true) { TodayScreen() }
}
