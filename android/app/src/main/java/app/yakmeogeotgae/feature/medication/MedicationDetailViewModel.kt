package app.yakmeogeotgae.feature.medication

import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.medication.PrescriptionSaveOutcome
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

sealed interface MedicationDetailDialog {
    data class ConfirmDelete(
        val name: String,
    ) : MedicationDetailDialog {
        override fun toString(): String = "ConfirmDelete(<redacted>)"
    }

    data object CannotDelete : MedicationDetailDialog

    data object SaveFailure : MedicationDetailDialog

    data object RestartFailure : MedicationDetailDialog

    data class AlreadyActive(
        val pet: String,
        val medication: String,
        val prescriptionId: String,
    ) : MedicationDetailDialog {
        override fun toString(): String = "AlreadyActive(<redacted>)"
    }
}

/** 다시 먹이기 시트(RX-8). [endDate]는 새 시작일보다 앞이면 비운다. */
data class MedicationRestart(
    val prescriptionId: String,
    val endDate: LocalDate?,
    val clearedEnd: Boolean,
    val isPickingEnd: Boolean = false,
)

data class MedicationDetailUiState(
    val dialog: MedicationDetailDialog? = null,
    val isDeleting: Boolean = false,
    val restart: MedicationRestart? = null,
    val isRestarting: Boolean = false,
)

sealed interface MedicationDetailAction {
    data object DeleteTapped : MedicationDetailAction

    data object ConfirmDelete : MedicationDetailAction

    data object CloseDialog : MedicationDetailAction

    data object PrescribeTapped : MedicationDetailAction

    data class PrescriptionTapped(
        val prescriptionId: String,
    ) : MedicationDetailAction

    data class RestartTapped(
        val prescriptionId: String,
    ) : MedicationDetailAction

    data object PickRestartEnd : MedicationDetailAction

    data class SetRestartEnd(
        val endDate: LocalDate?,
    ) : MedicationDetailAction

    data object DismissRestart : MedicationDetailAction

    data object ConfirmRestart : MedicationDetailAction

    data class ShowPrescription(
        val prescriptionId: String,
    ) : MedicationDetailAction
}

