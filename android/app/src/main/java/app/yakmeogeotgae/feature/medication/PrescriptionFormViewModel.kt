package app.yakmeogeotgae.feature.medication

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.medication.MedicationSnapshot
import app.yakmeogeotgae.core.data.medication.PrescriptionSaveOutcome
import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.medication.PrescriptionRules
import app.yakmeogeotgae.core.domain.medication.nextDate
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.MedicationRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalTime

/** D5(걸기)와 D6(고치기) */
sealed interface PrescriptionMode {
    data class Add(
        val medicationId: String,
    ) : PrescriptionMode

    data class Edit(
        val prescriptionId: String,
    ) : PrescriptionMode
}

/** D5-Prescribe의 반려동물 칩 */
data class PrescriptionPetChip(
    val id: String,
    val name: String,
    val icon: String,
    /** 진행 중인 같은 약의 처방. 있으면 칩이 회색이다(RX-17) */
    val ongoingId: String?,
) {
    override fun toString(): String = "PrescriptionPetChip(<redacted>)"
}

/** 시각 한 줄에 그릴 글자 */
data class PrescriptionTimeRow(
    val id: LocalTime,
    val time: String,
    val amount: String,
    val isLate: Boolean,
)

enum class PrescriptionRepeatKind {
    DAILY,
    WEEKDAYS,
    EVERY_N_DAYS,
    MONTHLY,
}

sealed interface PrescriptionSheetKind {
    /** 고치는 시각. null이면 새 시각 */
    data class Time(
        val old: LocalTime?,
    ) : PrescriptionSheetKind

    data class Amount(
        val time: LocalTime,
    ) : PrescriptionSheetKind

    data object StartDate : PrescriptionSheetKind

    data object EndDate : PrescriptionSheetKind

    data object NextDate : PrescriptionSheetKind
}

sealed interface PrescriptionDialog {
    data class AlreadyActive(
        val pet: String,
        val medication: String,
        val prescriptionId: String,
    ) : PrescriptionDialog {
        override fun toString(): String = "AlreadyActive(<redacted>)"
    }

    data class ConfirmEnd(
        val pet: String,
        val medication: String,
    ) : PrescriptionDialog {
        override fun toString(): String = "ConfirmEnd(<redacted>)"
    }

    data object ConfirmDelete : PrescriptionDialog

    data object SaveFailure : PrescriptionDialog
}

@Immutable
data class PrescriptionFormUiState(
    val isEditing: Boolean = false,
    val medicationName: String = "",
    val unit: DoseUnit = DoseUnit.TABLET,
    val petName: String = "",
    val pets: List<PrescriptionPetChip> = emptyList(),
    val petId: String? = null,
    val hasRecords: Boolean = false,
    val today: LocalDate = LocalDate.EPOCH,
    /** 고칠 때의 시작일(고치지 못한다) */
    val originalStart: LocalDate = LocalDate.EPOCH,
    val kind: PrescriptionRepeatKind = PrescriptionRepeatKind.DAILY,
    val weekdays: Set<Weekday> = emptySet(),
    val interval: Int = PrescriptionRules.INTERVAL_MIN,
    val dayOfMonth: Int = 1,
    val slots: List<DoseTime> = emptyList(),
    val rows: List<PrescriptionTimeRow> = emptyList(),
    /** 오늘 이미 처리한 약이면 그 기록의 종류(RX-12) */
    val handledToday: DoseRecordKind? = null,
    /** 고른 날짜가 지났다(10-exceptions 4절) */
    val showsPastDateError: Boolean = false,
    val startDate: LocalDate = LocalDate.EPOCH,
    val endDate: LocalDate? = null,
    val nextDoseDate: LocalDate = LocalDate.EPOCH,
    val sheet: PrescriptionSheetKind? = null,
    val dialog: PrescriptionDialog? = null,
    val timeError: LocalTime? = null,
    val isSubmitting: Boolean = false,
) {
    val selectedPet: PrescriptionPetChip? get() = pets.firstOrNull { it.id == petId }

    val endMinimum: LocalDate get() = if (isEditing) maxOf(today, originalStart) else startDate

    val canSubmit: Boolean
        get() = !isSubmitting && petId != null && slots.isNotEmpty() && (kind != PrescriptionRepeatKind.WEEKDAYS || weekdays.isNotEmpty())

    val rule: RepeatRule
        get() =
            when (kind) {
                PrescriptionRepeatKind.DAILY -> RepeatRule.Daily
                PrescriptionRepeatKind.WEEKDAYS -> RepeatRule.Weekdays(Weekday.entries.filter { it in weekdays })
                PrescriptionRepeatKind.EVERY_N_DAYS -> RepeatRule.EveryNDays(interval)
                PrescriptionRepeatKind.MONTHLY -> RepeatRule.MonthlyDay(dayOfMonth)
            }

    /** 새 시각의 처음 값: 안 쓴 오전 8시, 오후 8시, 아니면 마지막 시각의 한 시간 뒤 */
    val suggestedTime: LocalTime
        get() {
            val used = slots.map { it.time }.toSet()
            val candidates = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0))
            return candidates.firstOrNull { it !in used } ?: (slots.lastOrNull()?.time ?: candidates[0]).plusHours(1)
        }

    override fun toString(): String = "PrescriptionFormUiState(editing=$isEditing, kind=$kind)"
}

