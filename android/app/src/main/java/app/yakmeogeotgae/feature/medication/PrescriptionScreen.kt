package app.yakmeogeotgae.feature.medication

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.DoseStepper
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.Segmented
import app.yakmeogeotgae.core.designsystem.component.SegmentedItem
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.Weekday
import java.time.LocalDate
import app.yakmeogeotgae.core.designsystem.R as DesignR

private const val DAYS_PER_WEEK = 7
private const val MONTH_DAYS = 31
private val monthDayWeeks = (1..MONTH_DAYS).chunked(DAYS_PER_WEEK)

/** D5-Prescribe, D5-PrescribeToday, D6-RxEdit. */
@Composable
fun PrescriptionScreen(
    list: MedicationListViewModel,
    mode: PrescriptionMode,
    onClose: () -> Unit,
    viewModel: PrescriptionFormViewModel =
        hiltViewModel<PrescriptionFormViewModel, PrescriptionFormViewModel.Factory> { it.create(list, mode) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 저장하는 중에는 앱 바와 시스템 뒤로 가기 모두 닫지 않는다(#28 AC-3).
    BackHandler(enabled = state.isSubmitting) {}
    PrescriptionContent(state, viewModel::onAction, onClose)
}

/** 처방을 읽는 동안의 화면. 닫기만 있다. */
@Composable
fun PrescriptionLoading(onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(YakTheme.colors.page).statusBarsPadding()) {
        AppTopBar(title = "", leading = AppTopBarLeading.Close, onLeading = onClose)
    }
}

@Composable
fun PrescriptionContent(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(YakTheme.colors.page)
            .statusBarsPadding()
            .testTag("PrescriptionScreen"),
    ) {
        AppTopBar(
            title =
                if (state.isEditing) {
                    "${state.petName} · ${state.medicationName}"
                } else {
                    stringResource(R.string.rx_add_title, state.medicationName)
                },
            leading = if (state.isEditing) AppTopBarLeading.Back else AppTopBarLeading.Close,
            onLeading = { if (!state.isSubmitting) onClose() },
            actionTitle = if (state.isEditing) stringResource(R.string.my_profile_save) else null,
            onAction = { onAction(PrescriptionFormAction.Submit) },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .then(if (state.isEditing) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = Space.screen, end = Space.screen, top = Space.s16, bottom = Space.s24),
        ) {
            if (state.isEditing) {
                InfoBanner(
                    stringResource(R.string.rx_edit_banner),
                    InfoBannerKind.Info,
                    AppIcons.info,
                    Modifier.padding(bottom = Space.s16),
                )
            } else {
                PetChips(state, onAction)
            }
            RepeatSection(state, onAction)
            TimeSection(state, onAction)
            DateSection(state, onAction)
            if (state.isEditing) EditActions(state, onAction)
        }
        if (!state.isEditing) {
            BottomCTA {
                val pet = state.selectedPet
                AppButton(
                    text =
                        if (pet == null) {
                            stringResource(R.string.rx_submit_none)
                        } else {
                            stringResource(R.string.rx_submit, pet.name)
                        },
                    onClick = { onAction(PrescriptionFormAction.Submit) },
                    enabled = state.canSubmit,
                    modifier = Modifier.testTag("PrescriptionSubmit"),
                )
            }
        }
    }
    // 닫는 동안에도 내용을 남긴다
    var shownSheet by remember { mutableStateOf(state.sheet) }
    state.sheet?.let { shownSheet = it }
    AppSheet(isPresented = state.sheet != null, onDismiss = { onAction(PrescriptionFormAction.CloseSheet) }) {
        shownSheet?.let { PrescriptionSheet(it, state, onAction) }
    }
    PrescriptionDialogHost(state.dialog, onAction)
}

