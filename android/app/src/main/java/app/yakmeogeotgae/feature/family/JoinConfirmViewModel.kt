package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.JoinOutcome
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyRoute
import app.yakmeogeotgae.flow.JoinRejection
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JoinConfirmUiState(
    val familyName: String,
    val code: String,
    val isJoining: Boolean = false,
    /** 앞 화면의 참여가 아직 진행 중이다 */
    val isRequestBusy: Boolean = false,
    val showsSaveFailure: Boolean = false,
) {
    /** 요청은 한 번만 보낸다(AC-28). */
    val canJoin: Boolean get() = !isJoining && !isRequestBusy

    /** 코드와 가족 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "JoinConfirmUiState(joining=$isJoining)"
}

sealed interface JoinConfirmAction {
    data object Join : JoinConfirmAction

    data object DismissSaveFailure : JoinConfirmAction

    data object Retry : JoinConfirmAction
}

/**
 * B5-JoinConfirm. 가족 이름을 보여 주고 확인받아야 참여한다(FAM-13).
 * 참여 요청은 화면을 떠나도 끝까지 둔다. 서버가 참여를 처리했는데 앱이 모르면 안 되기 때문이다.
 * 거절과 실패는 화면을 떠났으면 버린다.
 */
@HiltViewModel(assistedFactory = JoinConfirmViewModel.Factory::class)
class JoinConfirmViewModel
    @AssistedInject
    constructor(
        @Assisted private val route: FamilyRoute.JoinConfirm,
        private val family: FamilyRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(route: FamilyRoute.JoinConfirm): JoinConfirmViewModel
        }

        private val _state = MutableStateFlow(JoinConfirmUiState(familyName = route.familyName, code = route.code))
        val state: StateFlow<JoinConfirmUiState> = _state.asStateFlow()

        /** 화면이 사라졌는지. 사라진 뒤의 거절과 실패는 버린다 */
        private var isGone = false

        init {
            viewModelScope.launch { requests.isBusy.collect { busy -> _state.update { it.copy(isRequestBusy = busy) } } }
        }

        fun onAction(action: JoinConfirmAction) {
            when (action) {
                JoinConfirmAction.Join -> join()
                JoinConfirmAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                JoinConfirmAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    join()
                }
            }
        }

        override fun onCleared() {
            isGone = true
        }

        private fun join() {
            if (!_state.value.canJoin) return
            _state.update { it.copy(isJoining = true) }
            val session = flow.session
            val started =
                requests.run {
                    try {
                        when (val outcome = family.join(route.check, route.code)) {
                            // 서버에서 이미 참여했으므로 화면을 떠났어도 그 가족으로 들어간다(AC-28).
                            is JoinOutcome.Joined -> if (flow.session == session) flow.joined(outcome.family)
                            JoinOutcome.InvalidCode -> reject(JoinRejection.InvalidCode)
                            JoinOutcome.Banned -> reject(JoinRejection.Banned)
                            is JoinOutcome.Limited -> reject(JoinRejection.Limited(outcome.until))
                        }
                    } catch (e: AppError) {
                        if (!isGone) _state.update { it.copy(showsSaveFailure = true) }
                    } finally {
                        _state.update { it.copy(isJoining = false) }
                    }
                }
            if (!started) _state.update { it.copy(isJoining = false) }
        }

        /** 거절은 화면을 떠났으면 버린다. 떠난 흐름의 경로를 바꾸지 않는다. */
        private fun reject(rejection: JoinRejection) {
            if (!isGone) flow.rejectJoin(rejection)
        }
    }
