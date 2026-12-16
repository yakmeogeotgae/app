package app.yakmeogeotgae.feature.medication

import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.core.data.api.AppError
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

sealed interface MedicationDetailDialog {
    data class ConfirmDelete(
        val name: String,
    ) : MedicationDetailDialog {
        override fun toString(): String = "ConfirmDelete(<redacted>)"
    }

    data object CannotDelete : MedicationDetailDialog

    data object SaveFailure : MedicationDetailDialog
}

data class MedicationDetailUiState(
    val dialog: MedicationDetailDialog? = null,
    val isDeleting: Boolean = false,
)

sealed interface MedicationDetailAction {
    data object DeleteTapped : MedicationDetailAction

    data object ConfirmDelete : MedicationDetailAction

    data object CloseDialog : MedicationDetailAction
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
