package app.yakmeogeotgae.feature.family

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Radius
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.designsystem.component.MascotRefresh
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.SkeletonList
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.feature.alerts.ReloadEffect
import app.yakmeogeotgae.gallery.GalleryEntry

/**
 * App-5-Family, App-5-FamilyNew, App-5-FamilyMember. 가족장만 초대 코드와 관리 줄을 본다(FAM-9). iOS `FamilyScreen`과 같다.
 * 시트와 다이얼로그는 탭 바 위를 덮는 창에 그린다. 화면이 보일 때마다(탭을 열 때, 앱이 앞으로 올 때,
 * 쌓은 화면에서 돌아올 때) 다시 불러온다(AC-24).
 */
@Composable
fun FamilyScreen(
    family: Family,
    onFamilyTap: () -> Unit,
    onBlocked: () -> Unit,
    onPetRegister: () -> Unit,
    onRename: () -> Unit,
    onSettings: () -> Unit,
    onPet: (String) -> Unit,
    onStarPets: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FamilyViewModel =
        hiltViewModel<FamilyViewModel, FamilyViewModel.Factory>(key = "family-tab-${family.id}") { it.create(family) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ReloadEffect { viewModel.onAction(FamilyAction.Load) }
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(FamilyAction.Load)
        onStopOrDispose {}
    }
    // 이름을 바꿔도 이 뷰모델은 그대로라 새 이름을 알려 준다(#65 AC-3).
    LaunchedEffect(viewModel, family.name) { viewModel.onAction(FamilyAction.FamilyRenamed(family.name)) }
    FamilyToastEffect(toast = state.toast, onAction = viewModel::onAction)
    FamilyContent(
        state = state,
        onAction = viewModel::onAction,
        onFamilyTap = onFamilyTap,
        onBlocked = onBlocked,
        onPetRegister = onPetRegister,
        onRename = onRename,
        onSettings = onSettings,
        onPet = onPet,
        onStarPets = onStarPets,
        modifier = modifier,
    )
    // 시트가 닫히며 내려가는 동안에도 마지막 내용을 그린다. 상태가 아닌 보관함이라 써도 다시 그리지 않는다.
    val lastMenu = remember { MenuHolder() }
    state.menu?.let { lastMenu.item = it }
    AppSheet(isPresented = state.menu != null, onDismiss = { viewModel.onAction(FamilyAction.CloseMenu) }) {
        lastMenu.item?.let { menu ->
            MemberMenuSheet(
                item = menu,
                familyName = state.familyName,
                onKick = { viewModel.onAction(FamilyAction.RequestKick) },
                onClose = { viewModel.onAction(FamilyAction.CloseMenu) },
            )
        }
    }
    FamilyDialogHost(dialog = state.dialog, onAction = viewModel::onAction)
}

private class MenuHolder {
    var item: MemberMenuItem? = null
}

/** 뷰모델이 정한 토스트를 띄우고 띄웠다고 알린다. */
@Composable
private fun FamilyToastEffect(
    toast: FamilyTabToast?,
    onAction: (FamilyAction) -> Unit,
) {
    val toastState = LocalToastState.current
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(toast) {
        val shown = toast ?: return@LaunchedEffect
        toastState?.show(shown.toItem(resources) { currentOnAction(FamilyAction.RetryLastAction) })
        currentOnAction(FamilyAction.ToastShown(shown.id))
    }
}

/** 토스트 문구(10-exceptions 2절, 7절). 실패는 `다시 시도`가 붙는다. */
internal fun FamilyTabToast.toItem(
    resources: android.content.res.Resources,
    onRetry: () -> Unit,
): AppToastItem =
    when (val message = message) {
        FamilyTabToastMessage.Copied -> AppToastItem(AppIcons.check, resources.getString(R.string.family_tab_invite_copied))
        is FamilyTabToastMessage.Kicked -> AppToastItem(AppIcons.check, resources.getString(R.string.kick_done_toast, message.nameObject))
        // 다시 시도가 없는 토스트는 iOS처럼 check다(#35 리뷰).
        FamilyTabToastMessage.Forbidden -> AppToastItem(AppIcons.check, resources.getString(R.string.error_forbidden_toast))
        FamilyTabToastMessage.Offline ->
            AppToastItem(
                AppIcons.cloudOff,
                resources.getString(R.string.error_offline_toast),
                AppToastAction(resources.getString(R.string.common_retry), handler = onRetry),
            )
    }