@Composable
private fun PrescriptionDialogHost(
    dialog: PrescriptionDialog?,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    val content =
        when (dialog) {
            is PrescriptionDialog.AlreadyActive ->
                alreadyActiveContent(dialog.pet, dialog.medication) {
                    onAction(PrescriptionFormAction.ShowPrescription(dialog.prescriptionId))
                }
            is PrescriptionDialog.ConfirmEnd ->
                AppDialogContent(
                    title =
                        stringResource(
                            R.string.rx_end_title,
                            dialog.pet,
                            Josa.attach(dialog.medication, Josa.Particle.EUL_REUL),
                        ),
                    message = stringResource(R.string.rx_end_message),
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(stringResource(R.string.common_cancel), ButtonKind.Secondary),
                            confirm =
                                AppDialogButton(stringResource(R.string.rx_end_confirm), ButtonKind.DangerSolid) {
                                    onAction(PrescriptionFormAction.ConfirmEnd)
                                },
                        ),
                )
            PrescriptionDialog.ConfirmDelete ->
                AppDialogContent(
                    title = stringResource(R.string.rx_delete_title),
                    message = stringResource(R.string.rx_delete_message),
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(stringResource(R.string.common_cancel), ButtonKind.Secondary),
                            confirm =
                                AppDialogButton(stringResource(R.string.med_delete), ButtonKind.DangerSolid) {
                                    onAction(PrescriptionFormAction.ConfirmDelete)
                                },
                        ),
                )
            // 저장 실패는 공용 다이얼로그가 그린다
            PrescriptionDialog.SaveFailure, null -> null
        }
    // 내용이 같으면 같은 객체를 넘겨 다이얼로그가 다시 열린 것으로 보지 않게 한다.
    val remembered = remember(dialog) { content }
    AppDialog(content = remembered, onDismiss = { onAction(PrescriptionFormAction.CloseDialog) })
    SaveFailureDialog(
        shows = dialog == PrescriptionDialog.SaveFailure,
        onDismiss = { onAction(PrescriptionFormAction.CloseDialog) },
        onRetry = { onAction(PrescriptionFormAction.Retry) },
    )
}

/** RX-17: 진행 중인 같은 처방 */
@Composable
fun alreadyActiveContent(
    pet: String,
    medication: String,
    onShow: () -> Unit,
): AppDialogContent =
    AppDialogContent(
        title =
            stringResource(
                R.string.rx_already_title,
                Josa.attach(pet, Josa.Particle.EUN_NEUN),
                Josa.attach(medication, Josa.Particle.EUL_REUL),
            ),
        message = stringResource(R.string.rx_already_message),
        actions =
            AppDialogActions.Pair(
                cancel = AppDialogButton(stringResource(DesignR.string.common_close), ButtonKind.Secondary),
                confirm = AppDialogButton(stringResource(R.string.rx_already_show), ButtonKind.Primary, onShow),
            ),
    )

@Composable
private fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text = text, style = AppType.label, color = YakTheme.colors.sub, modifier = modifier.semantics { heading() })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PetChips(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    SectionLabel(stringResource(R.string.rx_pet_label), Modifier.padding(bottom = Space.s8))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s10),
        verticalArrangement = Arrangement.spacedBy(Space.s10),
        modifier = Modifier.padding(bottom = Space.s16).selectableGroup(),
    ) {
        state.pets.forEach { chip ->
            PetChip(chip, isSelected = chip.id == state.petId) { onAction(PrescriptionFormAction.SelectPet(chip)) }
        }
    }
    val kind = state.handledToday
    val pet = state.selectedPet
    if (kind != null && pet != null) {
        val message = if (kind == DoseRecordKind.GIVEN) R.string.rx_handled_given else R.string.rx_handled_skipped
        InfoBanner(
            stringResource(
                message,
                Josa.attach(pet.name, Josa.Particle.EUN_NEUN),
                Josa.attach(state.medicationName, Josa.Particle.EUL_REUL),
            ),
            InfoBannerKind.Warn,
            AppIcons.info,
            Modifier.padding(bottom = Space.s16),
        )
    }
}

