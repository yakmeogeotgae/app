package app.yakmeogeotgae.feature.family

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppDialogIcon
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.designsystem.component.Segmented
import app.yakmeogeotgae.core.designsystem.component.SegmentedItem
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.saveFailureContent
import app.yakmeogeotgae.core.designsystem.R as DesignR

/** G3-PetProfile. 읽기 전용이면 `저장`, 먹는 약, 가족장 절이 없다(#64 AC-14). iOS `PetProfileScreen`과 같다. */
@Composable
fun PetProfileScreen(
    family: Family,
    petId: String,
    readOnly: Boolean,
    onBack: () -> Unit,
    onMedication: (String) -> Unit,
    viewModel: PetProfileViewModel =
        hiltViewModel<PetProfileViewModel, PetProfileViewModel.Factory>(key = "pet-${family.id}-$petId-$readOnly") {
            it.create(family, petId, readOnly)
        },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(PetProfileAction.Load)
        onStopOrDispose {}
    }
    val currentOnAction by rememberUpdatedState<(PetProfileAction) -> Unit>(viewModel::onAction)
    PetToastEffect(
        toast = state.toast,
        onRetry = { currentOnAction(PetProfileAction.RetryLastAction) },
        onShown = { currentOnAction(PetProfileAction.ToastShown(it)) },
    )
    PetProfileContent(state = state, onAction = viewModel::onAction, onBack = onBack, onMedication = onMedication)
    PetProfileDialogHost(state = state, onAction = viewModel::onAction)
}

internal fun PetToast.toItem(
    resources: Resources,
    onRetry: () -> Unit,
): AppToastItem =
    if (retry) {
        AppToastItem(
            AppIcons.cloudOff,
            resources.getString(R.string.error_offline_toast),
            AppToastAction(resources.getString(R.string.common_retry)) { onRetry() },
        )
    } else {
        AppToastItem(AppIcons.warn, resources.getString(R.string.error_forbidden_toast))
    }

/** G3, G7의 토스트. 저장하지 못한 것은 `다시 시도`를 단다(10-exceptions 7절). */
@Composable
internal fun PetToastEffect(
    toast: PetToast?,
    onRetry: () -> Unit,
    onShown: (Long) -> Unit,
) {
    val toastState = LocalToastState.current
    val resources = LocalResources.current
    val retry by rememberUpdatedState(onRetry)
    val shown by rememberUpdatedState(onShown)
    LaunchedEffect(toast) {
        val current = toast ?: return@LaunchedEffect
        toastState?.show(current.toItem(resources) { retry() })
        shown(current.id)
    }
}

@Composable
fun PetProfileContent(
    state: PetProfileUiState,
    onAction: (PetProfileAction) -> Unit,
    onBack: () -> Unit,
    onMedication: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("PetProfileScreen"),
    ) {
        AppTopBar(
            title = state.title,
            onLeading = onBack,
            actionTitle = if (state.isReadOnly) null else stringResource(R.string.pet_profile_save),
            isActionEnabled = state.canSave,
            onAction = { onAction(PetProfileAction.Save) },
            modifier = Modifier.testTag("PetProfileBar"),
        )
        when (state.loadState) {
            LoadState.LOADING -> Spacer(Modifier.weight(1f))
            LoadState.FAILED ->
                FullScreenError(
                    title = stringResource(R.string.load_failed_title),
                    message = stringResource(R.string.load_failed_message),
                    retryTitle = stringResource(R.string.common_retry),
                    onRetry = { onAction(PetProfileAction.Load) },
                    modifier = Modifier.weight(1f),
                )
            LoadState.LOADED ->
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = Space.screen)
                        .padding(bottom = Space.s28),
                ) {
                    PetProfileForm(state, onAction)
                    if (state.showsMedications) MedicationSection(state, onAction, onMedication)
                    if (state.showsLeaderSection) LeaderSection(state, onAction)
                }
        }
    }
}

