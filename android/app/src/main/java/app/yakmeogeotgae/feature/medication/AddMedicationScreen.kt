package app.yakmeogeotgae.feature.medication

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.domain.medication.MedicationNameError
import app.yakmeogeotgae.core.domain.medication.MedicationRules
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.label

/** App-3-AddMedication. 고칠 때도 이 화면이다(spec #25 "AI가 정한 것"). */
@Composable
fun AddMedicationScreen(
    list: MedicationListViewModel,
    medicationId: String?,
    familyName: String,
    onClose: () -> Unit,
    viewModel: AddMedicationViewModel =
        hiltViewModel<AddMedicationViewModel, AddMedicationViewModel.Factory> { it.create(list, medicationId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 저장하는 중에는 앱 바와 시스템 뒤로 가기 모두 닫지 않는다(#27 AC-3).
    BackHandler(enabled = state.isSubmitting) {}
    AddMedicationContent(state = state, familyName = familyName, onAction = viewModel::onAction, onClose = onClose)
}

/** 고칠 약을 읽는 동안의 화면. 닫기만 있다. */
@Composable
fun MedicationEditLoading(onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(YakTheme.colors.page).statusBarsPadding()) {
        AppTopBar(title = stringResource(R.string.med_edit_title), leading = AppTopBarLeading.Close, onLeading = onClose)
    }
}

@Composable
fun AddMedicationContent(
    state: AddMedicationUiState,
    familyName: String,
    onAction: (AddMedicationAction) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("AddMedicationScreen"),
    ) {
        AppTopBar(
            title = stringResource(if (state.isEditing) R.string.med_edit_title else R.string.med_add_title),
            leading = AppTopBarLeading.Close,
            onLeading = { if (!state.isSubmitting) onClose() },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Space.screen, end = Space.screen, top = Space.s16, bottom = Space.s24),
        ) {
            MedicationForm(state, familyName, onAction)
        }
        BottomCTA {
            if (state.isEditing) {
                AppButton(
                    text = stringResource(R.string.my_profile_save),
                    onClick = { onAction(AddMedicationAction.Submit(opensDetail = false)) },
                    enabled = state.canSubmit,
                    modifier = Modifier.testTag("MedicationSave"),
                )
            } else {
                AppButton(
                    text = stringResource(R.string.med_add_prescribe),
                    onClick = { onAction(AddMedicationAction.Submit(opensDetail = true)) },
                    enabled = state.canSubmit,
                    modifier = Modifier.testTag("MedicationSavePrescribe"),
                )
                AppButton(
                    text = stringResource(R.string.med_add_only),
                    onClick = { onAction(AddMedicationAction.Submit(opensDetail = false)) },
                    kind = ButtonKind.Ghost,
                    enabled = state.canSubmit,
                    modifier = Modifier.testTag("MedicationSaveOnly"),
                )
            }
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(AddMedicationAction.DismissSaveFailure) },
        onRetry = { onAction(AddMedicationAction.Retry) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicationForm(
    state: AddMedicationUiState,
    familyName: String,
    onAction: (AddMedicationAction) -> Unit,
) {
    val colors = YakTheme.colors
    val nameError =
        when {
            state.isDuplicate && state.visibleNameError == null -> stringResource(R.string.med_error_duplicate, familyName)
            state.visibleNameError == MedicationNameError.EMPTY -> stringResource(R.string.med_error_empty)
            state.visibleNameError == MedicationNameError.TOO_LONG -> stringResource(R.string.name_error_too_long)
            // 제어 문자의 문구는 문구 문서에 없다. 등록 버튼만 끈다.
            else -> null
        }
    AppTextField(
        value = state.name,
        onValueChange = { onAction(AddMedicationAction.ChangeName(it)) },
        label = stringResource(R.string.med_name_label),
        hint = if (state.isLocked) null else stringResource(R.string.med_name_hint),
        error = nameError,
        limit = MedicationRules.NAME_MAX_LENGTH,
        count = state.nameCount,
        isLocked = state.isLocked,
        modifier = Modifier.padding(bottom = Space.s20).testTag("MedicationNameField"),
    )
    Text(
        text = stringResource(R.string.med_unit_label),
        style = AppType.label,
        color = colors.sub,
        modifier = Modifier.padding(bottom = Space.s4),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        modifier = Modifier.padding(bottom = Space.s6).selectableGroup(),
    ) {
        DoseUnit.entries.forEach { unit ->
            ChoiceChip(
                text = stringResource(unit.label),
                isSelected = state.unit == unit,
                onClick = { onAction(AddMedicationAction.SelectUnit(unit)) },
                enabled = !state.isLocked,
                modifier = Modifier.testTag("MedicationUnit-${unit.name}"),
            )
        }
    }
    Text(
        text = stringResource(R.string.med_unit_hint),
        style = AppType.caption,
        color = colors.hint,
        modifier = Modifier.padding(bottom = Space.s16),
    )
    AppTextField(
        value = state.memo,
        onValueChange = { onAction(AddMedicationAction.ChangeMemo(it)) },
        label = stringResource(R.string.med_memo_label),
        placeholder = stringResource(R.string.med_memo_placeholder),
        error = if (state.showsMemoError) stringResource(R.string.med_error_memo_too_long) else null,
        limit = MedicationRules.MEMO_MAX_LENGTH,
        count = state.memoCount,
        isMultiline = true,
        modifier = Modifier.testTag("MedicationMemoField"),
    )
}

@Preview(name = "화이트")
@Composable
private fun AddMedicationLightPreview() {
    YakTheme(darkTheme = false) { AddMedicationContent(AddMedicationUiState(name = "심장약"), "콩이네", {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun AddMedicationDarkPreview() {
    YakTheme(darkTheme = true) { AddMedicationContent(AddMedicationUiState(), "콩이네", {}, {}) }
}