sealed interface PrescriptionFormAction {
    data class SelectPet(
        val chip: PrescriptionPetChip,
    ) : PrescriptionFormAction

    data class SelectKind(
        val kind: PrescriptionRepeatKind,
    ) : PrescriptionFormAction

    data class ToggleWeekday(
        val day: Weekday,
    ) : PrescriptionFormAction

    data class ChangeInterval(
        val delta: Int,
    ) : PrescriptionFormAction

    data class SelectDayOfMonth(
        val day: Int,
    ) : PrescriptionFormAction

    data class OpenTime(
        val time: LocalTime?,
    ) : PrescriptionFormAction

    data class ConfirmTime(
        val time: LocalTime,
        val old: LocalTime?,
    ) : PrescriptionFormAction

    data class RemoveTime(
        val time: LocalTime,
    ) : PrescriptionFormAction

    data class StepAmount(
        val time: LocalTime,
        val up: Boolean,
    ) : PrescriptionFormAction

    data class SetAmount(
        val time: LocalTime,
        val amount: Double,
    ) : PrescriptionFormAction

    data class OpenSheet(
        val sheet: PrescriptionSheetKind,
    ) : PrescriptionFormAction

    data object CloseSheet : PrescriptionFormAction

    data class PickStart(
        val day: LocalDate,
    ) : PrescriptionFormAction

    data class PickEnd(
        val day: LocalDate?,
    ) : PrescriptionFormAction

    data class PickNextDate(
        val day: LocalDate,
    ) : PrescriptionFormAction

    data object Submit : PrescriptionFormAction

    data object EndTapped : PrescriptionFormAction

    data object ConfirmEnd : PrescriptionFormAction

    data object DeleteTapped : PrescriptionFormAction

    data object ConfirmDelete : PrescriptionFormAction

    data object Retry : PrescriptionFormAction

    data class ShowPrescription(
        val prescriptionId: String,
    ) : PrescriptionFormAction

    data object CloseDialog : PrescriptionFormAction
}