@Composable
private fun PetProfileForm(
    state: PetProfileUiState,
    onAction: (PetProfileAction) -> Unit,
) {
    val errorMessage =
        when {
            state.isStarredDuplicate -> stringResource(R.string.pet_error_star_duplicate, state.rejectedName.orEmpty())
            state.isDuplicate -> stringResource(R.string.pet_error_duplicate, state.familyName, state.rejectedNameSubject)
            else -> state.name.visibleError?.let { stringResource(it.nameMessage) }
        }
    Spacer(Modifier.height(Space.s12))
    FieldLabel(R.string.pet_species_label)
    val dog = stringResource(R.string.pet_species_dog)
    val cat = stringResource(R.string.pet_species_cat)
    val speciesItems = remember(dog, cat) { listOf(SegmentedItem(PetSpecies.DOG, dog), SegmentedItem(PetSpecies.CAT, cat)) }
    Segmented(
        items = speciesItems,
        selection = state.species,
        onSelect = { onAction(PetProfileAction.SelectSpecies(it)) },
        modifier = Modifier.padding(bottom = Space.s14),
        enabled = !state.isReadOnly,
    )
    FieldLabel(R.string.pet_icon_label)
    PetIconRow(
        species = state.species,
        icons = state.icons,
        selection = state.selectedIcon,
        onSelect = { onAction(PetProfileAction.SelectIcon(it)) },
        modifier = Modifier.padding(bottom = Space.s8),
        enabled = !state.isReadOnly,
    )
    AppTextField(
        value = state.name.text,
        onValueChange = { onAction(PetProfileAction.ChangeName(it)) },
        label = stringResource(R.string.pet_name_label),
        error = errorMessage,
        limit = state.name.maxLength,
        count = state.name.count,
        readOnly = state.isReadOnly,
        modifier = Modifier.testTag("PetNameField"),
    )
}

@Composable
private fun MedicationSection(
    state: PetProfileUiState,
    onAction: (PetProfileAction) -> Unit,
    onMedication: (String) -> Unit,
) {
    val colors = YakTheme.colors
    PetSectionTitle(stringResource(R.string.pet_profile_meds_title, state.nameSubject))
    val rows = state.medications.items
    rows.forEachIndexed { index, row ->
        val title: String
        val subtitle: String?
        when (row) {
            is PetMedicationRow.Medicine -> {
                title = row.title
                subtitle = row.schedule
            }
            is PetMedicationRow.More -> {
                title = stringResource(R.string.pet_profile_meds_more, row.name, row.count)
                subtitle = null
            }
        }
        ListRow(
            title = title,
            subtitle = subtitle,
            showsDivider = index != rows.lastIndex,
            onClick = {
                when (row) {
                    is PetMedicationRow.Medicine -> onMedication(row.medicationId)
                    is PetMedicationRow.More -> onAction(PetProfileAction.ExpandMedications)
                }
            },
            leading = { RowIcon(AppIcons.pill, colors.accent) },
            modifier = Modifier.testTag("PetMedRow-${row.id}"),
        )
    }
}

@Composable
private fun LeaderSection(
    state: PetProfileUiState,
    onAction: (PetProfileAction) -> Unit,
) {
    val colors = YakTheme.colors
    val species = state.pet?.species ?: return
    PetSectionTitle(stringResource(R.string.pet_leader_only))
    ListRow(
        title = stringResource(R.string.pet_star_action, stringResource(species.displayName)),
        subtitle = stringResource(R.string.pet_star_note),
        onClick = { onAction(PetProfileAction.StarTapped) },
        leading = { RowIcon(AppIcons.star, colors.sub) },
        modifier = Modifier.testTag("PetStarRow"),
    )
    val tint = if (state.canDelete) colors.miss else colors.hint
    ListRow(
        title = stringResource(R.string.pet_delete),
        titleColor = tint,
        subtitle = if (state.canDelete) null else stringResource(R.string.pet_delete_blocked_note),
        showsChevron = state.canDelete,
        showsDivider = false,
        onClick = { onAction(PetProfileAction.DeleteTapped) },
        leading = { RowIcon(AppIcons.trash, tint) },
        modifier = Modifier.testTag("PetDeleteRow"),
    )
}

@Composable
private fun PetSectionTitle(text: String) {
    Text(
        text = text,
        style = AppType.sectionTitle,
        color = YakTheme.colors.text,
        modifier = Modifier.padding(top = Space.s20, bottom = Space.s4).semantics { heading() },
    )
}

@get:StringRes
internal val PetSpecies.displayName: Int
    get() =
        when (this) {
            PetSpecies.DOG -> R.string.pet_species_dog
            PetSpecies.CAT -> R.string.pet_species_cat
        }