@Composable
private fun PetChip(
    chip: PrescriptionPetChip,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val isTaken = chip.ongoingId != null
    val textColor =
        when {
            isSelected -> colors.accent
            isTaken -> colors.hint
            else -> colors.text
        }
    Box(
        Modifier
            .defaultMinSize(minHeight = Sizes.touch)
            .pressScale(interactionSource)
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    if (!isSelected && !isTaken) haptic(Haptic.Selection)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .background(if (isSelected) colors.tint else colors.soft, AppShapes.chip)
                .then(if (isSelected) Modifier.border(Strokes.outline, colors.accent, AppShapes.chip) else Modifier)
                .padding(ComponentInset.chip),
            horizontalArrangement = Arrangement.spacedBy(Space.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            petIcon(chip.icon)?.let { PetAvatar(icon = it, size = Sizes.petAvatarRow - Space.s16) }
            Text(
                text = if (isTaken) stringResource(R.string.rx_pet_taken, chip.name) else chip.name,
                style = AppType.banner,
                color = textColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatSection(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    val daily = stringResource(R.string.med_repeat_daily)
    val weekdays = stringResource(R.string.rx_repeat_weekdays)
    val interval = stringResource(R.string.rx_repeat_interval)
    val monthly = stringResource(R.string.rx_repeat_month)
    val items =
        remember(daily, weekdays, interval, monthly) {
            listOf(
                SegmentedItem(PrescriptionRepeatKind.DAILY, daily),
                SegmentedItem(PrescriptionRepeatKind.WEEKDAYS, weekdays),
                SegmentedItem(PrescriptionRepeatKind.EVERY_N_DAYS, interval),
                SegmentedItem(PrescriptionRepeatKind.MONTHLY, monthly),
            )
        }
    Column(Modifier.padding(bottom = Space.s16), verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        SectionLabel(stringResource(R.string.rx_repeat_label))
        Segmented(items, state.kind, { onAction(PrescriptionFormAction.SelectKind(it)) })
        when (state.kind) {
            PrescriptionRepeatKind.DAILY -> Unit
            PrescriptionRepeatKind.WEEKDAYS -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
                    Weekday.entries.forEach { day ->
                        ChoiceChip(
                            text = stringResource(day.label),
                            isSelected = day in state.weekdays,
                            onClick = { onAction(PrescriptionFormAction.ToggleWeekday(day)) },
                        )
                    }
                }
                if (state.weekdays.isEmpty()) ErrorText(stringResource(R.string.rx_error_weekdays))
            }
            PrescriptionRepeatKind.EVERY_N_DAYS -> IntervalStepper(state.interval, onAction)
            PrescriptionRepeatKind.MONTHLY -> MonthDays(state.dayOfMonth, onAction)
        }
    }
}

private val Weekday.label: Int
    get() =
        when (this) {
            Weekday.MONDAY -> R.string.weekday_mon
            Weekday.TUESDAY -> R.string.weekday_tue
            Weekday.WEDNESDAY -> R.string.weekday_wed
            Weekday.THURSDAY -> R.string.weekday_thu
            Weekday.FRIDAY -> R.string.weekday_fri
            Weekday.SATURDAY -> R.string.weekday_sat
            Weekday.SUNDAY -> R.string.weekday_sun
        }

@Composable
private fun ErrorText(text: String) {
    Text(text = text, style = AppType.sub13, color = YakTheme.colors.miss)
}

@Composable
private fun IntervalStepper(
    interval: Int,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    val colors = YakTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.field, AppShapes.field)
            .padding(horizontal = Space.s20, vertical = Space.s4),
        horizontalArrangement = Arrangement.spacedBy(Space.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.med_repeat_days, interval),
            style = AppType.button,
            color = colors.text,
            modifier = Modifier.weight(1f),
        )
        IntervalButton("−", stringResource(R.string.rx_interval_minus)) { onAction(PrescriptionFormAction.ChangeInterval(-1)) }
        IntervalButton("+", stringResource(R.string.rx_interval_plus)) { onAction(PrescriptionFormAction.ChangeInterval(1)) }
    }
}

@Composable
private fun IntervalButton(
    symbol: String,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(Sizes.touch)
            .pressScale(interactionSource)
            .background(YakTheme.colors.surface, AppShapes.field)
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, style = AppType.button, color = YakTheme.colors.sub)
    }
}

