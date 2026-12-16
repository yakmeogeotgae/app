package app.yakmeogeotgae.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.Mascot

/** Z6c. 처음 처방을 건 뒤의 알림 권한 안내. 시트 안의 내용이다. */
@Composable
fun NotificationPermissionSheet(
    onAllow: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = YakTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s10),
    ) {
        Mascot(MascotMood.Happy, size = Sizes.mascotError, modifier = Modifier.padding(bottom = Space.s8))
        Text(
            stringResource(R.string.notification_ask_title),
            style = AppType.errorTitle,
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.notification_ask_message),
            style = AppType.dialogBody,
            color = colors.sub,
            textAlign = TextAlign.Center,
        )
        AppButton(stringResource(R.string.notification_ask_allow), onAllow, modifier = Modifier.padding(top = Space.s10))
        AppButton(stringResource(R.string.common_later), onLater, kind = ButtonKind.Ghost)
    }
}

@Composable
private fun SheetPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.sheet).padding(Space.screen)) {
            NotificationPermissionSheet(onAllow = {}, onLater = {})
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun SheetLightPreview() = SheetPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun SheetDarkPreview() = SheetPreview(darkTheme = true)
