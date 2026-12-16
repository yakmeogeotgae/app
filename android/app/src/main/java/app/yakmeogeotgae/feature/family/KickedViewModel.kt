package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.flow.AppFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class KickedUiState(
    /** 남은 안내. 첫 안내를 보여 준다 */
    val notices: List<RemovalNotice> = emptyList(),
    val isWorking: Boolean = false,
    val showsSaveFailure: Boolean = false,
) {
    val notice: RemovalNotice? get() = notices.firstOrNull()
}

sealed interface KickedAction {
    data object Confirm : KickedAction

    data object DismissSaveFailure : KickedAction

    data object Retry : KickedAction
}

/** B6-Kicked. 내보내진 가족마다 한 번씩 알려 준다(NOTI-6). 안내는 `AppFlow`가 스플래시에서 받아 둔다. */
@HiltViewModel
class KickedViewModel
    @Inject
    constructor(
        private val family: FamilyRepository,
        private val flow: AppFlow,
    ) : ViewModel() {
        private val _state = MutableStateFlow(KickedUiState(notices = flow.removalNotices))
        val state: StateFlow<KickedUiState> = _state.asStateFlow()

        fun onAction(action: KickedAction) {
            when (action) {
                KickedAction.Confirm -> confirm()
                KickedAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                KickedAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    confirm()
                }
            }
        }

        /** 서버의 확인 처리는 다시 확인해도 성공이다(404를 성공으로 본다). */
        private fun confirm() {
            val current = _state.value
            val notice = current.notice
            if (current.isWorking || notice == null) return
            _state.update { it.copy(isWorking = true) }
            viewModelScope.launch {
                try {
                    family.confirmRemoval(notice)
                    if (current.notices.size > 1) {
                        _state.update { it.copy(notices = it.notices.drop(1)) }
                    } else {
                        // 마지막 안내는 갈 가족을 읽은 뒤에 지운다. 읽지 못하면 안내를 남겨 `다시 시도`가 처음부터 다시 한다.
                        val session = flow.session
                        val next = family.currentFamily()
                        _state.update { it.copy(notices = emptyList()) }
                        if (flow.session == session) flow.finishRemovalNotices(next)
                    }
                } catch (e: AppError) {
                    _state.update { it.copy(showsSaveFailure = true) }
                } finally {
                    _state.update { it.copy(isWorking = false) }
                }
            }
        }
    }
