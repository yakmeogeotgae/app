package app.yakmeogeotgae.feature.medication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 약 탭의 화면. 내용은 이 탭의 단계에서 더한다(docs/05-prompts.md). */
@Composable
fun MedicationListScreen(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(YakTheme.colors.page)
                .testTag("MedicationListScreen"),
    )
}

@Preview(name = "화이트")
@Composable
private fun MedicationListScreenLightPreview() {
    YakTheme(darkTheme = false) { MedicationListScreen() }
}

@Preview(name = "다크")
@Composable
private fun MedicationListScreenDarkPreview() {
    YakTheme(darkTheme = true) { MedicationListScreen() }
}
