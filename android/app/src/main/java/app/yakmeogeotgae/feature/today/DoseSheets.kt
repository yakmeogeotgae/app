package app.yakmeogeotgae.feature.today

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppDialogIcon
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.LARGE_FONT_SCALE
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.LocalRecordingDisabled
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.saveFailureContent
import app.yakmeogeotgae.core.designsystem.R as DesignR

/** 오늘 화면의 시트 넷(R0, R2, 기록 시트, C2)과 다이얼로그. `MainHost`가 탭 바 위에 띄운다. */
@Composable
fun DoseSheetHost(
    state: TodayUiState,
    onAction: (TodayAction) -> Unit,
) {
    // 닫히는 동안에도 마지막 내용을 그린다.
    var shown by remember { mutableStateOf(state.sheet) }
    if (state.sheet != null) shown = state.sheet
    AppSheet(
        isPresented = state.sheet != null,
        onDismiss = { onAction(TodayAction.CloseSheet) },
        // 복용 시트는 손잡이 아래가 12다(R0, R2).
        handleSpacing = Space.s12,
    ) {
        shown?.let { DoseSheetView(it, state.skipReason, state.skipReasonCount, state.canConfirmSkip, state.nudge, onAction) }
    }
    // M6: 서버가 받은 순간 한 번 울린다. 시트가 바로 닫혀도 울린다.
    val haptic = rememberHaptic()
    val sentBefore = remember { state.nudgeSent }
    LaunchedEffect(state.nudgeSent) {
        if (state.nudgeSent != null && state.nudgeSent != sentBefore) haptic(Haptic.Light)
    }
    val request = state.dialog
    val content = dialogContent(request, onAction)
    AppDialog(content = content, onDismiss = { onAction(TodayAction.CloseDialog) })
}

/** 화면에 띄울 다이얼로그 값. 요청이 같으면 같은 객체를 돌려줘 두 번 눌리지 않는다. */
@Composable
private fun dialogContent(
    request: TodayDialogRequest?,
    onAction: (TodayAction) -> Unit,
): AppDialogContent? {
    val ok = stringResource(R.string.common_ok)
    val cancel = stringResource(R.string.common_cancel)
    val passedTitle = stringResource(R.string.dose_time_passed_title)
    val passedMessage = stringResource(R.string.dose_time_passed_message)
    val staleTitle = stringResource(R.string.dose_stale_title)
    val staleMessage = stringResource(R.string.dose_stale_message)
    val labels =
        DialogLabels(
            ok,
            cancel,
            passedTitle,
            passedMessage,
            staleTitle,
            staleMessage,
            saveFailedTitle = stringResource(R.string.save_failed_title),
            saveFailedMessage = stringResource(R.string.save_failed_message),
            close = stringResource(DesignR.string.common_close),
            retry = stringResource(R.string.common_retry),
        )
    return remember(request?.id) { request?.kind?.content(labels, onAction) }
}

/** 다이얼로그의 고정 문구 */
internal data class DialogLabels(
    val ok: String,
    val cancel: String,
    val passedTitle: String,
    val passedMessage: String,
    val staleTitle: String,
    val staleMessage: String,
    val saveFailedTitle: String,
    val saveFailedMessage: String,
    val close: String,
    val retry: String,
)

/** 화면에 띄울 다이얼로그 값. 버튼은 [onAction]을 부른다. 동시 기록만 흔들린다(M4). */
internal fun TodayDialog.content(
    labels: DialogLabels,
    onAction: (TodayAction) -> Unit,
): AppDialogContent {
    val close = AppDialogActions.Single(AppDialogButton(labels.ok, ButtonKind.Primary))
    return when (this) {
        is TodayDialog.Cancel ->
            AppDialogContent(
                title = title,
                message = message,
                actions =
                    AppDialogActions.Pair(
                        cancel = AppDialogButton(labels.cancel, ButtonKind.Secondary),
                        confirm = AppDialogButton(confirm, ButtonKind.Dark) { onAction(TodayAction.ConfirmCancel(doseId)) },
                    ),
            )
        is TodayDialog.AlreadyRecorded ->
            AppDialogContent(
                title = title,
                message = message,
                actions = close,
                icon = memberIcon?.let { AppDialogIcon.Member(it) },
                shakes = true,
                isProminent = true,
            )
        TodayDialog.TimePassed ->
            AppDialogContent(labels.passedTitle, labels.passedMessage, close, icon = AppDialogIcon.Symbol(AppIcons.clock))
        TodayDialog.Stale -> AppDialogContent(labels.staleTitle, labels.staleMessage, close)
        TodayDialog.NudgeFailed ->
            saveFailureContent(labels.saveFailedTitle, labels.saveFailedMessage, labels.close, labels.retry) {
                onAction(TodayAction.RetryNudge)
            }
    }
}

