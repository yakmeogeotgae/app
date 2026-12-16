package app.yakmeogeotgae.feature.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.flow.FamilyRoute

/** B5-JoinConfirm. 코드의 가족 이름을 보여 주고 확인받는다(FAM-13). 참여하면 지난 기록도 함께 본다. */
@Composable
fun JoinConfirmScreen(
    route: FamilyRoute.JoinConfirm,
    onBack: () -> Unit,
    viewModel: JoinConfirmViewModel =
        hiltViewModel<JoinConfirmViewModel, JoinConfirmViewModel.Factory> { it.create(route) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 참여하는 중에는 뒤로 가지 않는다(AC-28)
    BackHandler(enabled = state.isJoining) {}
    JoinConfirmContent(state = state, onBack = onBack, onAction = viewModel::onAction)
}

@Composable
fun JoinConfirmContent(
    state: JoinConfirmUiState,
    onBack: () -> Unit,
    onAction: (JoinConfirmAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxSize().background(colors.page).testTag("JoinConfirmScreen")) {
        AppTopBar(
            title = "",
            leading = AppTopBarLeading.Back,
            onLeading = { if (!state.isJoining) onBack() },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            PageTitle(
                title = stringResource(R.string.join_confirm_title),
                modifier = Modifier.padding(top = Space.s16, bottom = Space.s12),
            )
            AppCard {
                Row(
                    Modifier.semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(Space.s16),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FamilyIconTile(FamilyLayout.familyIcon, isAccent = true)
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                        Text(state.familyName, style = AppType.errorTitle, color = colors.text)
                        Text(stringResource(R.string.join_confirm_code, state.code), style = AppType.sub14, color = colors.sub)
                    }
                }
            }
            InfoBanner(
                text = stringResource(R.string.join_confirm_info),
                kind = InfoBannerKind.Neutral,
                icon = AppIcons.info,
                modifier = Modifier.padding(bottom = Space.s16),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.join_confirm_submit),
                onClick = { onAction(JoinConfirmAction.Join) },
                enabled = state.canJoin,
                modifier = Modifier.testTag("JoinConfirmSubmit"),
            )
            AppButton(
                text = stringResource(R.string.join_confirm_other),
                onClick = onBack,
                kind = ButtonKind.Ghost,
                enabled = !state.isJoining,
                modifier = Modifier.testTag("JoinConfirmOther"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(JoinConfirmAction.DismissSaveFailure) },
        onRetry = { onAction(JoinConfirmAction.Retry) },
    )
}

@Preview(name = "화이트")
@Composable
private fun JoinConfirmLightPreview() {
    YakTheme(darkTheme = false) { JoinConfirmContent(JoinConfirmUiState("콩이네", "KG4A2P"), {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun JoinConfirmDarkPreview() {
    YakTheme(darkTheme = true) { JoinConfirmContent(JoinConfirmUiState("콩이네", "KG4A2P", isJoining = true), {}, {}) }
}
