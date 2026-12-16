package app.yakmeogeotgae.feature.settings

import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.account.WithdrawOutcome
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.model.WithdrawDraft
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyToast
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.LaunchScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class WithdrawUiState(
    /** `위 내용을 확인했어요` */
    val confirmed: Boolean = false,
    val isWithdrawing: Boolean = false,
    /** 관리 실패 토스트의 번호. 띄우면 지운다 */
    val offlineToast: Long? = null,
    /** 값이 없으면(프로세스를 다시 만듦) 화면을 닫는다 */
    val isMissing: Boolean = false,
) {
    /** 체크했을 때만 켠다(AC-23). */
    val canWithdraw: Boolean get() = confirmed && !isWithdrawing && !isMissing
}

sealed interface WithdrawAction {
    data object ToggleConfirm : WithdrawAction

    data object Withdraw : WithdrawAction

    /** 관리 실패 토스트의 `다시 시도`. 그사이 체크를 풀었어도 같은 요청을 다시 보낸다(AC-26) */
    data object Retry : WithdrawAction

    data class ToastShown(
        val id: Long,
    ) : WithdrawAction
}

/** G6-Withdraw. 확인을 체크하고 탈퇴한다(MEM-14, MEM-15, FAM-22). iOS `WithdrawViewModel`과 같다. */
@HiltViewModel
class WithdrawViewModel
    @Inject
    constructor(
        private val account: AccountRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        private val draft = flow.withdrawDraft
        private val _state =
            MutableStateFlow(
                WithdrawUiState(
                    confirmed = launch.options.screen == LaunchScreen.WITHDRAW && launch.options.fillsDesignSample,
                    isMissing = draft == null,
                ),
            )
        val state: StateFlow<WithdrawUiState> = _state.asStateFlow()
        private var nextToastId = 0L

        /** 화면을 떠났는지. 떠난 뒤의 409는 화면을 다시 열지 않는다 */
        private var isGone = false

        fun onAction(action: WithdrawAction) {
            when (action) {
                WithdrawAction.ToggleConfirm -> _state.update { it.copy(confirmed = !it.confirmed) }
                WithdrawAction.Withdraw -> if (_state.value.canWithdraw) withdraw()
                WithdrawAction.Retry -> withdraw()
                is WithdrawAction.ToastShown -> _state.update { if (it.offlineToast == action.id) it.copy(offlineToast = null) else it }
            }
        }

        private fun withdraw() {
            val current = draft ?: return
            if (_state.value.isWithdrawing) return
            _state.update { it.copy(isWithdrawing = true) }
            // 서버에서 탈퇴했으면 화면을 떠났어도 로그인 화면으로 가야 한다.
            requests.detach {
                try {
                    val outcome =
                        account.withdraw(current.nextLeaders) { outcome ->
                            flow.signOut(FamilyToast.Withdrawn.takeIf { outcome == WithdrawOutcome.WITHDRAWN })
                        }
                    if (outcome == WithdrawOutcome.NEEDS_NEXT_LEADER) {
                        val plan = account.withdrawalPlan()
                        if (!isGone) flow.restartWithdraw(WithdrawDraft(plan))
                    }
                } catch (e: AppError) {
                    nextToastId += 1
                    _state.update { it.copy(offlineToast = nextToastId) }
                } finally {
                    _state.update { it.copy(isWithdrawing = false) }
                }
            }
        }

        override fun onCleared() {
            isGone = true
        }
    }
