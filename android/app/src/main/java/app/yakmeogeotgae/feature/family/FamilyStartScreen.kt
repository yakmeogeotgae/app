package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.pressScale

/** B1-FamilyStart. 속한 가족이 없을 때 온다(FAM-19). 새 가족 만들기와 초대 코드로 참여하기가 있다. */
@Composable
fun FamilyStartScreen(
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    /** 오른쪽 위 설정. 설정 화면은 #36에서 연결한다 */
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxSize().background(colors.page).testTag("FamilyStartScreen")) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .fillMaxWidth()
                .heightIn(min = Sizes.topBar)
                .padding(horizontal = Space.s8),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(Sizes.touch)
                    .pressScale(interactionSource)
                    .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onSettings)
                    .testTag("FamilyStartSettings"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(AppIcons.gear),
                    contentDescription = stringResource(R.string.family_start_settings),
                    tint = colors.sub,
                    modifier = Modifier.size(Sizes.icon),
                )
            }
        }
        FamilyMessage(
            mood = MascotMood.Happy,
            title = stringResource(R.string.family_start_title),
            message = stringResource(R.string.family_start_message),
            modifier = Modifier.weight(1f),
        )
        BottomCTA {
            AppButton(
                text = stringResource(R.string.family_start_create),
                onClick = onCreate,
                modifier = Modifier.testTag("FamilyStartCreate"),
            )
            AppButton(
                text = stringResource(R.string.family_start_join),
                onClick = onJoin,
                kind = ButtonKind.Secondary,
                modifier = Modifier.testTag("FamilyStartJoin"),
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilyStartLightPreview() {
    YakTheme(darkTheme = false) { FamilyStartScreen({}, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun FamilyStartDarkPreview() {
    YakTheme(darkTheme = true) { FamilyStartScreen({}, {}, {}) }
}