/** D5와 D6. 값은 처음 한 번 목록의 스냅샷에서 읽고, 저장한 뒤에 목록이 다시 불러온다. iOS `PrescriptionFormViewModel`과 같다. */
@HiltViewModel(assistedFactory = PrescriptionFormViewModel.Factory::class)
class PrescriptionFormViewModel
    @AssistedInject
    constructor(
        @Assisted private val list: MedicationListViewModel,
        @Assisted private val mode: PrescriptionMode,
        private val requests: FamilyRequestGate,
        private val text: MedicationText,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                list: MedicationListViewModel,
                mode: PrescriptionMode,
            ): PrescriptionFormViewModel
        }

        private enum class Submission {
            SAVE,
            END,
            DELETE,
        }

        private val snapshot: MedicationSnapshot? = list.state.value.snapshot
        private val prescription = (mode as? PrescriptionMode.Edit)?.let { snapshot?.prescription(it.prescriptionId) }
        private val medicationId = (mode as? PrescriptionMode.Add)?.medicationId ?: prescription?.medicationId.orEmpty()
        private val route: MedicationRoute =
            when (mode) {
                is PrescriptionMode.Add -> MedicationRoute.Prescribe(mode.medicationId)
                is PrescriptionMode.Edit -> MedicationRoute.EditPrescription(mode.prescriptionId)
            }
        private var failedSubmission = Submission.SAVE

        private val _state = MutableStateFlow(initialState())
        val state: StateFlow<PrescriptionFormUiState> = _state.asStateFlow()

        fun onAction(action: PrescriptionFormAction) {
            when (action) {
                is PrescriptionFormAction.SelectPet -> select(action.chip)
                is PrescriptionFormAction.SelectKind ->
                    edit { if (it.kind == action.kind) it else it.copy(kind = action.kind, timeError = null) }
                is PrescriptionFormAction.ToggleWeekday ->
                    edit { it.copy(weekdays = if (action.day in it.weekdays) it.weekdays - action.day else it.weekdays + action.day) }
                is PrescriptionFormAction.ChangeInterval ->
                    edit {
                        it.copy(
                            interval =
                                (it.interval + action.delta)
                                    .coerceIn(PrescriptionRules.INTERVAL_MIN, PrescriptionRules.INTERVAL_MAX),
                        )
                    }
                is PrescriptionFormAction.SelectDayOfMonth -> edit { it.copy(dayOfMonth = action.day) }
                is PrescriptionFormAction.OpenTime ->
                    edit { it.copy(today = list.today, timeError = null, sheet = PrescriptionSheetKind.Time(action.time)) }
                is PrescriptionFormAction.ConfirmTime -> confirmTime(action.time, action.old)
                is PrescriptionFormAction.RemoveTime ->
                    edit { state -> if (state.slots.size > 1) state.withSlots(state.slots.filterNot { it.time == action.time }) else state }
                is PrescriptionFormAction.StepAmount ->
                    edit { state ->
                        val slot = state.slots.firstOrNull { it.time == action.time } ?: return@edit state
                        state.withAmount(action.time, PrescriptionRules.stepped(slot.amount, action.up))
                    }
                is PrescriptionFormAction.SetAmount -> edit { it.withAmount(action.time, action.amount).copy(sheet = null) }
                is PrescriptionFormAction.OpenSheet -> edit { it.copy(today = list.today, sheet = action.sheet) }
                PrescriptionFormAction.CloseSheet -> edit { it.copy(sheet = null) }
                is PrescriptionFormAction.PickStart ->
                    edit { it.withStart(action.day).copy(showsPastDateError = false, sheet = null) }
                is PrescriptionFormAction.PickEnd -> edit { it.copy(endDate = action.day, showsPastDateError = false, sheet = null) }
                is PrescriptionFormAction.PickNextDate ->
                    edit { it.copy(nextDoseDate = action.day, showsPastDateError = false, sheet = null) }
                PrescriptionFormAction.Submit -> submit()
                PrescriptionFormAction.EndTapped ->
                    edit { it.copy(dialog = PrescriptionDialog.ConfirmEnd(it.petName, it.medicationName)) }
                PrescriptionFormAction.ConfirmEnd -> confirmEnd()
                PrescriptionFormAction.DeleteTapped ->
                    edit { if (it.hasRecords) it else it.copy(dialog = PrescriptionDialog.ConfirmDelete) }
                PrescriptionFormAction.ConfirmDelete -> confirmDelete()
                PrescriptionFormAction.Retry -> retry()
                is PrescriptionFormAction.ShowPrescription -> {
                    edit { it.copy(dialog = null) }
                    list.showPrescription(action.prescriptionId)
                }
                PrescriptionFormAction.CloseDialog -> edit { it.copy(dialog = null) }
            }
        }

        private fun edit(change: (PrescriptionFormUiState) -> PrescriptionFormUiState) = _state.update(change)

        private fun initialState(): PrescriptionFormUiState {
            val today = list.today
            val medication = snapshot?.medication(medicationId)
            val chips =
                snapshot?.pets.orEmpty().filter { it.starredAt == null }.map { pet ->
                    PrescriptionPetChip(
                        id = pet.id,
                        name = pet.name,
                        icon = pet.icon,
                        ongoingId = snapshot?.ongoingPrescription(pet.id, medicationId, today)?.id,
                    )
                }
            val base =
                PrescriptionFormUiState(
                    isEditing = mode is PrescriptionMode.Edit,
                    medicationName = medication?.name.orEmpty(),
                    unit = medication?.unit ?: DoseUnit.TABLET,
                    petName = prescription?.let { snapshot?.pet(it.petId)?.name }.orEmpty(),
                    pets = chips,
                    petId = prescription?.petId ?: chips.firstOrNull { it.ongoingId == null }?.id,
                    hasRecords = prescription?.hasRecords ?: false,
                    today = today,
                    originalStart = prescription?.startDate ?: today,
                    dayOfMonth = today.dayOfMonth,
                    startDate = today,
                    endDate = prescription?.endDate,
                    nextDoseDate = today.plusDays(1),
                )
            val slots = prescription?.times ?: listOf(DoseTime(LocalTime.of(8, 0), 1.0))
            val state = base.withSlots(slots)
            if (prescription == null) {
                val handled = state.petId?.let { snapshot?.handledToday(it, medicationId) }
                return state.copy(handledToday = handled, startDate = if (handled == null) today else today.plusDays(1))
            }
            val filled = state.copy(startDate = prescription.startDate)
            return when (val repeat = prescription.repeat) {
                RepeatRule.Daily -> filled
                is RepeatRule.Weekdays -> filled.copy(kind = PrescriptionRepeatKind.WEEKDAYS, weekdays = repeat.weekdays.toSet())
                is RepeatRule.EveryNDays ->
                    filled.copy(
                        kind = PrescriptionRepeatKind.EVERY_N_DAYS,
                        interval = repeat.intervalDays,
                        nextDoseDate = repeat.nextDate(today.plusDays(1), prescription.anchorDate) ?: filled.nextDoseDate,
                    )
                is RepeatRule.MonthlyDay -> filled.copy(kind = PrescriptionRepeatKind.MONTHLY, dayOfMonth = repeat.dayOfMonth)
            }
        }

        private fun PrescriptionFormUiState.withSlots(slots: List<DoseTime>): PrescriptionFormUiState =
            copy(
                slots = slots,
                rows =
                    slots.map {
                        PrescriptionTimeRow(
                            id = it.time,
                            time = text.time(it.time, today),
                            amount = DoseAmount.text(it.amount) + text.unit(unit),
                            isLate = PrescriptionRules.isLateDoseTime(it.time),
                        )
                    },
            )

        private fun PrescriptionFormUiState.withAmount(
            time: LocalTime,
            amount: Double,
        ): PrescriptionFormUiState = withSlots(slots.map { if (it.time == time) it.copy(amount = amount) else it })

        private fun PrescriptionFormUiState.withStart(day: LocalDate): PrescriptionFormUiState =
            copy(startDate = day, endDate = endDate?.takeIf { it >= day })

        private fun select(chip: PrescriptionPetChip) {
            val ongoingId = chip.ongoingId
            if (ongoingId != null) {
                edit { it.copy(dialog = PrescriptionDialog.AlreadyActive(chip.name, it.medicationName, ongoingId)) }
                return
            }
            if (chip.id == _state.value.petId) return
            val handled = snapshot?.handledToday(chip.id, medicationId)
            edit {
                val start = if (handled == null) list.today else list.today.plusDays(1)
                it.copy(today = list.today, petId = chip.id, handledToday = handled).withStart(start)
            }
        }

        /** 같은 시각이 있으면 넣지 않고 시트에 오류를 남긴다(RX-11). */
        private fun confirmTime(
            time: LocalTime,
            old: LocalTime?,
        ) = edit { state ->
            if (time != old && state.slots.any { it.time == time }) return@edit state.copy(timeError = time)
            val amount = state.slots.firstOrNull { it.time == old }?.amount ?: state.slots.lastOrNull()?.amount ?: 1.0
            val slots = (state.slots.filterNot { it.time == old } + DoseTime(time, amount)).sortedBy { it.time }
            state.withSlots(slots).copy(sheet = null, timeError = null)
        }

        /** 화면을 연 뒤 날이 바뀌어 고른 날짜가 지났는지(RX-12, RX-14) */
        private fun hasPastDate(state: PrescriptionFormUiState): Boolean {
            val today = list.today
            return (!state.isEditing && state.startDate < today) ||
                (state.endDate?.let { it < today } ?: false) ||
                (state.isEditing && state.kind == PrescriptionRepeatKind.EVERY_N_DAYS && state.nextDoseDate <= today)
        }

        private fun submit() {
            val state = _state.value
            if (!state.canSubmit) return
            val past = hasPastDate(state)
            edit { it.copy(showsPastDateError = past, today = list.today) }
            if (past) return
            val draft = PrescriptionDraft(state.rule, state.slots, state.startDate, state.endDate)
            val next = state.nextDoseDate.takeIf { state.kind == PrescriptionRepeatKind.EVERY_N_DAYS }
            val petId = state.petId.orEmpty()
            run(Submission.SAVE) {
                when (mode) {
                    is PrescriptionMode.Add ->
                        when (list.repository.prescribe(petId, medicationId, draft)) {
                            PrescriptionSaveOutcome.SAVED -> list.prescribed(route)
                            PrescriptionSaveOutcome.ALREADY_ACTIVE -> {
                                list.load()
                                throw AppError.Conflict(ApiConflict.Stale)
                            }
                        }
                    is PrescriptionMode.Edit -> {
                        list.repository.updatePrescription(mode.prescriptionId, draft, next)
                        list.prescriptionChanged(MedicationNotice.PrescriptionSaved, route)
                    }
                }
            }
        }

        private fun confirmEnd() {
            val id = (mode as? PrescriptionMode.Edit)?.prescriptionId ?: return
            edit { it.copy(dialog = null) }
            val pet = _state.value.petName
            run(Submission.END) {
                list.repository.endPrescription(id)
                list.prescriptionChanged(MedicationNotice.PrescriptionEnded(pet, id), route)
            }
        }

        private fun confirmDelete() {
            val id = (mode as? PrescriptionMode.Edit)?.prescriptionId ?: return
            edit { it.copy(dialog = null) }
            run(Submission.DELETE) {
                list.repository.deletePrescription(id)
                list.prescriptionChanged(null, route)
            }
        }

        /** 실패한 동작을 그대로 다시 한다 */
        private fun retry() {
            edit { it.copy(dialog = null) }
            when (failedSubmission) {
                Submission.SAVE -> submit()
                Submission.END -> confirmEnd()
                Submission.DELETE -> confirmDelete()
            }
        }

        private fun run(
            submission: Submission,
            block: suspend () -> Unit,
        ) {
            if (_state.value.isSubmitting) return
            failedSubmission = submission
            edit { it.copy(isSubmitting = true) }
            requests.detach {
                try {
                    block()
                } catch (e: AppError) {
                    failed(e)
                } finally {
                    edit { it.copy(isSubmitting = false) }
                }
            }
        }

        private suspend fun failed(error: AppError) {
            when {
                error == AppError.Forbidden || error == AppError.NotFound || error is AppError.Conflict -> list.rejected(error, route)
                list.currentRoute == route -> edit { it.copy(dialog = PrescriptionDialog.SaveFailure) }
                else -> list.saveFailedAfterLeaving()
            }
        }
    }
