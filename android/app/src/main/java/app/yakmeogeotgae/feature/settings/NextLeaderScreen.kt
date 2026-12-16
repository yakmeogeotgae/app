package app.yakmeogeotgae.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.model.Member

/** G5-NextLeader. */
@Composable
fun NextLeaderScreen(
    onBack: () -> Unit,
    onMissing: () -> Unit,
    viewModel: NextLeaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isMissing) { if (state.isMissing) onMissing() }
    NextLeaderContent(state = state, onAction = viewModel::onAction, onBack = onBack)
}

@Composable
fun NextLeaderContent(
    state: NextLeaderUiState,
    onAction: (NextLeaderAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxSize().background(colors.page).testTag("NextLeaderScreen")) {
        AppTopBar(title = "", onLeading = onBack, modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
        LazyColumn(Modifier.weight(1f).padding(horizontal = Space.screen)) {
            item(key = "title") {
                PageTitle(
                    title = stringResource(R.string.next_leader_title),
                    message = stringResource(R.string.next_leader_message, state.familyName),
                    modifier = Modifier.padding(top = Space.s16, bottom = Space.s12),
                )
            }
            items(state.candidates, key = { it.id }) { member ->
                LeaderRow(
                    member = member,
                    isSelected = state.selectedId == member.id,
                    onClick = { onAction(NextLeaderAction.Select(member.id)) },
                )
            }
            item(key = "note") {
                Text(
                    text = stringResource(R.string.next_leader_note),
                    style = AppType.sub13,
                    color = colors.hint,
                    modifier = Modifier.padding(top = Space.s12, bottom = Space.s24),
                )
            }
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.next_leader_continue, state.selectedName),
                onClick = { onAction(NextLeaderAction.Continue) },
                enabled = state.selectedId != null,
                modifier = Modifier.testTag("NextLeaderContinue"),
            )
        }
    }
}

/** 회원 아이콘, 닉네임, 오른쪽 라디오. 아래 line(G5). */
@Composable
private fun LeaderRow(
    member: Member,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = YakTheme.colors
    val line = colors.line
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .pressScale(interactionSource)
            .selectable(selected = isSelected, interactionSource = interactionSource, indication = null, role = Role.RadioButton) {
                if (!isSelected) haptic(Haptic.Selection)
                onClick()
            }.drawBehind {
                val stroke = Strokes.card.toPx()
                drawLine(line, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
            }.padding(vertical = SettingsLayout.leaderRowVertical)
            .testTag("NextLeaderRow-${member.id}"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) }
        MemberAvatar(icon = icon, size = SettingsLayout.leaderAvatar)
        Text(member.nickname.orEmpty(), style = AppType.rowTitle, color = colors.text, modifier = Modifier.weight(1f))
        RadioMark(isSelected)
    }
}

/** G5의 라디오. 켜짐 accent로 채운 원과 page 색 점, 꺼짐 line 테두리. */
@Composable
private fun RadioMark(isSelected: Boolean) {
    val colors = YakTheme.colors
    Canvas(Modifier.size(Sizes.check)) {
        if (isSelected) {
            drawCircle(colors.accent)
            drawCircle(colors.page, radius = size.minDimension / 6)
        } else {
            val stroke = Strokes.checkOff.toPx()
            drawCircle(colors.line, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
        }
    }
}

private val previewState =
    NextLeaderUiState(
        familyName = "콩이네",
        candidates = listOf(Member("sister", "누나", "sun"), Member("mom", "엄마", "flower"), Member("dad", "아빠", "leaf")),
        selectedId = "sister",
    )

@Preview(name = "화이트")
@Composable
private fun NextLeaderLightPreview() {
    YakTheme(darkTheme = false) { NextLeaderContent(previewState, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun NextLeaderDarkPreview() {
    YakTheme(darkTheme = true) { NextLeaderContent(previewState, {}, {}) }
}