@Composable
private fun ColumnScope.DoseSheetView(
    content: DoseSheetContent,
    skipReason: String,
    skipReasonCount: Int,
    canConfirmSkip: Boolean,
    nudge: NudgeUiState?,
    onAction: (TodayAction) -> Unit,
) {
    Column(Modifier.weight(1f, fill = false).testTag("DoseSheet")) {
        when (val body = content.body) {
            is DoseSheetContent.Body.Actions -> {
                DoseSheetHeader(content)
                FittingScroll { DoseActionRows(body, onAction) }
            }
            is DoseSheetContent.Body.Skip -> SkipForm(body.summary, skipReason, skipReasonCount, canConfirmSkip, onAction)
            is DoseSheetContent.Body.Nudge -> nudge?.let { NudgeForm(body.summary, it, onAction) }
            is DoseSheetContent.Body.Record -> {
                DoseSheetHeader(content, badge = body.isSkip)
                FittingScroll { DoseRecordSection(body, onAction) }
            }
        }
    }
}

/** 내용의 높이만큼 차지하고, 자리가 모자라면 스크롤한다. */
@Composable
internal fun ColumnScope.FittingScroll(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    // 넘치지 않으면 스크롤을 꺼, 행에서 시작한 끌기가 시트를 닫게 한다(M5).
    val overflows by remember { derivedStateOf { scroll.maxValue > 0 } }
    Column(Modifier.weight(1f, fill = false).verticalScroll(scroll, enabled = overflows), content = content)
}

/** 아바타, `{약} {양}`, `{반려동물} · {예정 시각}`. 기록 시트는 상태 배지를 붙인다. [badge]는 건너뜀인지다. */
@Composable
private fun DoseSheetHeader(
    content: DoseSheetContent,
    badge: Boolean? = null,
) {
    val colors = YakTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.s10),
        horizontalArrangement = Arrangement.spacedBy(Space.s14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 복용 시트는 44(R0), 기록 시트는 48(R3)
        PetAvatar(content.petIcon, size = if (badge == null) Sizes.petAvatarRow else ComponentSize.sheetAvatarRecord)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
            Text(content.title, style = AppType.sheetTitle, color = colors.text, modifier = Modifier.semantics { heading() })
            Text(
                content.subtitle,
                style = if (content.isMissed) AppType.timeHeader else AppType.sub14,
                color = if (content.isMissed) colors.miss else colors.sub,
            )
        }
        if (badge != null) {
            StatusBadge(
                stringResource(if (badge) R.string.record_sheet_badge_skip else R.string.record_sheet_badge_done),
                if (badge) StatusBadgeKind.Skip else StatusBadgeKind.Done,
                icon = if (badge) AppIcons.skip else AppIcons.check,
            )
        }
    }
}

