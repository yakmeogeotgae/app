package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchOptionsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilyNameUiState(
    val name: NameFieldState = NameFieldState(),
    val isSubmitting: Boolean = false,
    /** 이 화면이나 앞 화면의 만들기·참여 요청이 진행 중이다 */
    val isRequestBusy: Boolean = false,
    /** `저장하지 못했어요` 다이얼로그(10-exceptions 7절) */
    val showsSaveFailure: Boolean = false,
) {
    /** 이름이 규칙에 맞을 때만 켠다(10-exceptions 0절). 요청 중에는 끈다(AC-9). */
    val canSubmit: Boolean get() = name.isValid && !isSubmitting && !isRequestBusy
}

sealed interface FamilyNameAction {
    data class ChangeName(
        val text: String,
    ) : FamilyNameAction {
        override fun toString(): String = "ChangeName(<redacted>)"
    }

    /** 추천 칩(B4) */
    data class Choose(
        val suggestion: String,
    ) : FamilyNameAction

    data object Submit : FamilyNameAction

    data object DismissSaveFailure : FamilyNameAction

    data object Retry : FamilyNameAction
}

/**
 * B4-FamilyName. 가족 이름을 정해 가족을 만든다(FAM-8, FAM-10).
 * 만드는 요청은 화면을 떠나도 끝까지 둔다. 서버에 가족이 생긴 뒤 앱이 모르면 다시 만들어 가족이 둘 된다(AC-9).
 */
@HiltViewModel
class FamilyNameViewModel
    @Inject
    constructor(
        private val family: FamilyRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        private val _state = MutableStateFlow(FamilyNameUiState())
        val state: StateFlow<FamilyNameUiState> = _state.asStateFlow()
        private val name = NameFieldEditor(viewModelScope) { change -> _state.update { it.copy(name = change(it.name)) } }

        init {
            viewModelScope.launch { requests.isBusy.collect { busy -> _state.update { it.copy(isRequestBusy = busy) } } }
            if (launch.options.fillsDesignSample) name.change(SUGGESTIONS.first())
        }

        fun onAction(action: FamilyNameAction) {
            when (action) {
                is FamilyNameAction.ChangeName -> name.change(action.text)
                is FamilyNameAction.Choose -> name.change(action.suggestion)
                FamilyNameAction.Submit -> submit()
                FamilyNameAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                FamilyNameAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    submit()
                }
            }
        }

        private fun submit() {
            val current = _state.value
            if (!current.canSubmit) return
            val text = current.name.normalized
            _state.update { it.copy(isSubmitting = true) }
            val session = flow.session
            val started =
                requests.run {
                    try {
                        val created = family.create(text)
                        if (flow.session == session) flow.familyCreated(created)
                    } catch (e: AppError) {
                        // 오프라인, 5xx. 적은 이름은 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
                        _state.update { it.copy(showsSaveFailure = true) }
                    } finally {
                        _state.update { it.copy(isSubmitting = false) }
                    }
                }
            if (!started) _state.update { it.copy(isSubmitting = false) }
        }

        companion object {
            /** B4 시안의 추천 칩 */
            val SUGGESTIONS = listOf("콩이네", "우리 가족", "본가")
        }
    }
