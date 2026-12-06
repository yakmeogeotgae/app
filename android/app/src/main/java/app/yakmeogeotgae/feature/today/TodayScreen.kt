package app.yakmeogeotgae.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/**
 * 오늘 탭의 화면. 머리 영역과 복용 목록은 #23에서 더한다(docs/05-prompts.md 4단계).
 * 지금은 가족 이름 버튼만 있다. 누르면 가족 바꾸기 시트(B7)가 열린다(04 6절).
 */
@Composable
fun TodayScreen(
    familyName: String,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(YakTheme.colors.page)
                .testTag("TodayScreen"),
    ) {
        FamilyNameButton(name = familyName, onClick = onFamilyTap, modifier = Modifier.padding(horizontal = Space.screen))
    }
}

/** 가족 이름 + 아래 화살표 (14-components 3절의 가족 이름 19/800) */
@Composable
private fun FamilyNameButton(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val hint = stringResource(R.string.family_switch_open_hint)
    Row(
        modifier =
            modifier
                .heightIn(min = Sizes.touch)
                .pressScale(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                // 읽어 주는 행동 이름으로 무엇이 열리는지 알린다(iOS accessibilityHint)
                .semantics(mergeDescendants = true) {
                    onClick(label = hint) {
                        onClick()
                        true
                    }
                }.testTag("TodayFamilyName"),
        horizontalArrangement = Arrangement.spacedBy(Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = name, style = AppType.sheetTitle, color = colors.text)
        Icon(painterResource(AppIcons.chevD), contentDescription = null, tint = colors.text, modifier = Modifier.size(Sizes.iconButton))
    }
}

@Preview(name = "화이트")
@Composable
private fun TodayScreenLightPreview() {
    YakTheme(darkTheme = false) { TodayScreen(familyName = "콩이네", onFamilyTap = {}) }
}

@Preview(name = "다크")
@Composable
private fun TodayScreenDarkPreview() {
    YakTheme(darkTheme = true) { TodayScreen(familyName = "콩이네", onFamilyTap = {}) }
}