@Composable
fun FamilyContent(
    state: FamilyUiState,
    onAction: (FamilyAction) -> Unit,
    onFamilyTap: () -> Unit,
    onBlocked: () -> Unit,
    onPetRegister: () -> Unit,
    modifier: Modifier = Modifier,
    onRename: () -> Unit = {},
    onSettings: () -> Unit = {},
    onPet: (String) -> Unit = {},
    onStarPets: () -> Unit = {},
) {
    Column(
        modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            // 상태 바 여백은 탭 화면의 Scaffold가 준다.
            .testTag("FamilyScreen"),
    ) {
        FamilyHeader(name = state.familyName, onFamilyTap = onFamilyTap, onSettings = onSettings)
        Crossfade(
            targetState = state.loadState,
            modifier = Modifier.weight(1f),
            animationSpec = Motion.resolve(Motion.enter(ComponentMotion.CONTENT_FADE), rememberReduceMotion()),
            label = "familyPhase",
        ) { loadState ->
            when (loadState) {
                LoadState.LOADING -> SkeletonList()
                LoadState.FAILED ->
                    FullScreenError(
                        title = stringResource(R.string.load_failed_title),
                        message = stringResource(R.string.load_failed_message),
                        retryTitle = stringResource(R.string.common_retry),
                        onRetry = { onAction(FamilyAction.Load) },
                    )
                LoadState.LOADED ->
                    MascotRefresh(state.refresh, { onAction(FamilyAction.Refresh) }) {
                        FamilyLoaded(state, onAction, onBlocked, onRename, onPetRegister, onPet, onStarPets, Modifier.fillMaxSize())
                    }
            }
        }
    }
}

/** 가족 이름과 아래 화살표, 오른쪽 톱니바퀴(App-5-Family). */
@Composable
private fun FamilyHeader(
    name: String,
    onFamilyTap: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val hint = stringResource(R.string.family_switch_open_hint)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.topBar)
            .padding(start = Space.screen, end = Space.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .heightIn(min = Sizes.touch)
                .pressScale(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onFamilyTap)
                .semantics(mergeDescendants = true) {
                    onClick(label = hint) {
                        onFamilyTap()
                        true
                    }
                }.testTag("FamilyTabName"),
            horizontalArrangement = Arrangement.spacedBy(Space.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = name, style = AppType.sheetTitle, color = colors.text)
            Icon(painterResource(AppIcons.chevD), contentDescription = null, tint = colors.text, modifier = Modifier.size(Sizes.iconButton))
        }
        Spacer(Modifier.weight(1f))
        val settingsSource = remember { MutableInteractionSource() }
        // 디버그 빌드만: 길게 누르면 부품 갤러리가 열린다(#14 AC-1).
        GalleryEntry(
            onClick = onSettings,
            interactionSource = settingsSource,
            modifier = Modifier.size(Sizes.touch).pressScale(settingsSource),
        ) {
            Icon(
                painterResource(AppIcons.gear),
                contentDescription = stringResource(R.string.family_start_settings),
                tint = colors.sub,
                modifier = Modifier.size(Sizes.icon),
            )
        }
    }
}

@Composable
private fun FamilyLoaded(
    state: FamilyUiState,
    onAction: (FamilyAction) -> Unit,
    onBlocked: () -> Unit,
    onRename: () -> Unit,
    onPetRegister: () -> Unit,
    onPet: (String) -> Unit,
    onStarPets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .padding(bottom = Space.s28),
    ) {
        InviteCard(
            invite = state.invite,
            isCreating = state.isCreatingInvite,
            onAction = onAction,
            modifier = Modifier.padding(vertical = Space.s8),
        )
        SectionTitle(stringResource(R.string.family_tab_members_title, state.members.items.size))
        val members = state.members.items
        members.forEachIndexed { index, item ->
            MemberRow(
                item = item,
                showsDivider = index != members.lastIndex,
                isBusy = state.isRemoving,
                onMenu = { onAction(FamilyAction.OpenMenu(item.member)) },
            )
        }
        PetSection(
            pets = state.pets,
            showsDivider = !state.isLeader,
            onAdd = onPetRegister,
            onPet = onPet,
            modifier = Modifier.padding(top = Space.s12),
        )
        if (state.isLeader) SectionTitle(stringResource(R.string.family_tab_more), Modifier.padding(top = Space.s12))
        ListRow(
            title = stringResource(R.string.family_tab_star),
            subtitle = stringResource(R.string.family_tab_star_count, state.starredCount),
            showsDivider = state.isLeader,
            onClick = onStarPets,
            leading = { RowIcon(AppIcons.star, colors.sub) },
            modifier = Modifier.testTag("FamilyStarRow"),
        )
        if (state.isLeader) {
            LeaderRows(
                bannedCount = state.bannedCount,
                onBlocked = onBlocked,
                onRename = onRename,
                onDelete = { onAction(FamilyAction.RequestDelete) },
            )
        }
    }
}

