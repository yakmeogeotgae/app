package app.yakmeogeotgae.feature.medication

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.Segmented
import app.yakmeogeotgae.core.designsystem.component.SegmentedItem
import app.yakmeogeotgae.core.designsystem.component.SkeletonList
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/** D1-MedList. 화면이 보이면 불러오고, 앱이 앞으로 오면 다시 불러온다. */
@Composable
fun MedicationListScreen(
    viewModel: MedicationListViewModel,
    familyName: String,
    onFamilyTap: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(MedicationListAction.Started)
        onStopOrDispose { viewModel.onAction(MedicationListAction.Stopped) }
    }
    MedicationListContent(
        state = state,
        familyName = familyName,
        onAction = viewModel::onAction,
        onFamilyTap = onFamilyTap,
        onAdd = onAdd,
        onOpen = onOpen,
        modifier = modifier,
    )
}

@Composable
fun MedicationListContent(
    state: MedicationListUiState,
    familyName: String,
    onAction: (MedicationListAction) -> Unit,
    onFamilyTap: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .testTag("MedicationListScreen"),
    ) {
        MedicationHeader(familyName, onFamilyTap, onAdd)
        Crossfade(
            targetState = state.phase,
            animationSpec = Motion.resolve(Motion.enter(ComponentMotion.CONTENT_FADE), rememberReduceMotion()),
            label = "medicationPhase",
        ) { phase ->
            when (phase) {
                MedicationPhase.LOADING -> SkeletonList()
                MedicationPhase.FAILED ->
                    FullScreenError(
                        title = stringResource(R.string.today_error_title),
                        message = stringResource(R.string.med_load_failed_message),
                        retryTitle = stringResource(R.string.common_retry),
                        onRetry = { onAction(MedicationListAction.Retry) },
                    )
                MedicationPhase.LOADED -> MedicationList(state, onAction, onAdd, onOpen)
            }
        }
    }
}

/** 가족 이름과 `+` */
@Composable
private fun MedicationHeader(
    familyName: String,
    onFamilyTap: () -> Unit,
    onAdd: () -> Unit,
) {
    val colors = YakTheme.colors
    val nameInteraction = remember { MutableInteractionSource() }
    val addInteraction = remember { MutableInteractionSource() }
    val hint = stringResource(R.string.family_switch_open_hint)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.topBar)
            .padding(horizontal = Space.screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier
                    .heightIn(min = Sizes.touch)
                    .pressScale(nameInteraction)
                    .clickable(interactionSource = nameInteraction, indication = null, role = Role.Button, onClick = onFamilyTap)
                    .semantics(mergeDescendants = true) {
                        onClick(label = hint) {
                            onFamilyTap()
                            true
                        }
                    }.testTag("MedicationFamilyName"),
                horizontalArrangement = Arrangement.spacedBy(Space.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = familyName, style = AppType.sheetTitle, color = colors.text, modifier = Modifier.weight(1f, fill = false))
                Icon(
                    painterResource(AppIcons.chevD),
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(Sizes.iconButton),
                )
            }
        }
        Box(
            Modifier
                .size(Sizes.touch)
                .pressScale(addInteraction)
                .background(colors.tint, AppShapes.field)
                .clickable(interactionSource = addInteraction, indication = null, role = Role.Button, onClick = onAdd)
                .testTag("MedicationAdd"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(AppIcons.plus),
                contentDescription = stringResource(R.string.med_add_title),
                tint = colors.accent,
                modifier = Modifier.size(Sizes.icon),
            )
        }
    }
}

@Composable
private fun MedicationList(
    state: MedicationListUiState,
    onAction: (MedicationListAction) -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = Space.s24),
    ) {
        item(key = "message") {
            Text(
                text = stringResource(R.string.med_list_message),
                style = AppType.sub13_5,
                color = YakTheme.colors.sub,
                modifier = Modifier.padding(top = Space.s4, bottom = Space.s8),
            )
        }
        if (state.totalCount == 0) {
            item(key = "empty") {
                EmptyState(
                    title = stringResource(R.string.med_empty_title),
                    message = stringResource(R.string.med_empty_message),
                    actionTitle = stringResource(R.string.med_empty_action),
                    onAction = onAdd,
                    modifier = Modifier.padding(top = Space.s28),
                )
            }
        } else {
            item(key = "segment") {
                val active = stringResource(R.string.med_segment_active, state.activeCount)
                val all = stringResource(R.string.med_segment_all, state.totalCount)
                val items =
                    remember(active, all) {
                        listOf(SegmentedItem(MedicationSegment.ACTIVE, active), SegmentedItem(MedicationSegment.ALL, all))
                    }
                Segmented(items = items, selection = state.segment, onSelect = { onAction(MedicationListAction.SelectSegment(it)) })
            }
            items(state.items, key = { it.id }) { item -> MedicationRow(item, onOpen) }
        }
    }
}

@Composable
private fun MedicationRow(
    item: MedicationItem,
    onOpen: (String) -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button) { onOpen(item.id) }
            .testTag("MedicationRow-${item.id}"),
    ) {
        Column(Modifier.padding(vertical = Space.rowVertical), verticalArrangement = Arrangement.spacedBy(Space.s10)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s12), verticalAlignment = Alignment.CenterVertically) {
                Text(text = item.name, style = AppType.listTitle, color = colors.text, modifier = Modifier.weight(1f))
                StatusBadge(item.unit, StatusBadgeKind.Neutral)
                Icon(
                    painterResource(AppIcons.chevR),
                    contentDescription = null,
                    tint = colors.hint,
                    modifier = Modifier.size(Sizes.iconButton),
                )
            }
            if (item.lines.isEmpty()) {
                SummaryLine(stringResource(R.string.med_not_prescribed)) {
                    Icon(
                        painterResource(AppIcons.pill),
                        contentDescription = null,
                        tint = colors.hint,
                        modifier = Modifier.size(Sizes.iconButton),
                    )
                }
            }
            item.lines.forEach { line ->
                SummaryLine(line.text) {
                    petIcon(line.petIcon)?.let { PetAvatar(icon = it, size = Sizes.icon) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(Strokes.card).background(colors.line))
    }
}

@Composable
private fun SummaryLine(
    text: String,
    icon: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s10), verticalAlignment = Alignment.CenterVertically) {
        icon()
        Text(text = text, style = AppType.sub13_5, color = YakTheme.colors.sub)
    }
}

/** 반려동물 아이콘 코드의 그림. 모르는 코드는 그리지 않는다. */
internal fun petIcon(code: String): PetIcon? = PetIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }

private val previewState =
    MedicationListUiState(
        phase = MedicationPhase.LOADED,
        items =
            listOf(
                MedicationItem("1", "심장약", "정", listOf(MedicationItem.PetLine("1", "dog1", "콩이 · 매일 오전 8:00, 오후 8:00"))),
                MedicationItem("2", "아포퀠 5.4mg", "정", emptyList()),
            ),
        activeCount = 1,
        totalCount = 2,
    )

@Preview(name = "화이트")
@Composable
private fun MedicationListScreenLightPreview() {
    YakTheme(darkTheme = false) { MedicationListContent(previewState, "콩이네", {}, {}, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun MedicationListScreenDarkPreview() {
    YakTheme(darkTheme = true) { MedicationListContent(previewState, "콩이네", {}, {}, {}, {}) }
}
