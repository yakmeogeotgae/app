package app.yakmeogeotgae.feature.medication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.medication.MedicationSaveOutcome
import app.yakmeogeotgae.core.domain.medication.MedicationNameError
import app.yakmeogeotgae.core.domain.medication.MedicationRules
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.feature.start.StartTiming
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.MedicationRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddMedicationUiState(
    val isEditing: Boolean = false,
    /** 처방한 적이 있는 약은 메모만 고친다(RX-22) */
    val isLocked: Boolean = false,
    val name: String = "",
    val unit: DoseUnit = DoseUnit.TABLET,
    val memo: String = "",
    /** 입력을 멈추고 0.4초 뒤에 보이는 이름 오류(10-exceptions 0절) */
    val visibleNameError: MedicationNameError? = null,
    /** 입력을 멈추고 0.4초 뒤에 보이는 메모 길이 오류(10-exceptions 0절) */
    val showsMemoError: Boolean = false,
    /** 자기를 뺀 같은 가족의 약과 이름이 같다 */
    val isDuplicate: Boolean = false,
    val isSubmitting: Boolean = false,
    val showsSaveFailure: Boolean = false,
) {
    val nameCount: Int get() = MedicationRules.nameCount(name)

    val memoCount: Int get() = MedicationRules.memoCount(memo)

    val isMemoValid: Boolean get() = MedicationRules.isValidMemo(memo)

    val canSubmit: Boolean
        get() =
            (isLocked || (MedicationRules.validateName(name) == null && !isDuplicate)) && isMemoValid && !isSubmitting

    /** 약 이름과 메모를 로그에 남기지 않는다. */
    override fun toString(): String = "AddMedicationUiState(editing=$isEditing, locked=$isLocked, submitting=$isSubmitting)"
}

sealed interface AddMedicationAction {
    data class ChangeName(
        val text: String,
    ) : AddMedicationAction {
        override fun toString(): String = "ChangeName(<redacted>)"
    }

    data class SelectUnit(
        val unit: DoseUnit,
    ) : AddMedicationAction

    data class ChangeMemo(
        val text: String,
    ) : AddMedicationAction {
        override fun toString(): String = "ChangeMemo(<redacted>)"
    }

    /** [opensDetail]이면 저장한 약의 상세를 연다(#25 AC-8) */
    data class Submit(
        val opensDetail: Boolean,
    ) : AddMedicationAction

    data object DismissSaveFailure : AddMedicationAction

    data object Retry : AddMedicationAction
}

/**
 * App-3-AddMedication. 약을 등록하거나 고친다(RX-10, RX-15, RX-16, RX-22). iOS `AddMedicationViewModel`과 같다.
 * 저장 요청은 화면을 떠나도 끝까지 둔다.
 */
@HiltViewModel(assistedFactory = AddMedicationViewModel.Factory::class)
class AddMedicationViewModel
    @AssistedInject
    constructor(
        @Assisted private val list: MedicationListViewModel,
        /** 고치는 약. 등록이면 null이다 */
        @Assisted private val medicationId: String?,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                list: MedicationListViewModel,
                medicationId: String?,
            ): AddMedicationViewModel
        }

        private val route: MedicationRoute = medicationId?.let(MedicationRoute::Edit) ?: MedicationRoute.Add

        /** 서버가 같은 이름이라고 거절한 이름(409) */
        private var rejectedName: String? = null
        private var validation: Job? = null
        private var memoValidation: Job? = null
        private var lastOpensDetail = false

        private val _state = MutableStateFlow(initialState())
        val state: StateFlow<AddMedicationUiState> = _state.asStateFlow()

        private fun initialState(): AddMedicationUiState {
            val snapshot = list.state.value.snapshot
            val medication = medicationId?.let { snapshot?.medication(it) }
            val state = AddMedicationUiState(isEditing = medicationId != null)
            return if (medication == null) {
                state
            } else {
                state.copy(
                    isLocked = snapshot?.isPrescribed(medication.id) == true,
                    name = medication.name,
                    unit = medication.unit,
                    memo = medication.memo.orEmpty(),
                )
            }
        }

        fun onAction(action: AddMedicationAction) {
            when (action) {
                is AddMedicationAction.ChangeName -> changeName(action.text)
                is AddMedicationAction.SelectUnit -> _state.update { if (it.isLocked) it else it.copy(unit = action.unit) }
                is AddMedicationAction.ChangeMemo -> changeMemo(action.text)
                is AddMedicationAction.Submit -> submit(action.opensDetail)
                AddMedicationAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                AddMedicationAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    submit(lastOpensDetail)
                }
            }
        }

        private fun isDuplicate(name: String): Boolean {
            if (_state.value.isLocked) return false
            if (rejectedName?.let { MedicationRules.isSameName(it, name) } == true) return true
            return list.state.value.snapshot?.medications.orEmpty().any {
                it.id != medicationId && MedicationRules.isSameName(it.name, name)
            }
        }

        private fun changeName(text: String) {
            if (text == _state.value.name || _state.value.isLocked) return
            validation?.cancel()
            val duplicate = isDuplicate(text)
            _state.update { it.copy(name = text, visibleNameError = null, isDuplicate = duplicate) }
            val error = MedicationRules.validateName(text) ?: return
            validation =
                viewModelScope.launch {
                    delay(StartTiming.ERROR_DELAY_MS)
                    _state.update { it.copy(visibleNameError = error) }
                }
        }

        private fun changeMemo(text: String) {
            if (text == _state.value.memo) return
            memoValidation?.cancel()
            _state.update { it.copy(memo = text, showsMemoError = false) }
            if (_state.value.isMemoValid) return
            memoValidation =
                viewModelScope.launch {
                    delay(StartTiming.ERROR_DELAY_MS)
                    _state.update { it.copy(showsMemoError = true) }
                }
        }

        private fun submit(opensDetail: Boolean) {
            val current = _state.value
            if (!current.canSubmit) return
            lastOpensDetail = opensDetail
            _state.update { it.copy(isSubmitting = true) }
            requests.detach {
                try {
                    val outcome =
                        if (medicationId == null) {
                            list.repository.create(list.family.id, current.name, current.unit, current.memo)
                        } else {
                            list.repository.update(medicationId, current.name, current.unit, current.memo)
                        }
                    when (outcome) {
                        is MedicationSaveOutcome.Saved -> list.saved(outcome.medication, route, opensDetail)
                        MedicationSaveOutcome.DuplicateName -> {
                            rejectedName = MedicationRules.normalize(current.name)
                            _state.update { it.copy(isDuplicate = isDuplicate(it.name)) }
                        }
                    }
                } catch (e: AppError) {
                    when {
                        e == AppError.Forbidden || e == AppError.NotFound || e is AppError.Conflict -> list.rejected(e, route)
                        list.currentRoute == route -> _state.update { it.copy(showsSaveFailure = true) }
                        else -> list.saveFailedAfterLeaving()
                    }
                } finally {
                    _state.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }
