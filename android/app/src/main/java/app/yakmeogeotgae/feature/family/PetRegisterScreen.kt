package app.yakmeogeotgae.feature.family

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarActionStyle
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.Segmented
import app.yakmeogeotgae.core.designsystem.component.SegmentedItem
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.PetSpecies

/**
 * B3-PetRegister. 종류, 아이콘, 이름을 정한다(PET-3, PET-4, PET-8). `나중에 할게요`로 건너뛴다(PET-11).
 * 가족을 만든 직후에 열려 뒤로 가기가 없다(spec #18 "AI가 정한 것").
 */
@Composable
fun PetRegisterScreen(
    family: Family,
    origin: PetRegisterOrigin = PetRegisterOrigin.SETUP,
    onBack: () -> Unit = {},
    viewModel: PetRegisterViewModel =
        hiltViewModel<PetRegisterViewModel, PetRegisterViewModel.Factory>(key = "$origin-${family.id}") { it.create(family, origin) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PetRegisterContent(state = state, onAction = viewModel::onAction, onBack = onBack)
}

@Composable
fun PetRegisterContent(
    state: PetRegisterUiState,
    onAction: (PetRegisterAction) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val colors = YakTheme.colors
    val error = state.error
    val errorMessage =
        when (error) {
            is PetNameError.Duplicate -> stringResource(R.string.pet_error_duplicate, error.familyName, error.nameWithParticle)
            is PetNameError.Field -> stringResource(error.error.nameMessage)
            null -> null
        }
    val nameField = remember { BringIntoViewRequester() }
    // 오류가 나면 칸 아래 오류 줄이 아래 버튼에 가리지 않게 올린다(AC-15)
    LaunchedEffect(errorMessage) { if (errorMessage != null) nameField.bringIntoView() }
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("PetRegisterScreen"),
    ) {
        if (state.showsBack) {
            // 가족 탭에서 열었다(#35 AC-19). 등록하는 중에는 앱 바와 시스템 뒤로 가기 모두 돌아가지 않는다.
            BackHandler(enabled = state.isSubmitting) {}
            AppTopBar(
                title = "",
                onLeading = { if (!state.isSubmitting) onBack() },
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).testTag("PetRegisterBack"),
            )
        } else {
            AppTopBar(
                title = "",
                leading = null,
                actionTitle = stringResource(R.string.pet_register_skip),
                actionStyle = AppTopBarActionStyle.Sub,
                onAction = { onAction(PetRegisterAction.Skip) },
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).testTag("PetRegisterSkip"),
            )
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            PageTitle(
                title = stringResource(R.string.pet_register_title),
                message = stringResource(R.string.pet_register_message),
                modifier = Modifier.padding(top = Space.s16, bottom = Space.s24),
            )
            FieldLabel(R.string.pet_species_label)
            val dog = stringResource(R.string.pet_species_dog)
            val cat = stringResource(R.string.pet_species_cat)
            val speciesItems = remember(dog, cat) { listOf(SegmentedItem(PetSpecies.DOG, dog), SegmentedItem(PetSpecies.CAT, cat)) }
            Segmented(
                items = speciesItems,
                selection = state.species,
                onSelect = { onAction(PetRegisterAction.SelectSpecies(it)) },
                modifier = Modifier.padding(bottom = Space.s14),
            )
            FieldLabel(R.string.pet_icon_label)
            PetIconRow(
                species = state.species,
                icons = state.icons,
                selection = state.selectedIcon,
                onSelect = { onAction(PetRegisterAction.SelectIcon(it)) },
                modifier = Modifier.padding(bottom = Space.s8),
            )
            AppTextField(
                value = state.name.text,
                onValueChange = { onAction(PetRegisterAction.ChangeName(it)) },
                label = stringResource(R.string.pet_name_label),
                error = errorMessage,
                limit = state.name.maxLength,
                count = state.name.count,
                modifier = Modifier.padding(bottom = Space.s16).bringIntoViewRequester(nameField).testTag("PetNameField"),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.pet_register_submit),
                onClick = { onAction(PetRegisterAction.Submit) },
                enabled = state.canSubmit,
                modifier = Modifier.testTag("PetRegisterSubmit"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(PetRegisterAction.DismissSaveFailure) },
        onRetry = { onAction(PetRegisterAction.Retry) },
    )
}

/** 칸 위의 작은 이름(14-components 6절 라벨) */
@Composable
internal fun FieldLabel(
    @StringRes text: Int,
) {
    Text(
        text = stringResource(text),
        style = AppType.label,
        color = YakTheme.colors.sub,
        modifier = Modifier.padding(bottom = Space.s8),
    )
}

/** 반려동물 아이콘 네 개. 고른 아이콘은 accent 링(B3). */
@Composable
internal fun PetIconRow(
    species: PetSpecies,
    icons: List<String>,
    selection: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // 종류가 바뀔 때만 코드에 맞는 그림을 다시 찾는다. 그림이 없는 코드는 뺀다.
    val resolved =
        remember(icons) {
            icons.mapNotNull { code -> PetIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }?.let { code to it } }
        }
    Row(modifier) {
        resolved.forEachIndexed { index, (code, icon) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                PetIconButton(
                    code = code,
                    icon = icon,
                    label = stringResource(species.iconLabel, index + 1),
                    isSelected = selection == code,
                    onSelect = onSelect,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun PetIconButton(
    code: String,
    icon: PetIcon,
    label: String,
    isSelected: Boolean,
    onSelect: (String) -> Unit,
    enabled: Boolean,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Box(
        modifier =
            Modifier
                .pressScale(interactionSource)
                .selectable(
                    selected = isSelected,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                ) {
                    if (!isSelected) haptic(Haptic.Selection)
                    onSelect(code)
                }.then(if (isSelected) Modifier.border(Strokes.avatarRing, colors.accent, CircleShape) else Modifier)
                .padding(FamilyLayout.petIconGap)
                .semantics { contentDescription = label }
                .testTag("PetIcon-$code"),
        contentAlignment = Alignment.Center,
    ) {
        PetAvatar(icon = icon, size = FamilyLayout.petIcon)
    }
}

@get:StringRes
private val PetSpecies.iconLabel: Int
    get() =
        when (this) {
            PetSpecies.DOG -> R.string.pet_icon_dog
            PetSpecies.CAT -> R.string.pet_icon_cat
        }

@Preview(name = "화이트")
@Composable
private fun PetRegisterLightPreview() {
    YakTheme(darkTheme = false) {
        PetRegisterContent(PetRegisterUiState(familyName = "콩이네", selectedIcon = "dog1", name = NameFieldState("콩이")), {})
    }
}

@Preview(name = "다크")
@Composable
private fun PetRegisterDarkPreview() {
    YakTheme(darkTheme = true) {
        PetRegisterContent(
            PetRegisterUiState(familyName = "콩이네", selectedIcon = "dog2", name = NameFieldState("밤"), rejectedName = "밤"),
            {},
        )
    }
}