/** 섹션 제목 17/800 (14-components 8절). */
@Composable
private fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = AppType.sectionTitle,
        color = YakTheme.colors.text,
        modifier = modifier.padding(vertical = Space.s4).semantics { heading() },
    )
}

/** 줄 왼쪽의 그림 아이콘. 아바타 자리 대신 아이콘만 둔다(App-5-Family 더 보기). */
@Composable
internal fun RowIcon(
    @DrawableRes icon: Int,
    color: Color,
) {
    Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(Sizes.icon))
}

/** 구성원 한 줄. 이름 바로 뒤에 가족장 배지, 가족장에게는 오른쪽 `⋯`(App-5-Family). */
@Composable
private fun MemberRow(
    item: FamilyMemberItem,
    showsDivider: Boolean,
    isBusy: Boolean,
    onMenu: () -> Unit,
) {
    val colors = YakTheme.colors
    val line = colors.line
    val icon = remember(item.member.icon) { memberIcon(item.member.icon) }
    val title = if (item.isMe) stringResource(R.string.family_tab_me_suffix, item.name) else item.name
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .drawBehind {
                if (showsDivider) {
                    val stroke = Strokes.card.toPx()
                    drawLine(line, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
                }
            }.padding(vertical = Space.rowVertical)
            .testTag("MemberRow-${item.id}"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(icon = icon, size = Sizes.petAvatarRow)
        // 글자가 커지면 배지가 이름 아래로 내려간다.
        FlowRow(
            Modifier.weight(1f).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Space.s8),
            verticalArrangement = Arrangement.spacedBy(Space.s4),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, style = AppType.rowTitle, color = colors.text)
            if (item.member.leader) {
                StatusBadge(stringResource(R.string.family_tab_leader), StatusBadgeKind.Accent, icon = AppIcons.crown)
            }
        }
        if (item.showsMenu) {
            val interactionSource = remember { MutableInteractionSource() }
            val label = stringResource(R.string.family_tab_member_menu, item.name)
            Box(
                Modifier
                    .size(Sizes.touch)
                    .pressScale(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = !isBusy,
                        role = Role.Button,
                        onClick = onMenu,
                    ).semantics { contentDescription = label }
                    .testTag("MemberMenu-${item.id}"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(AppIcons.more), contentDescription = null, tint = colors.hint, modifier = Modifier.size(Sizes.icon))
            }
        }
    }
}

/** 반려동물 목록. 없으면 점선 카드(App-5-FamilyNew). */
@Composable
private fun PetSection(
    pets: FamilyPetItems,
    showsDivider: Boolean,
    onAdd: () -> Unit,
    onPet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.family_tab_pets_title), Modifier.weight(1f))
            if (pets.items.isNotEmpty()) {
                val interactionSource = remember { MutableInteractionSource() }
                Row(
                    Modifier
                        .heightIn(min = Sizes.touch)
                        .pressScale(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onAdd)
                        .testTag("FamilyPetAdd"),
                    horizontalArrangement = Arrangement.spacedBy(Space.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(AppIcons.plus),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(Sizes.iconBadge),
                    )
                    Text(stringResource(R.string.family_tab_pet_add), style = AppType.label, color = colors.accent)
                }
            }
        }
        if (pets.items.isEmpty()) {
            val line = colors.line
            EmptyState(
                title = stringResource(R.string.family_tab_pets_empty),
                actionTitle = stringResource(R.string.family_tab_pets_empty_action),
                onAction = onAdd,
                modifier =
                    Modifier
                        .padding(top = Space.s8)
                        .drawBehind {
                            val stroke = Strokes.outline.toPx()
                            val dash = Space.s6.toPx()
                            drawRoundRect(
                                color = line,
                                topLeft = Offset(stroke / 2, stroke / 2),
                                size = size.copy(width = size.width - stroke, height = size.height - stroke),
                                cornerRadius =
                                    androidx.compose.ui.geometry
                                        .CornerRadius(Radius.card.toPx()),
                                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                            )
                        }.padding(Space.s20)
                        .testTag("FamilyPetEmpty"),
            )
        } else {
            pets.items.forEachIndexed { index, item ->
                PetRow(item = item, showsDivider = showsDivider || index != pets.items.lastIndex, onClick = { onPet(item.id) })
            }
        }
    }
}