/** R0의 행: 먹였어요, 건너뛰기, 잔소리하기 */
@Composable
private fun DoseActionRows(
    actions: DoseSheetContent.Body.Actions,
    onAction: (TodayAction) -> Unit,
) {
    val colors = YakTheme.colors
    val disabled = LocalRecordingDisabled.current
    when (val give = actions.give) {
        DoseSheetContent.Give.Available ->
            ActionRow(
                title = stringResource(R.string.dose_sheet_give),
                note = stringResource(R.string.dose_sheet_give_note),
                icon = AppIcons.check,
                color = if (disabled) colors.hint else colors.accent,
                titleColor = if (disabled) colors.hint else colors.accent,
                enabled = !disabled,
                tag = "DoseSheetGive",
                onClick = { onAction(TodayAction.GiveFromSheet) },
            )
        is DoseSheetContent.Give.From ->
            Text(give.text, style = AppType.waitNote, color = colors.hint, modifier = Modifier.padding(vertical = Space.rowVertical))
        DoseSheetContent.Give.None -> Unit
    }
    if (actions.canSkip) {
        ActionRow(
            title = stringResource(R.string.dose_sheet_skip),
            note = stringResource(R.string.dose_sheet_skip_note),
            icon = AppIcons.skip,
            color = if (disabled) colors.hint else colors.text,
            titleColor = if (disabled) colors.hint else colors.text,
            enabled = !disabled,
            tag = "DoseSheetSkip",
            onClick = { onAction(TodayAction.OpenSkip) },
        )
    }
    if (actions.canNudge) {
        ActionRow(
            title = stringResource(R.string.dose_sheet_nudge),
            note = stringResource(R.string.dose_sheet_nudge_note),
            icon = AppIcons.bell,
            tag = "DoseSheetNudge",
            onClick = { onAction(TodayAction.OpenNudgeFromSheet) },
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    note: String,
    @DrawableRes icon: Int,
    tag: String,
    onClick: () -> Unit,
    color: Color = YakTheme.colors.text,
    titleColor: Color = YakTheme.colors.text,
    enabled: Boolean = true,
) {
    ListRow(
        enabled = enabled,
        title = title,
        titleColor = titleColor,
        subtitle = note,
        showsChevron = false,
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        leading = {
            Box(
                Modifier.size(ComponentSize.sheetActionBox).background(YakTheme.colors.soft, AppShapes.field),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(Sizes.icon))
            }
        },
    )
}

/** R2: 빠른 사유 칩, 사유 입력(0/200), 그만두기와 건너뛰기. 제목과 버튼 사이만 스크롤한다. */
@Composable
private fun ColumnScope.SkipForm(
    summary: String,
    reason: String,
    reasonCount: Int,
    canConfirm: Boolean,
    onAction: (TodayAction) -> Unit,
) {
    val colors = YakTheme.colors
    Text(
        stringResource(R.string.skip_sheet_title),
        style = AppType.sheetTitle,
        color = colors.text,
        modifier = Modifier.padding(bottom = Space.s12).semantics { heading() },
    )
    FittingScroll {
        Column(Modifier.padding(bottom = Space.s14)) {
            Text(summary, style = AppType.sub14, color = colors.sub)
            Text(stringResource(R.string.skip_sheet_note), style = AppType.sub14, color = colors.sub)
        }
        val reasons =
            listOf(R.string.skip_reason_rest, R.string.skip_reason_vomit, R.string.skip_reason_out).map { stringResource(it) }
        FlowRow(
            modifier = Modifier.padding(bottom = Space.s12),
            horizontalArrangement = Arrangement.spacedBy(Space.s8),
            verticalArrangement = Arrangement.spacedBy(Space.s8),
        ) {
            reasons.forEach { chip ->
                ChoiceChip(chip, isSelected = reason == chip, onClick = { onAction(TodayAction.ChangeSkipReason(chip)) })
            }
        }
        AppTextField(
            value = reason,
            onValueChange = { onAction(TodayAction.ChangeSkipReason(it)) },
            modifier = Modifier.padding(bottom = Space.s12),
            label = stringResource(R.string.skip_reason_label),
            limit = SKIP_REASON_LIMIT,
            count = reasonCount,
            isMultiline = true,
        )
    }
    val recordingDisabled = LocalRecordingDisabled.current
    val cancel: @Composable (Modifier) -> Unit = {
        AppButton(
            stringResource(R.string.common_cancel),
            { onAction(TodayAction.CloseSheet) },
            modifier = it.testTag("SkipCancel"),
            kind = ButtonKind.Secondary,
        )
    }
    val confirm: @Composable (Modifier) -> Unit = {
        AppButton(
            stringResource(R.string.skip_sheet_confirm),
            { onAction(TodayAction.ConfirmSkip) },
            modifier = it.testTag("SkipConfirm"),
            kind = ButtonKind.Dark,
            enabled = canConfirm && !recordingDisabled,
        )
    }
    // 큰 글자에서는 버튼 글자가 낱말 가운데에서 끊기지 않게 위아래로 놓는다.
    if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s10)) {
            cancel(Modifier)
            confirm(Modifier)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
            cancel(Modifier.weight(1f))
            confirm(Modifier.weight(1f))
        }
    }
}

/** 기록한 사람과 시각, 건너뛴 사유, 내 기록이면 `기록 취소하기` */
@Composable
private fun DoseRecordSection(
    record: DoseSheetContent.Body.Record,
    onAction: (TodayAction) -> Unit,
) {
    val colors = YakTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Space.s14)) {
        Column(
            modifier = Modifier.padding(vertical = Space.s8).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(Space.s6),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s8), verticalAlignment = Alignment.CenterVertically) {
                MemberAvatar(record.recorderIcon, ComponentSize.memberInline)
                Text(record.recorderLine, style = AppType.rowTitle, color = colors.text)
            }
            record.reason?.let { Text(it, style = AppType.sub14, color = colors.sub) }
        }
        if (record.canCancel) {
            AppButton(
                stringResource(R.string.record_sheet_cancel),
                { onAction(TodayAction.RequestCancel) },
                modifier = Modifier.testTag("RecordSheetCancel"),
                kind = ButtonKind.Danger,
            )
        } else if (record.othersNote != null) {
            Text(record.othersNote, style = AppType.sub14, color = colors.sub, modifier = Modifier.testTag("RecordSheetOthers"))
        }
    }
}

private val previewSheet =
    DoseSheetContent(
        doseId = "preview",
        petIcon = PetIcon.Dog1,
        title = "귀약 2방울",
        subtitle = "콩이 · 오후 7:00 · 놓침",
        isMissed = true,
        body = DoseSheetContent.Body.Actions(DoseSheetContent.Give.Available, canSkip = true, canNudge = true),
    )

@Composable
private fun DoseSheetPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.sheet).padding(Space.screen)) { DoseSheetView(previewSheet, "", 0, true, null) {} }
    }
}

@Preview(name = "화이트")
@Composable
private fun DoseSheetLightPreview() = DoseSheetPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun DoseSheetDarkPreview() = DoseSheetPreview(darkTheme = true)