/** Z2의 반려동물 다이얼로그 (10-exceptions 3절·7절). */
@Composable
internal fun PetProfileDialogHost(
    state: PetProfileUiState,
    onAction: (PetProfileAction) -> Unit,
) {
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState(onAction)
    // 다시 시도가 같은 프레임에 다시 실패하면 다이얼로그 값이 그대로다. 누를 때마다 새로 만들어야 버튼을 다시 받는다.
    var attempt by remember { mutableIntStateOf(0) }
    val content =
        remember(state.dialog, state.pet, resources, attempt) {
            val dialog = state.dialog ?: return@remember null
            val pet = state.pet ?: return@remember null
            val species = resources.getString(pet.species.displayName)
            val cancel =
                AppDialogButton(resources.getString(R.string.common_cancel), ButtonKind.Secondary) {
                    currentOnAction(PetProfileAction.DismissDialog)
                }
            when (dialog) {
                PetProfileDialog.CONFIRM_STAR ->
                    AppDialogContent(
                        title = resources.getString(R.string.pet_star_title, state.nameObject, species),
                        message = resources.getString(R.string.pet_star_message, pet.name),
                        icon =
                            PetIcon.entries
                                .firstOrNull { it.name.equals(pet.icon, ignoreCase = true) }
                                ?.let(AppDialogIcon::Pet),
                        actions =
                            AppDialogActions.Pair(
                                cancel = cancel,
                                confirm =
                                    AppDialogButton(resources.getString(R.string.pet_star_confirm), ButtonKind.Dark) {
                                        currentOnAction(PetProfileAction.ConfirmStar)
                                    },
                            ),
                    )
                PetProfileDialog.CONFIRM_DELETE ->
                    AppDialogContent(
                        title = resources.getString(R.string.pet_delete_title, state.nameObject),
                        message = resources.getString(R.string.pet_delete_message),
                        actions =
                            AppDialogActions.Pair(
                                cancel = cancel,
                                confirm =
                                    AppDialogButton(resources.getString(R.string.pet_delete), ButtonKind.DangerSolid) {
                                        currentOnAction(PetProfileAction.ConfirmDelete)
                                    },
                            ),
                    )
                PetProfileDialog.CANNOT_DELETE ->
                    AppDialogContent(
                        title = resources.getString(R.string.pet_cannot_delete_title),
                        message = resources.getString(R.string.pet_cannot_delete_message, pet.name, species),
                        actions =
                            AppDialogActions.Single(
                                AppDialogButton(resources.getString(R.string.common_ok), ButtonKind.Primary) {
                                    currentOnAction(PetProfileAction.DismissDialog)
                                },
                            ),
                    )
                PetProfileDialog.SAVE_FAILURE ->
                    saveFailureContent(
                        title = resources.getString(R.string.save_failed_title),
                        message = resources.getString(R.string.save_failed_message),
                        close = resources.getString(DesignR.string.common_close),
                        retry = resources.getString(R.string.common_retry),
                    ) {
                        attempt++
                        currentOnAction(PetProfileAction.RetrySave)
                    }
            }
        }
    // 어느 버튼이든 먼저 다이얼로그를 지운다. 확인과 다시 시도는 다이얼로그 값에 기대지 않는다.
    AppDialog(content = content, onDismiss = { currentOnAction(PetProfileAction.DismissDialog) })
}

@Composable
private fun PetProfilePreview(darkTheme: Boolean) {
    val pet = Pet("pet-kongi", "family", PetSpecies.DOG, "콩이", "dog1", starredAt = null)
    val state =
        PetProfileUiState(
            familyName = "콩이네",
            loadState = LoadState.LOADED,
            pet = pet,
            selectedIcon = "dog1",
            name = NameFieldState("콩이"),
            medications =
                PetMedicationRows(
                    listOf(
                        PetMedicationRow.Medicine("rx", "med", "심장약", "매일 오전 8:00 1정 · 오후 8:00 0.5정"),
                        PetMedicationRow.More("관절 영양제", 1),
                    ),
                ),
            isLeader = true,
        )
    YakTheme(darkTheme = darkTheme) { PetProfileContent(state, {}, {}, {}) }
}

@Preview(name = "화이트")
@Composable
private fun PetProfileLightPreview() = PetProfilePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun PetProfileDarkPreview() = PetProfilePreview(darkTheme = true)