@Composable
private fun PetRow(
    item: FamilyPetItem,
    showsDivider: Boolean,
    onClick: () -> Unit,
) {
    val species = stringResource(if (item.species == PetSpecies.CAT) R.string.pet_species_cat else R.string.pet_species_dog)
    val icon = remember(item.icon) { petIcon(item.icon) }
    ListRow(
        title = item.name,
        subtitle = stringResource(R.string.family_tab_pet_subtitle, species, item.medicationCount),
        showsDivider = showsDivider,
        onClick = onClick,
        leading = { PetAvatar(icon = icon) },
        modifier = Modifier.testTag("FamilyPetRow-${item.id}"),
    )
}

/** 가족장만 보는 줄: 내보낸 사람, 가족 이름 바꾸기, 가족 삭제. */
@Composable
private fun LeaderRows(
    bannedCount: Int,
    onBlocked: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = YakTheme.colors
    ListRow(
        title = stringResource(R.string.family_tab_blocked),
        subtitle = stringResource(R.string.family_tab_blocked_count, bannedCount),
        onClick = onBlocked,
        leading = { RowIcon(AppIcons.lock, colors.sub) },
        modifier = Modifier.testTag("FamilyBlockedRow"),
    )
    ListRow(
        title = stringResource(R.string.family_tab_rename),
        onClick = onRename,
        leading = { RowIcon(AppIcons.edit, colors.sub) },
        modifier = Modifier.testTag("FamilyRenameRow"),
    )
    ListRow(
        title = stringResource(R.string.family_tab_delete),
        titleColor = colors.miss,
        subtitle = stringResource(R.string.family_tab_delete_note),
        showsDivider = false,
        onClick = onDelete,
        leading = { RowIcon(AppIcons.trash, colors.miss) },
        modifier = Modifier.testTag("FamilyDeleteRow"),
    )
}

/** 서버의 아이콘 이름(`cloud`)을 그림으로 바꾼다. 모르는 이름이면 기본 그림이다. */
internal fun memberIcon(code: String?): MemberIcon? = MemberIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }

internal fun petIcon(code: String): PetIcon = PetIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: PetIcon.Dog1

@Composable
private fun FamilyContentPreview(darkTheme: Boolean) {
    val members =
        listOf(
            FamilyMember("member-taepung", "태풍", "cloud", leader = true, joinedAt = null),
            FamilyMember("member-sister", "누나", "sun", leader = false, joinedAt = null),
            FamilyMember("member-dad", "아빠", "leaf", leader = false, joinedAt = null),
        )
    val state =
        FamilyUiState(
            familyName = "콩이네",
            loadState = LoadState.LOADED,
            isLeader = true,
            invite =
                InviteCardState.Code(
                    "K7Q2MX",
                    app.yakmeogeotgae.core.domain.family.InviteRemaining
                        .HoursAndMinutes(23, 12),
                ),
            members = FamilyMemberItems(members.mapIndexed { i, m -> FamilyMemberItem(m, m.nickname.orEmpty(), i == 0, i != 0) }),
            pets = FamilyPetItems(listOf(FamilyPetItem("pet-kong", "콩이", "dog1", PetSpecies.DOG, 3))),
            starredCount = 1,
            bannedCount = 1,
        )
    YakTheme(darkTheme = darkTheme) {
        FamilyContent(state = state, onAction = {}, onFamilyTap = {}, onBlocked = {}, onPetRegister = {})
    }
}

@Preview(name = "화이트")
@Composable
private fun FamilyScreenLightPreview() = FamilyContentPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun FamilyScreenDarkPreview() = FamilyContentPreview(darkTheme = true)
