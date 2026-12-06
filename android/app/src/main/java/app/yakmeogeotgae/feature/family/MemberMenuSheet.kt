package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.domain.model.FamilyMember
import java.time.LocalDate

/** G9-MemberMenu. 가족장이 구성원의 `⋯`를 누르면 열린다(FAM-14). iOS `MemberMenuSheet`와 같다. */
@Composable
fun MemberMenuSheet(
    item: MemberMenuItem,
    familyName: String,
    onKick: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = YakTheme.colors
    val icon = remember(item.member.icon) { memberIcon(item.member.icon) }
    Column(Modifier.testTag("MemberMenuSheet")) {
        Row(
            Modifier.padding(bottom = Space.s16),
            horizontalArrangement = Arrangement.spacedBy(Space.s14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberAvatar(icon = icon, size = FamilyLayout.menuAvatar)
            Column(verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
                Text(item.name, style = AppType.sheetTitle, color = colors.text, modifier = Modifier.semantics { heading() })
                item.joined?.let { joined ->
                    Text(
                        stringResource(R.string.member_menu_joined, joined.monthValue, joined.dayOfMonth),
                        style = AppType.sub14,
                        color = colors.sub,
                    )
                }
            }
        }
        ListRow(
            title = stringResource(R.string.member_menu_kick, familyName),
            titleColor = colors.miss,
            subtitle = stringResource(R.string.member_menu_kick_note),
            showsChevron = false,
            showsDivider = false,
            onClick = onKick,
            leading = { RowIcon(AppIcons.logout, colors.miss) },
            modifier = Modifier.padding(bottom = Space.s16).testTag("MemberMenuKick"),
        )
        AppButton(
            text = stringResource(app.yakmeogeotgae.core.designsystem.R.string.common_close),
            onClick = onClose,
            kind = ButtonKind.Secondary,
            modifier = Modifier.testTag("MemberMenuClose"),
        )
    }
}

@Composable
private fun MemberMenuSheetPreview(darkTheme: Boolean) {
    val item =
        MemberMenuItem(
            member = FamilyMember("member-dad", "아빠", "leaf", leader = false, joinedAt = null),
            name = "아빠",
            joined = LocalDate.of(2026, 11, 20),
        )
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.fillMaxSize().background(YakTheme.colors.page)) {
            AppSheet(isPresented = true, onDismiss = {}) {
                MemberMenuSheet(item = item, familyName = "콩이네", onKick = {}, onClose = {})
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun MemberMenuSheetLightPreview() = MemberMenuSheetPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun MemberMenuSheetDarkPreview() = MemberMenuSheetPreview(darkTheme = true)
