package app.yakmeogeotgae.feature.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.StatusBarIcons
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.DoneFold
import app.yakmeogeotgae.core.designsystem.component.DoseRow
import app.yakmeogeotgae.core.designsystem.component.DoseRowEffect
import app.yakmeogeotgae.core.designsystem.component.DoseRowItem
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.designsystem.component.MascotRefresh
import app.yakmeogeotgae.core.designsystem.component.SkeletonList
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind
import app.yakmeogeotgae.core.designsystem.component.TimeHeader
import app.yakmeogeotgae.core.designsystem.component.TodayHeader
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.feature.alerts.ReloadEffect

/**
 * 오늘 탭의 화면(App-2-Home, C1, H2, H4, H5). 머리 영역 아래에 놓침 배너, 접힌 줄, 시각 묶음, 내일 새벽 구역이 있다.
 * 화면이 앞에 오면(ON_START) 불러오고 경계 시각마다 다시 불러온다(04 7절). 상태 바 뒤까지 스스로 그린다.
 * 토스트는 뷰모델과 함께 `MainHost`가 띄운다. 오늘 탭을 떠나도 기록 결과의 토스트가 나온다.
 */
@Composable
fun TodayScreen(
    state: TodayUiState,
    onAction: (TodayAction) -> Unit,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
    onAddMedication: () -> Unit = {},
    onRegisterPet: () -> Unit = {},
) {
    ReloadEffect { onAction(TodayAction.RetryLoad) }
    LifecycleStartEffect(state.familyId) {
        onAction(TodayAction.Start)
        onStopOrDispose { onAction(TodayAction.Stop) }
    }
    // 먹였어요를 누른 순간 한 번 울린다. 화면으로 돌아온 것으로는 울리지 않는다(12-motion 3절).
    val haptic = rememberHaptic()
    val initialCelebration = remember(state.familyId) { state.celebration?.id }
    LaunchedEffect(state.celebration?.id) {
        val id = state.celebration?.id
        if (id != null && id != initialCelebration) haptic(Haptic.Success)
    }
    TodayContentView(state, onAction, onFamilyTap, modifier, onAddMedication, onRegisterPet)
}

@Composable
private fun TodayContentView(
    state: TodayUiState,
    onAction: (TodayAction) -> Unit,
    onFamilyTap: () -> Unit,
    modifier: Modifier,
    onAddMedication: () -> Unit = {},
    onRegisterPet: () -> Unit = {},
) {
    val colors = YakTheme.colors
    Box(modifier.fillMaxSize().background(colors.page).testTag("TodayScreen")) {
        // 화이트는 상태 바 뒤가 코랄이라 밝은 아이콘이다. 뼈대와 내용이 겹치는 동안 되돌리지 않게 Crossfade 밖에 하나만 둔다.
        if (!colors.isDark && state.phase != TodayPhase.FAILED) StatusBarIcons(light = true)
        // M11: 뼈대에서 내용으로 0.25초 페이드
        Crossfade(
            targetState = state.phase,
            animationSpec = Motion.resolve(Motion.enter(ComponentMotion.CONTENT_FADE), rememberReduceMotion()),
            label = "todayPhase",
        ) { phase ->
            val content = state.content
            when {
                phase == TodayPhase.FAILED ->
                    FullScreenError(
                        title = stringResource(R.string.today_error_title),
                        message = stringResource(R.string.today_error_message),
                        retryTitle = stringResource(R.string.common_retry),
                        onRetry = { onAction(TodayAction.RetryLoad) },
                    )
                // 가족을 바꾸면 접힌 줄의 펼침 같은 화면 상태를 처음으로 돌린다(spec #21 "AI가 정한 것").
                phase == TodayPhase.LOADED && content != null ->
                    key(state.familyId) { TodayLoaded(state, content, onAction, onFamilyTap, onAddMedication, onRegisterPet) }
                phase == TodayPhase.LOADING -> TodayLoading(state.familyName, onFamilyTap)
            }
        }
    }
}

/** 처음 불러오는 화면(M11). 머리 영역은 가족 이름만 두고 아래에 뼈대를 보인다. */
@Composable
private fun TodayLoading(
    familyName: String,
    onFamilyTap: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TodayHeaderArea {
            TodayHeader(
                familyName = familyName,
                dateText = " ",
                countText = " ",
                statusText = " ",
                progress = 0f,
                mood = MascotMood.Happy,
                onFamilyTap = onFamilyTap,
                familyHint = stringResource(R.string.family_switch_open_hint),
            )
        }
        SkeletonList()
    }
}

