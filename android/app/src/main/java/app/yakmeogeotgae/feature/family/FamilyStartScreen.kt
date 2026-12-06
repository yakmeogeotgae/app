package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme

/** B1-FamilyStart. 속한 가족이 없을 때 온다(FAM-19). 내용은 #18의 Android 짝에서 더한다. */
@Composable
fun FamilyStartScreen(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(YakTheme.colors.page).testTag("FamilyStartScreen"))
}

@Preview(name = "화이트")
@Composable
private fun FamilyStartLightPreview() {
    YakTheme(darkTheme = false) { FamilyStartScreen() }
}

@Preview(name = "다크")
@Composable
private fun FamilyStartDarkPreview() {
    YakTheme(darkTheme = true) { FamilyStartScreen() }
}
