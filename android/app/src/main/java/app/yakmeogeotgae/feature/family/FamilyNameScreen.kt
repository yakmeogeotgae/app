package app.yakmeogeotgae.feature.family

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.domain.member.NicknameError

/** B4-FamilyName. 가족 이름을 정해 가족을 만든다(FAM-1, FAM-10). 만든 사람이 가족장이다. */
@Composable
fun FamilyNameScreen(
    onBack: () -> Unit,
    viewModel: FamilyNameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 만드는 중에는 뒤로 가지 않는다. 가족이 생기면 반려동물 등록으로 간다(AC-9)
    BackHandler(enabled = state.isSubmitting) {}
    FamilyNameContent(state = state, onBack = onBack, onAction = viewModel::onAction)
}

@Composable
fun FamilyNameContent(
    state: FamilyNameUiState,
    onBack: () -> Unit,
    onAction: (FamilyNameAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("FamilyNameScreen"),
    ) {
        AppTopBar(
            title = "",
            leading = AppTopBarLeading.Back,
            onLeading = { if (!state.isSubmitting) onBack() },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            PageTitle(
                title = stringResource(R.string.family_name_title),
                message = stringResource(R.string.family_name_message),
                modifier = Modifier.padding(top = Space.s16, bottom = Space.s24),
            )
            AppTextField(
                value = state.name.text,
                onValueChange = { onAction(FamilyNameAction.ChangeName(it)) },
                label = stringResource(R.string.family_name_label),
                hint = stringResource(R.string.name_hint),
                error = state.name.visibleError?.let { stringResource(it.nameMessage) },
                limit = state.name.maxLength,
                count = state.name.count,
                modifier = Modifier.testTag("FamilyNameField"),
            )
            Row(
                Modifier
                    .padding(top = Space.s12, bottom = Space.s16)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Space.s8),
            ) {
                FamilyNameViewModel.SUGGESTIONS.forEach { suggestion ->
                    ChoiceChip(text = suggestion, isSelected = false, onClick = { onAction(FamilyNameAction.Choose(suggestion)) })
                }
            }
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.family_name_submit),
                onClick = { onAction(FamilyNameAction.Submit) },
                enabled = state.canSubmit,
                modifier = Modifier.testTag("FamilyNameSubmit"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(FamilyNameAction.DismissSaveFailure) },
        onRetry = { onAction(FamilyNameAction.Retry) },
    )
}

/** 가족 이름과 반려동물 이름 칸 아래의 빨간 문구(10-exceptions 1절, 3절). 빈 이름은 문구가 없다. */
@get:StringRes
val NicknameError.nameMessage: Int
    get() =
        when (this) {
            NicknameError.EMPTY, NicknameError.INVALID_CHARACTERS -> R.string.name_error_invalid
            NicknameError.TOO_LONG -> R.string.name_error_too_long
        }

@Preview(name = "화이트")
@Composable
private fun FamilyNameLightPreview() {
    YakTheme(darkTheme = false) { FamilyNameContent(FamilyNameUiState(name = NameFieldState("콩이네")), {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun FamilyNameDarkPreview() {
    YakTheme(darkTheme = true) {
        FamilyNameContent(FamilyNameUiState(name = NameFieldState("우리집!", NicknameError.INVALID_CHARACTERS)), {}, {})
    }
}
