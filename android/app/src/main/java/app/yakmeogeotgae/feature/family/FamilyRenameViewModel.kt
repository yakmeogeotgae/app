package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FamilyRenameUiState(
    val name: NameFieldState,
    /** 지금 가족 이름. 같으면 저장할 것이 없다 */
    val currentName: String,
    val isSubmitting: Boolean = false,
    /** `저장하지 못했어요` 다이얼로그(10-exceptions 7절) */
    val showsSaveFailure: Boolean = false,
) {
    /** 규칙에 맞고 지금 이름과 다를 때만 켠다(#65 AC-2). */
    val canSubmit: Boolean get() = !isSubmitting && name.isValid && name.normalized != currentName

    /** 가족 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "FamilyRenameUiState(submitting=$isSubmitting, failure=$showsSaveFailure)"
}

sealed interface FamilyRenameAction {
    data class ChangeName(
        val text: String,
    ) : FamilyRenameAction {
        override fun toString(): String = "ChangeName(<redacted>)"
    }

    data object Submit : FamilyRenameAction

    data object DismissSaveFailure : FamilyRenameAction

    data object Retry : FamilyRenameAction
}

/**
 * 가족 이름 바꾸기. 가족장만 연다(FAM-9, FAM-10). B4-FamilyName의 배치를 쓴다(spec #65). iOS `FamilyRenameViewModel`과 같다.
 * 저장 요청은 화면을 떠나도 끝까지 둔다(#67 AC-11).
 */
@HiltViewModel(assistedFactory = FamilyRenameViewModel.Factory::class)
class FamilyRenameViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        private val repository: FamilyRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(family: Family): FamilyRenameViewModel
        }

        private val _state = MutableStateFlow(FamilyRenameUiState(NameFieldState(family.name), currentName = family.name))
        val state: StateFlow<FamilyRenameUiState> = _state.asStateFlow()
        private val name = NameFieldEditor(viewModelScope) { change -> _state.update { it.copy(name = change(it.name)) } }

        /** 마지막으로 보낸 이름. `다시 시도`는 이 값을 그대로 보낸다 */
        private var sentName: String? = null

        /** 화면을 떠났다. 늦게 온 결과는 그새 다시 연 화면을 닫지 않는다(#67 AC-11) */
        private var isCleared = false

        init {
            name.change(family.name)
        }

        override fun onCleared() {
            isCleared = true
        }

        fun onAction(action: FamilyRenameAction) {
            when (action) {
                is FamilyRenameAction.ChangeName -> name.change(action.text)
                FamilyRenameAction.Submit -> if (_state.value.canSubmit) send(_state.value.name.normalized)
                FamilyRenameAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                FamilyRenameAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    sentName?.let(::send)
                }
            }
        }

        private fun send(text: String) {
            if (_state.value.isSubmitting) return
            sentName = text
            _state.update { it.copy(isSubmitting = true) }
            val session = flow.session
            requests.detach {
                try {
                    val renamed = repository.rename(family.id, text)
                    if (flow.session == session) flow.familyRenamed(renamed, closesScreen = !isCleared)
                } catch (e: AppError) {
                    if (flow.session == session) handle(e)
                } finally {
                    _state.update { it.copy(isSubmitting = false) }
                }
            }
        }

        private fun handle(error: AppError) {
            when (error) {
                AppError.Forbidden -> flow.rejectRename(family.id, closesScreen = !isCleared)
                AppError.NotFound -> flow.leaveFamily(family.id)
                AppError.Offline, AppError.Server, AppError.Unauthorized, is AppError.Conflict, is AppError.Cooldown ->
                    _state.update { it.copy(showsSaveFailure = true) }
            }
        }
    }