/** D2-MedDetail. 약 삭제는 가족장만 하고, 처방한 적이 없는 약만 지운다(RX-18, RX-19). iOS `MedicationDetailViewModel`과 같다. */
@HiltViewModel(assistedFactory = MedicationDetailViewModel.Factory::class)
class MedicationDetailViewModel
    @AssistedInject
    constructor(
        @Assisted private val list: MedicationListViewModel,
        @Assisted private val medicationId: String,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                list: MedicationListViewModel,
                medicationId: String,
            ): MedicationDetailViewModel
        }

        private val _state = MutableStateFlow(MedicationDetailUiState())
        val state: StateFlow<MedicationDetailUiState> = _state.asStateFlow()

        fun onAction(action: MedicationDetailAction) {
            when (action) {
                MedicationDetailAction.DeleteTapped -> deleteTapped()
                MedicationDetailAction.ConfirmDelete -> delete()
                MedicationDetailAction.CloseDialog -> _state.update { it.copy(dialog = null) }
                MedicationDetailAction.PrescribeTapped -> list.prescribe(medicationId)
                is MedicationDetailAction.PrescriptionTapped -> list.editPrescription(action.prescriptionId)
                is MedicationDetailAction.RestartTapped -> restartTapped(action.prescriptionId)
                MedicationDetailAction.PickRestartEnd -> _state.update { it.copy(restart = it.restart?.copy(isPickingEnd = true)) }
                is MedicationDetailAction.SetRestartEnd ->
                    _state.update { it.copy(restart = it.restart?.copy(endDate = action.endDate, isPickingEnd = false)) }
                MedicationDetailAction.DismissRestart -> _state.update { it.copy(restart = null) }
                MedicationDetailAction.ConfirmRestart -> confirmRestart()
                is MedicationDetailAction.ShowPrescription -> {
                    _state.update { it.copy(dialog = null) }
                    list.showPrescription(action.prescriptionId)
                }
            }
        }

        /** 실패한 다시 먹이기를 그대로 다시 하려고 남긴다 */
        private var lastRestart: MedicationRestart? = null

        /** 같은 약의 진행 중인 처방이 있으면 시트 대신 알린다(RX-17). */
        private fun restartTapped(prescriptionId: String) {
            val snapshot = list.state.value.snapshot ?: return
            val prescription = snapshot.prescription(prescriptionId) ?: return
            val medication = snapshot.medication(medicationId) ?: return
            val ongoing = snapshot.ongoingPrescription(prescription.petId, medicationId, list.today)
            if (ongoing != null) {
                val pet = snapshot.pet(prescription.petId)?.name.orEmpty()
                _state.update { it.copy(dialog = MedicationDetailDialog.AlreadyActive(pet, medication.name, ongoing.id)) }
                return
            }
            val start = list.today.plusDays(1)
            val kept = prescription.endDate?.takeIf { it >= start }
            _state.update {
                it.copy(restart = MedicationRestart(prescriptionId, kept, clearedEnd = prescription.endDate != null && kept == null))
            }
        }

        private fun confirmRestart() {
            val request = _state.value.restart ?: lastRestart ?: return
            if (_state.value.isRestarting) return
            // 0시가 지나 종료일이 새 시작일(내일)보다 앞서면 보내지 않고, 비운 시트를 다시 보인다(RX-8).
            if (request.endDate != null && request.endDate < list.today.plusDays(1)) {
                val cleared = MedicationRestart(request.prescriptionId, endDate = null, clearedEnd = true)
                _state.update { it.copy(restart = cleared, dialog = null) }
                return
            }
            lastRestart = request
            _state.update { it.copy(restart = null, dialog = null, isRestarting = true) }
            val route = MedicationRoute.EditPrescription(request.prescriptionId)
            requests.detach {
                try {
                    val outcome = list.repository.reactivatePrescription(request.prescriptionId, request.endDate)
                    list.load()
                    if (outcome == PrescriptionSaveOutcome.ALREADY_ACTIVE) list.rejected(AppError.Conflict(ApiConflict.Stale), route)
                } catch (e: AppError) {
                    when {
                        e == AppError.Forbidden || e == AppError.NotFound || e is AppError.Conflict -> list.rejected(e, route)
                        list.currentRoute == MedicationRoute.Detail(medicationId) ->
                            _state.update { it.copy(dialog = MedicationDetailDialog.RestartFailure) }
                        else -> list.saveFailedAfterLeaving()
                    }
                } finally {
                    _state.update { it.copy(isRestarting = false) }
                }
            }
        }

        private fun deleteTapped() {
            val detail = list.state.value.details[medicationId] ?: return
            if (!detail.canDelete || _state.value.isDeleting) return
            val dialog =
                if (detail.isLocked) MedicationDetailDialog.CannotDelete else MedicationDetailDialog.ConfirmDelete(detail.name)
            _state.update { it.copy(dialog = dialog) }
        }

        private fun delete() {
            if (_state.value.isDeleting) return
            _state.update { it.copy(dialog = null, isDeleting = true) }
            val route = MedicationRoute.Detail(medicationId)
            requests.detach {
                try {
                    list.repository.delete(medicationId)
                    list.deleted(medicationId)
                } catch (e: AppError) {
                    when {
                        e == AppError.Forbidden || e == AppError.NotFound || e is AppError.Conflict -> list.rejected(e, route)
                        list.currentRoute == route -> _state.update { it.copy(dialog = MedicationDetailDialog.SaveFailure) }
                        else -> list.saveFailedAfterLeaving()
                    }
                } finally {
                    _state.update { it.copy(isDeleting = false) }
                }
            }
        }
    }
