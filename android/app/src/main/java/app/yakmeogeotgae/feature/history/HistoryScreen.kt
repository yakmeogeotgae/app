package app.yakmeogeotgae.feature.history

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.DoseRow
import app.yakmeogeotgae.core.designsystem.component.DoseRowItem
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.MascotRefresh
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.SkeletonList
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.feature.alerts.ReloadEffect
import java.time.LocalDate

private const val DAYS_PER_WEEK = 7

/** App-4-History, App-4-HistoryPet. 화면이 보이면 불러오고, 앱이 앞으로 오거나 경계 시각이 되면 다시 불러온다. */
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onAction: (HistoryAction) -> Unit,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ReloadEffect { onAction(HistoryAction.Retry) }
    LifecycleStartEffect(state.familyId) {
        onAction(HistoryAction.Start)
        onStopOrDispose { onAction(HistoryAction.Stop) }
    }
    HistoryContentView(state, onAction, onFamilyTap, modifier)
}

@Composable
private fun HistoryContentView(
    state: HistoryUiState,
    onAction: (HistoryAction) -> Unit,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(YakTheme.colors.page).testTag("HistoryScreen")) {
        FamilyHeader(state.familyName, onFamilyTap)
        Crossfade(
            targetState = state.phase,
            animationSpec = Motion.resolve(Motion.enter(ComponentMotion.CONTENT_FADE), rememberReduceMotion()),
            label = "historyPhase",
        ) { phase ->
            val content = state.content
            when {
                phase == HistoryPhase.FAILED ->
                    FullScreenError(
                        title = stringResource(R.string.today_error_title),
                        message = stringResource(R.string.history_load_failed_message),
                        retryTitle = stringResource(R.string.common_retry),
                        onRetry = { onAction(HistoryAction.Retry) },
                    )
                // 가족을 바꾸면 스크롤 위치를 처음으로 돌린다.
                phase == HistoryPhase.LOADED && content != null ->
                    MascotRefresh(state.refresh, { onAction(HistoryAction.Refresh) }) {
                        key(state.familyId) { HistoryLoaded(content, onAction) }
                    }
                phase == HistoryPhase.LOADING -> SkeletonList()
            }
        }
    }
}

@Composable
private fun FamilyHeader(
    familyName: String,
    onClick: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val hint = stringResource(R.string.family_switch_open_hint)
    Box(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = Sizes.topBar).padding(horizontal = Space.screen),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier =
                Modifier
                    .defaultMinSize(minHeight = Sizes.touch)
                    .pressScale(interactionSource)
                    .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                    // 읽어 주는 행동 이름으로 무엇이 열리는지 알린다(iOS accessibilityHint)
                    .semantics(mergeDescendants = true) {
                        onClick(label = hint) {
                            onClick()
                            true
                        }
                    }.testTag("HistoryFamilyName"),
            horizontalArrangement = Arrangement.spacedBy(Space.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = familyName, style = AppType.sheetTitle, color = colors.text)
            Icon(painterResource(AppIcons.chevD), null, tint = colors.text, modifier = Modifier.size(Sizes.iconButton))
        }
    }
}

/** 화면 전체가 7칸 격자 하나다. 칩, 카드, 목록은 한 줄을 모두 차지한다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryLoaded(
    content: HistoryContent,
    onAction: (HistoryAction) -> Unit,
) {
    val onDay: (LocalDate) -> Unit = { onAction(HistoryAction.SelectDay(it)) }
    val onMonth: (Long) -> Unit = { onAction(HistoryAction.MoveMonth(it)) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(DAYS_PER_WEEK),
        modifier = Modifier.fillMaxSize().testTag("HistoryList"),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = Space.s24),
    ) {
        item(key = "chips", span = { GridItemSpan(maxLineSpan) }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s8)) {
                content.chips.forEach { chip ->
                    ChoiceChip(
                        text = chip.name,
                        isSelected = chip.isSelected,
                        onClick = { onAction(HistoryAction.SelectPet(chip.petId)) },
                        petIcon = chip.icon,
                    )
                }
            }
        }
        content.summary?.let { summary ->
            item(key = "summary", span = { GridItemSpan(maxLineSpan) }) { SummaryCard(summary) }
        }
        historyCalendar(content, onDay, onMonth)
        content.list?.let { list ->
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = list.title,
                    style = AppType.sectionTitle,
                    color = YakTheme.colors.text,
                    modifier = Modifier.padding(top = Space.s20, bottom = Space.s4).semantics { heading() },
                )
            }
            if (list.rows.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        title = stringResource(R.string.history_empty_title),
                        message = stringResource(R.string.history_empty_message),
                        mood = MascotMood.Sleep,
                        modifier = Modifier.padding(top = Space.s16),
                    )
                }
            }
            items(list.rows, key = { "row${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { row ->
                Column {
                    DoseRow(dose = row)
                    if (row.id != list.rows.last().id) {
                        Box(Modifier.fillMaxWidth().height(Strokes.card).background(YakTheme.colors.line))
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: HistoryContent.Summary) {
    val colors = YakTheme.colors
    Row(
        modifier =
            Modifier
                .padding(top = Space.s10)
                .fillMaxWidth()
                .background(colors.soft, AppShapes.card)
                .padding(Space.s16)
                .semantics(mergeDescendants = true) {}
                .testTag("HistorySummary"),
        horizontalArrangement = Arrangement.spacedBy(Space.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PetAvatar(summary.icon)
        Column(verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
            Text(text = summary.title, style = AppType.sectionTitle, color = colors.text)
            Text(text = summary.detail, style = AppType.sub13_5, color = colors.sub)
        }
    }
}

private val previewState =
    HistoryUiState(
        familyId = "preview",
        familyName = "콩이네",
        phase = HistoryPhase.LOADED,
        content =
            HistoryContent(
                chips = listOf(HistoryContent.Chip(null, "전체", null, true), HistoryContent.Chip("k", "콩이", PetIcon.Dog1, false)),
                monthTitle = "2026년 12월",
                leadingBlanks = 2,
                days =
                    (1..31).map {
                        HistoryContent.Day(LocalDate.of(2026, 12, it), null, it == 4, it > 4, "12월 ${it}일")
                    },
                summary = null,
                list =
                    HistoryContent.DayList(
                        "12월 4일 금요일",
                        listOf(DoseRowItem("1", PetIcon.Dog1, "콩이", "심장약 1정", "오전 8:00", DoseRowState.Upcoming)),
                    ),
            ),
    )

@Preview(name = "화이트")
@Composable
private fun HistoryScreenLightPreview() {
    YakTheme(darkTheme = false) { HistoryContentView(previewState, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun HistoryScreenDarkPreview() {
    YakTheme(darkTheme = true) { HistoryContentView(previewState, {}, {}) }
}