@Composable
private fun MonthDays(
    selected: Int,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
        monthDayWeeks.forEach { week ->
            Row {
                week.forEach { day ->
                    DayCell(
                        number = day,
                        label = stringResource(R.string.med_repeat_monthly, day),
                        isSelected = day == selected,
                        isEnabled = true,
                        textStyle = AppType.banner,
                        onClick = { onAction(PrescriptionFormAction.SelectDayOfMonth(day)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(DAYS_PER_WEEK - week.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TimeSection(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    Column(Modifier.padding(bottom = Space.s16), verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.rx_time_label), Modifier.weight(1f))
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .defaultMinSize(minHeight = Sizes.touch)
                    .pressScale(interactionSource)
                    .clickable(interactionSource = interactionSource, indication = null, role = Role.Button) {
                        onAction(PrescriptionFormAction.OpenTime(null))
                    }.testTag("PrescriptionAddTime"),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(text = stringResource(R.string.rx_time_add), style = AppType.label, color = YakTheme.colors.accent)
            }
        }
        state.rows.forEach { row ->
            DoseStepper(
                timeText = row.time,
                amountText = row.amount,
                warning = if (row.isLate) stringResource(R.string.rx_warn_late) else null,
                decrementLabel = stringResource(R.string.rx_amount_minus),
                incrementLabel = stringResource(R.string.rx_amount_plus),
                removeLabel = stringResource(R.string.rx_time_remove, row.time),
                onTimeTap = { onAction(PrescriptionFormAction.OpenTime(row.id)) },
                onAmountTap = { onAction(PrescriptionFormAction.OpenSheet(PrescriptionSheetKind.Amount(row.id))) },
                onDecrement = { onAction(PrescriptionFormAction.StepAmount(row.id, up = false)) },
                onIncrement = { onAction(PrescriptionFormAction.StepAmount(row.id, up = true)) },
                onRemove = { onAction(PrescriptionFormAction.RemoveTime(row.id)) },
            )
        }
    }
}

@Composable
private fun DateSection(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    fun open(sheet: PrescriptionSheetKind) = onAction(PrescriptionFormAction.OpenSheet(sheet))
    Column(verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        AppCard {
            DateRow(
                label = stringResource(R.string.rx_start_label),
                value = if (state.isEditing) monthDay(state.originalStart) else relativeDay(state.startDate, state.today),
                onClick = if (state.isEditing) null else ({ open(PrescriptionSheetKind.StartDate) }),
            )
            Divider()
            val end = state.endDate
            val short = state.isEditing || state.handledToday != null
            DateRow(
                label = stringResource(R.string.rx_end_label),
                value =
                    if (end != null) {
                        monthDay(end)
                    } else {
                        stringResource(if (short) R.string.rx_end_none else R.string.rx_end_none_long)
                    },
                isPlaceholder = end == null,
                onClick = { open(PrescriptionSheetKind.EndDate) },
            )
            if (state.isEditing && state.kind == PrescriptionRepeatKind.EVERY_N_DAYS) {
                Divider()
                DateRow(
                    label = stringResource(R.string.rx_next_label),
                    value = relativeDay(state.nextDoseDate, state.today),
                    onClick = { open(PrescriptionSheetKind.NextDate) },
                )
            }
        }
        if (state.showsPastDateError) ErrorText(stringResource(R.string.rx_error_past_date))
        if (state.handledToday != null) {
            Text(text = stringResource(R.string.rx_handled_note), style = AppType.caption, color = YakTheme.colors.hint)
        }
    }
}

@Composable
private fun monthDay(day: LocalDate): String = stringResource(R.string.med_month_day, day.monthValue, day.dayOfMonth)

@Composable
private fun relativeDay(
    day: LocalDate,
    today: LocalDate,
): String {
    val tomorrow = remember(today) { today.plusDays(1) }
    return when (day) {
        today -> stringResource(R.string.rx_today, monthDay(day))
        tomorrow -> stringResource(R.string.rx_tomorrow, monthDay(day))
        else -> monthDay(day)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(Strokes.card).background(YakTheme.colors.line))
}

@Composable
private fun DateRow(
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    isPlaceholder: Boolean = false,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (onClick == null) {
                    Modifier.semantics(mergeDescendants = true) {}
                } else {
                    Modifier
                        .pressScale(interactionSource)
                        .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                },
            ).defaultMinSize(minHeight = Sizes.touch)
            .padding(vertical = Space.s14),
        horizontalArrangement = Arrangement.spacedBy(Space.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = AppType.rowTitle, color = colors.text)
        Text(
            text = value,
            style = AppType.rowTitle,
            color = if (isPlaceholder || onClick == null) colors.sub else colors.text,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(painterResource(AppIcons.chevR), null, tint = colors.hint, modifier = Modifier.size(Sizes.iconButton))
        }
    }
}

@Composable
private fun EditActions(
    state: PrescriptionFormUiState,
    onAction: (PrescriptionFormAction) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = Space.s24),
        verticalArrangement = Arrangement.spacedBy(Space.s10),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppButton(
            text = stringResource(R.string.rx_end_button),
            onClick = { onAction(PrescriptionFormAction.EndTapped) },
            kind = ButtonKind.Danger,
            modifier = Modifier.testTag("PrescriptionEnd"),
        )
        if (state.hasRecords) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(AppIcons.lock), null, tint = YakTheme.colors.hint, modifier = Modifier.size(Sizes.iconButton))
                Text(text = stringResource(R.string.rx_delete_locked), style = AppType.sub13, color = YakTheme.colors.hint)
            }
        } else {
            AppButton(
                text = stringResource(R.string.rx_delete_button),
                onClick = { onAction(PrescriptionFormAction.DeleteTapped) },
                kind = ButtonKind.Ghost,
                modifier = Modifier.testTag("PrescriptionDelete"),
            )
        }
    }
}

private val previewState =
    PrescriptionFormUiState(
        medicationName = "관절 영양제",
        pets = listOf(PrescriptionPetChip("1", "콩이", "dog1", null), PrescriptionPetChip("2", "보리", "cat1", "rx")),
        petId = "1",
        rows = listOf(PrescriptionTimeRow(java.time.LocalTime.of(8, 0), "오전 8:00", "1개", false)),
        today = LocalDate.of(2026, 12, 4),
        startDate = LocalDate.of(2026, 12, 4),
    )

@Preview(name = "화이트")
@Composable
private fun PrescriptionLightPreview() {
    YakTheme(darkTheme = false) { PrescriptionContent(previewState, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun PrescriptionDarkPreview() {
    YakTheme(darkTheme = true) { PrescriptionContent(previewState, {}, {}) }
}
