package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.domain.model.Family

/** 가족 이름 바꾸기(FAM-10). B4-FamilyName의 배치에서 추천 칩을 뺀다(spec #65). iOS `FamilyRenameScreen`과 같다. */
@Composable
fun FamilyRenameScreen(
    family: Family,
    onBack: () -> Unit,
    viewModel: FamilyRenameViewModel =
        hiltViewModel<FamilyRenameViewModel, FamilyRenameViewModel.Factory>(key = "family-rename-${family.id}") { it.create(family) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FamilyRenameContent(state = state, onBack = onBack, onAction = viewModel::onAction)
}

@Composable
fun FamilyRenameContent(
    state: FamilyRenameUiState,
    onBack: () -> Unit,
    onAction: (FamilyRenameAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("FamilyRenameScreen"),
    ) {
        AppTopBar(
            title = "",
            leading = AppTopBarLeading.Back,
            onLeading = onBack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            PageTitle(
                title = stringResource(R.string.family_tab_rename),
                message = stringResource(R.string.family_name_message),
                modifier = Modifier.padding(top = Space.s16, bottom = Space.s24),
            )
            AppTextField(
                value = state.name.text,
                onValueChange = { onAction(FamilyRenameAction.ChangeName(it)) },
                label = stringResource(R.string.family_name_label),
                hint = stringResource(R.string.name_hint),
                error = state.name.visibleError?.let { stringResource(it.nameMessage) },
                limit = state.name.maxLength,
                count = state.name.count,
                modifier = Modifier.testTag("FamilyRenameField"),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.my_profile_save),
                onClick = { onAction(FamilyRenameAction.Submit) },
                enabled = state.canSubmit,
                modifier = Modifier.testTag("FamilyRenameSubmit"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(FamilyRenameAction.DismissSaveFailure) },
        onRetry = { onAction(FamilyRenameAction.Retry) },
    )
}

@Composable
private fun FamilyRenamePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        FamilyRenameContent(FamilyRenameUiState(NameFieldState("콩이네"), currentName = "콩이네"), {}, {})
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilyRenameLightPreview() = FamilyRenamePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun FamilyRenameDarkPreview() = FamilyRenamePreview(darkTheme = true)