@Composable
private fun TodayHeaderArea(header: @Composable () -> Unit) {
    val colors = YakTheme.colors
    Box(Modifier.background(if (colors.isDark) colors.page else colors.accent).statusBarsPadding()) { header() }
}

/** 불러온 뒤의 화면. 머리 영역은 그대로 두고 아래 목록이 스크롤된다. */
@Composable
private fun TodayLoaded(
    state: TodayUiState,
    content: TodayContent,
    onAction: (TodayAction) -> Unit,
    onFamilyTap: () -> Unit,
    onAddMedication: () -> Unit,
    onRegisterPet: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TodayHeaderArea {
            TodayHeader(
                familyName = state.familyName,
                dateText = content.header.dateText,
                countText = content.header.countText,
                statusText = content.header.statusText,
                progress = content.header.progress,
                mood = content.header.mood,
                onFamilyTap = onFamilyTap,
                familyHint = stringResource(R.string.family_switch_open_hint),
            )
        }
        MascotRefresh(state.refresh, { onAction(TodayAction.Refresh) }) {
            TodayList(state, content, onAction, onAddMedication, onRegisterPet)
        }
    }
}

/** 배너, 접힌 줄, 시각 묶음, 내일 새벽, 끝 안내나 빈 상태 */
@Composable
private fun TodayList(
    state: TodayUiState,
    content: TodayContent,
    onAction: (TodayAction) -> Unit,
    onAddMedication: () -> Unit,
    onRegisterPet: () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val row: @Composable (DoseRowItem, Boolean) -> Unit = { item, isLast ->
        DoseRow(
            dose = item,
            onTap = { onAction(TodayAction.RowTapped(item.id)) },
            onGive = { onAction(TodayAction.Give(item.id)) },
            onNudge = { onAction(TodayAction.OpenNudge(item.id)) },
            effect = state.celebration?.takeIf { it.doseId == item.id }?.let { DoseRowEffect(it.id, it.kind) },
        )
        if (!isLast) Box(Modifier.fillMaxWidth().height(Strokes.card).background(YakTheme.colors.line))
    }
    val groupView: @Composable (TodayContent.Group, Modifier) -> Unit = { group, modifier ->
        Column(modifier) {
            TimeHeader(group.title, note = group.missedNote, isMissed = group.missedNote != null)
            group.rows.forEachIndexed { index, item -> key(item.id) { row(item, index == group.rows.lastIndex) } }
        }
    }
    // 누른 푸시의 시각 묶음으로 간다(#43 AC-5). 접힌 묶음과 없는 시각은 그대로다
    val listState = rememberLazyListState()
    LaunchedEffect(state.scrollTarget) {
        val target = state.scrollTarget ?: return@LaunchedEffect
        val index = content.groups.indexOfFirst { it.id == target }
        // 앞의 항목은 배너와, 있으면 접힌 줄이다
        if (index >= 0) listState.scrollToItem(index + 1 + if (content.fold != null) 1 else 0)
        onAction(TodayAction.Scrolled)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("TodayList"),
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, bottom = Space.s24),
    ) {
        // 높이가 0인 첫 항목은 LazyColumn이 지나쳐, 나중에 생긴 배너가 목록 위쪽 밖에 숨는다. 늘 1dp를 남긴다.
        item(key = "banner") { Box(Modifier.heightIn(min = Strokes.card)) { MissedBanner(content.missedBanner, reduceMotion) } }
        content.fold?.let { fold ->
            item(key = "fold") {
                DoneFold(fold.title, fold.detail, Modifier.padding(bottom = Space.s8).testTag("TodayDoneFold")) {
                    Column { fold.groups.forEach { group -> key(group.id) { groupView(group, Modifier) } } }
                }
            }
        }
        items(content.groups, key = { it.id.toEpochMilli() }) { group ->
            groupView(group, moving(reduceMotion))
        }
        content.dawn?.let { dawn ->
            item(key = "dawn") {
                Column(Modifier.testTag("TodayDawn")) {
                    DawnTitle(dawn.dateText)
                    dawn.rows.forEachIndexed { index, item -> key(item.id) { row(item, index == dawn.rows.lastIndex) } }
                    Text(
                        text = stringResource(R.string.today_dawn_note),
                        style = AppType.waitNote,
                        color = YakTheme.colors.hint,
                        modifier = Modifier.padding(top = Space.s4),
                    )
                }
            }
        }
        content.finished?.let { finished -> item(key = "finished") { Finished(finished) } }
        content.empty?.let { empty ->
            item(key = "empty") {
                val noPet = empty == TodayContent.Empty.NO_PET
                EmptyState(
                    title = stringResource(if (noPet) R.string.today_empty_no_pet_title else R.string.today_empty_title),
                    message = stringResource(if (noPet) R.string.today_empty_no_pet_message else R.string.today_empty_message),
                    actionTitle = stringResource(if (noPet) R.string.today_empty_no_pet_action else R.string.today_empty_action),
                    onAction = if (noPet) onRegisterPet else onAddMedication,
                    modifier = Modifier.padding(top = Space.s28),
                )
            }
        }
    }
}

