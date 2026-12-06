package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 가족 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md). */
@Composable
fun FamilyScreen(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(YakTheme.colors.page)
                .testTag("FamilyScreen"),
    )
}

@Preview(name = "화이트")
@Composable
private fun FamilyScreenLightPreview() {
    YakTheme(darkTheme = false) { FamilyScreen() }
}

@Preview(name = "다크")
@Composable
private fun FamilyScreenDarkPreview() {
    YakTheme(darkTheme = true) { FamilyScreen() }
}
