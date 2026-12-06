package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.data.family.FamilySummary
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.domain.model.Family

/**
 * B7-FamilySwitch. 가족 이름을 누르면 열리는 시트의 내용. 볼 가족을 고른다(FAM-3).
 * 시트 틀(`AppSheet`)과 불러오기는 `MainHost`가 맡는다. 줄은 몇 개뿐이라 `Column`으로 그린다.
 */
@Composable
fun FamilySwitchSheet(
    state: FamilySwitchUiState,
    onAction: (FamilySwitchAction) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.testTag("FamilySwitchSheet")) {
        Text(
            text = stringResource(R.string.family_switch_title),
            style = AppType.sheetTitle,
            color = colors.text,
            modifier = Modifier.padding(bottom = Space.s12).semantics { heading() },
        )
        state.summaries.items.forEach { summary ->
            key(summary.id) {
                val isCurrent = summary.id == state.currentFamilyId
                ListRow(
                    title = summary.family.name,
                    subtitle = summary.subtitle(),
                    showsChevron = false,
                    onClick = { onAction(FamilySwitchAction.Select(summary)) },
                    leading = { FamilyIconTile(FamilyLayout.switchIcon, isAccent = isCurrent) },
                    trailing = {
                        if (isCurrent) {
                            Icon(
                                painterResource(AppIcons.check),
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(Sizes.icon),
                            )
                        }
                    },
                    modifier = Modifier.semantics { selected = isCurrent }.testTag("FamilySwitchRow-${summary.id}"),
                )
            }
        }
        Text(
            text = stringResource(R.string.family_switch_note),
            style = AppType.sub13,
            color = colors.hint,
            modifier = Modifier.padding(top = Space.s16, bottom = Space.s20),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
            AppButton(
                text = stringResource(R.string.family_switch_create),
                onClick = onCreate,
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                icon = AppIcons.plus,
                modifier = Modifier.weight(1f).testTag("FamilySwitchCreate"),
            )
            AppButton(
                text = stringResource(R.string.family_switch_join),
                onClick = onJoin,
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                icon = AppIcons.users,
                modifier = Modifier.weight(1f).testTag("FamilySwitchJoin"),
            )
        }
    }
}

/** `구성원 4명 · 반려동물 2마리 · 가족장` (B7) */
@Composable
private fun FamilySummary.subtitle(): String {
    val counts = stringResource(R.string.family_switch_counts, memberCount, petCount)
    return if (isLeader) counts + stringResource(R.string.family_switch_leader_suffix) else counts
}

@Composable
private fun FamilySwitchPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        val summaries =
            FamilySummaries(
                listOf(
                    FamilySummary(Family("f1", "콩이네", "m1", emptyList()), 4, 2, isLeader = true),
                    FamilySummary(Family("f2", "자취방", "m2", emptyList()), 2, 1, isLeader = false),
                ),
            )
        Column(Modifier.background(YakTheme.colors.sheet).padding(Space.screen)) {
            FamilySwitchSheet(FamilySwitchUiState(summaries, currentFamilyId = "f1"), {}, {}, {})
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilySwitchLightPreview() = FamilySwitchPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun FamilySwitchDarkPreview() = FamilySwitchPreview(darkTheme = true)