/** 다 챙긴 묶음이 접힌 줄로 모일 때(M7) 남은 묶음이 부드럽게 옮겨 간다. 동작 줄이기면 페이드만 한다. */
private fun LazyItemScope.moving(reduceMotion: Boolean): Modifier =
    Modifier.animateItem(
        fadeInSpec = Motion.resolve(Motion.enter(), reduceMotion),
        placementSpec = if (reduceMotion) null else Motion.enter(Motion.NORMAL),
        fadeOutSpec = Motion.resolve(Motion.exit(), reduceMotion),
    )

/** M8: 놓침 배너는 위에서 높이를 펼치며 나온다. 동작 줄이기면 페이드만 한다(AC-21, AC-22). */
@Composable
private fun MissedBanner(
    banner: String?,
    reduceMotion: Boolean,
) {
    // 사라지는 동안에도 앞의 글자를 보인다.
    var shown by remember { mutableStateOf(banner) }
    if (banner != null) shown = banner
    val fade = Motion.resolve(Motion.enter<Float>(), reduceMotion)
    AnimatedVisibility(
        visible = banner != null,
        enter = if (reduceMotion) fadeIn(fade) else fadeIn(fade) + expandVertically(Motion.enter(Motion.NORMAL)),
        // 접힐 때는 0.2초(12-motion "배너")
        exit =
            fadeOut(Motion.resolve(Motion.exit(), reduceMotion)).let {
                if (reduceMotion) it else it + shrinkVertically(Motion.exit())
            },
    ) {
        InfoBanner(
            text = shown.orEmpty(),
            kind = InfoBannerKind.Miss,
            icon = AppIcons.warn,
            modifier = Modifier.padding(bottom = Space.s8).testTag("TodayMissedBanner"),
        )
    }
}

/** 밤 11시 뒤의 `내일 새벽` 구역의 제목(H5-LateNight) */
@Composable
private fun DawnTitle(dateText: String) {
    Row(
        modifier = Modifier.padding(top = Space.s10),
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.today_dawn_title),
            style = AppType.sectionTitle,
            color = YakTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        StatusBadge(dateText, StatusBadgeKind.Neutral)
    }
}

/** 다 챙긴 날의 끝 안내(H4-AllDone) */
@Composable
private fun Finished(finished: TodayContent.Finished) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = ComponentSize.finishedTop)
                .semantics(mergeDescendants = true) {}
                .testTag("TodayFinished"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s6),
    ) {
        Text(text = finished.title, style = AppType.sheetTitle, color = YakTheme.colors.text, textAlign = TextAlign.Center)
        if (finished.detail != null) {
            Text(text = finished.detail, style = AppType.sub14, color = YakTheme.colors.sub, textAlign = TextAlign.Center)
        }
    }
}

private val previewState =
    TodayUiState(
        familyId = "preview",
        familyName = "콩이네",
        phase = TodayPhase.LOADED,
        content =
            TodayContent(
                header = TodayContent.Header("12월 4일 금요일", "오늘 3/6", "챙겼어요", 0.5f, MascotMood.Happy, 3, 6),
                missedBanner = null,
                fold = null,
                groups = emptyList(),
                dawn = null,
                finished = null,
                empty = null,
            ),
    )

@Preview(name = "화이트")
@Composable
private fun TodayScreenLightPreview() {
    YakTheme(darkTheme = false) { TodayContentView(previewState, {}, {}, Modifier) }
}

@Preview(name = "다크")
@Composable
private fun TodayScreenDarkPreview() {
    YakTheme(darkTheme = true) { TodayContentView(previewState, {}, {}, Modifier) }
}
