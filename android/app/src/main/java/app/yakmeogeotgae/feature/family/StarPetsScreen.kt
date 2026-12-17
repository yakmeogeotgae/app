package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppDialogIcon
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import java.time.LocalDate

/** G7-StarPets. 별이 된 아이들의 프로필, 지난 기록(#97), 되돌리기(PET-7, PET-10). iOS `StarPetsScreen`과 같다. */
@Composable
fun StarPetsScreen(
    family: Family,
    onBack: () -> Unit,
    onPet: (String) -> Unit,
    viewModel: StarPetsViewModel =
        hiltViewModel<StarPetsViewModel, StarPetsViewModel.Factory>(key = "star-${family.id}") { it.create(family) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(StarPetsAction.Load)
        onStopOrDispose {}
    }
    val currentOnAction by rememberUpdatedState<(StarPetsAction) -> Unit>(viewModel::onAction)
    PetToastEffect(
        toast = state.toast,
        onRetry = { currentOnAction(StarPetsAction.RetryLastAction) },
        onShown = { currentOnAction(StarPetsAction.ToastShown(it)) },
    )
    StarPetsContent(state = state, onAction = viewModel::onAction, onBack = onBack, onPet = onPet)
    RestoreDialogHost(target = state.restoreTarget, onAction = viewModel::onAction)
}

@Composable
fun StarPetsContent(
    state: StarPetsUiState,
    onAction: (StarPetsAction) -> Unit,
    onBack: () -> Unit,
    onPet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("StarPetsScreen"),
    ) {
        AppTopBar(title = stringResource(R.string.family_tab_star), onLeading = onBack, modifier = Modifier.testTag("StarPetsBar"))
        when (state.loadState) {
            LoadState.LOADING -> Spacer(Modifier.weight(1f))
            LoadState.FAILED ->
                FullScreenError(
                    title = stringResource(R.string.load_failed_title),
                    message = stringResource(R.string.load_failed_message),
                    retryTitle = stringResource(R.string.common_retry),
                    onRetry = { onAction(StarPetsAction.Load) },
                    modifier = Modifier.weight(1f),
                )
            LoadState.LOADED ->
                if (state.items.items.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        EmptyState(title = stringResource(R.string.star_pets_empty), mood = MascotMood.Sleep)
                    }
                } else {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = Space.screen)
                            .padding(bottom = Space.s28),
                        verticalArrangement = Arrangement.spacedBy(Space.s12),
                    ) {
                        Text(
                            stringResource(R.string.star_pets_message),
                            style = AppType.sub14,
                            color = colors.sub,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = Space.s12),
                        )
                        state.items.items.forEach { item ->
                            StarPetCard(
                                item = item,
                                isLeader = state.isLeader,
                                isBusy = state.isBusy,
                                onOpen = { onPet(item.id) },
                                onRestore = { onAction(StarPetsAction.RequestRestore(item)) },
                            )
                        }
                        Text(stringResource(R.string.star_pets_note), style = AppType.waitNote, color = colors.hint)
                    }
                }
        }
    }
}

@Composable
private fun StarPetCard(
    item: StarPetItem,
    isLeader: Boolean,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onRestore: () -> Unit,
) {
    val species = stringResource(item.pet.species.displayName)
    val subtitle =
        item.starredOn?.let { stringResource(R.string.star_pets_date, it.monthValue, it.dayOfMonth, species) }
            ?: stringResource(R.string.star_pets_gone, species)
    val icon = remember(item.pet.icon) { petIcon(item.pet.icon) }
    AppCard {
        ListRow(
            title = item.pet.name,
            subtitle = subtitle,
            showsDivider = false,
            onClick = onOpen,
            leading = { PetAvatar(icon = icon) },
            modifier = Modifier.testTag("StarPetRow-${item.id}"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
            // 지난 기록 화면은 #97에서 만든다. 그 전에는 누를 것이 없다.
            AppButton(
                text = stringResource(R.string.star_pets_history),
                onClick = {},
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                modifier = Modifier.weight(1f),
            )
            if (isLeader) {
                AppButton(
                    text = stringResource(R.string.star_pets_restore),
                    onClick = onRestore,
                    kind = ButtonKind.Ghost,
                    size = ButtonSize.Small,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).testTag("StarPetRestore-${item.id}"),
                )
            }
        }
    }
}

/** Z2 되돌리기 (10-exceptions 3절). */
@Composable
private fun RestoreDialogHost(
    target: StarPetItem?,
    onAction: (StarPetsAction) -> Unit,
) {
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState(onAction)
    val content =
        remember(target, resources) {
            target?.let {
                AppDialogContent(
                    title = resources.getString(R.string.star_pets_restore_title, it.nameObject),
                    message = resources.getString(R.string.star_pets_restore_message, it.nameSubject),
                    icon = AppDialogIcon.Pet(petIcon(it.pet.icon)),
                    actions =
                        AppDialogActions.Pair(
                            cancel =
                                AppDialogButton(resources.getString(R.string.common_cancel), ButtonKind.Secondary) {
                                    currentOnAction(StarPetsAction.DismissDialog)
                                },
                            confirm =
                                AppDialogButton(resources.getString(R.string.star_pets_restore), ButtonKind.Primary) {
                                    currentOnAction(StarPetsAction.ConfirmRestore)
                                },
                        ),
                )
            }
        }
    // 확인보다 먼저 닫으면 되돌릴 대상이 사라진다. 버튼마다 뷰모델이 지운다.
    AppDialog(content = content, onDismiss = {})
}

@Composable
private fun StarPetsPreview(darkTheme: Boolean) {
    val choco = Pet("pet-choco", "family", PetSpecies.DOG, "초코", "dog3", starredAt = null)
    val state =
        StarPetsUiState(
            loadState = LoadState.LOADED,
            items = StarPetItems(listOf(StarPetItem(choco, LocalDate.of(2026, 10, 20)))),
            isLeader = true,
        )
    YakTheme(darkTheme = darkTheme) { StarPetsContent(state, {}, {}, {}) }
}

@Preview(name = "화이트")
@Composable
private fun StarPetsLightPreview() = StarPetsPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun StarPetsDarkPreview() = StarPetsPreview(darkTheme = true)
