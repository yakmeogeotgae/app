package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 오프라인이면 기록 버튼을 끈다(DOSE-3: 기록을 쌓아 두지 않는다) */
val LocalRecordingDisabled = compositionLocalOf { false }

/** 탭 바 위의 검은 띠 (10-exceptions 7절, Z6). */
@Composable
fun OfflineBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = Space.s12, end = Space.s12, bottom = Space.s12)
                .background(colors.text, AppShapes.field)
                .padding(horizontal = Space.s16, vertical = Space.s12)
                .semantics(mergeDescendants = true) {}
                .testTag("OfflineBanner"),
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(AppIcons.cloudOff), null, tint = colors.page, modifier = Modifier.size(Sizes.iconBadge))
        Text(text = message, style = AppType.label, color = colors.page)
    }
}

@Preview(name = "화이트")
@Composable
private fun OfflineBannerLightPreview() {
    YakTheme(darkTheme = false) { OfflineBanner("인터넷 연결이 끊겼어요. 기록하려면 연결해 주세요") }
}

@Preview(name = "다크")
@Composable
private fun OfflineBannerDarkPreview() {
    YakTheme(darkTheme = true) { OfflineBanner("인터넷 연결이 끊겼어요. 기록하려면 연결해 주세요") }
}
