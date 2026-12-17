package app.yakmeogeotgae.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.WithdrawDraft
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SettingsLoadState { LOADING, LOADED, FAILED }

data class SettingsUiState(
    val loadState: SettingsLoadState = SettingsLoadState.LOADING,
    val member: Member? = null,
    /** 이 기기에서 로그인한 수단. 모르면 null이다(AC-3) */
    val provider: SocialProvider? = null,
    /** 로그아웃 다이얼로그(10-exceptions 1절) */
    val showsLogoutDialog: Boolean = false,
    /** 탈퇴 준비 중. 이동안 다시 눌러도 요청하지 않는다(AC-18) */
    val isPreparingWithdraw: Boolean = false,
    /** 관리 실패 토스트의 번호. 띄우면 지운다 */
    val offlineToast: Long? = null,
) {
    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "SettingsUiState($loadState, provider=$provider, preparing=$isPreparingWithdraw)"
}

sealed interface SettingsAction {
    data object Load : SettingsAction

    data object EditProfile : SettingsAction

    data object RequestLogout : SettingsAction

    data object DismissLogout : SettingsAction

    data object ConfirmLogout : SettingsAction

    /** `탈퇴하기`와 관리 실패 토스트의 `다시 시도` */
    data object Withdraw : SettingsAction

    data class ToastShown(
        val id: Long,
    ) : SettingsAction
}

/** G1-Settings. 내 프로필, 로그아웃, 탈퇴(MEM-5, MEM-14, MEM-17). iOS `SettingsViewModel`과 같다. */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val account: AccountRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SettingsUiState())
        val state: StateFlow<SettingsUiState> = _state.asStateFlow()
        private var loadJob: Job? = null
        private var withdrawJob: Job? = null
        private var isSigningOut = false
        private var nextToastId = 0L

        fun onAction(action: SettingsAction) {
            when (action) {
                SettingsAction.Load -> load()
                SettingsAction.EditProfile -> editProfile()
                SettingsAction.RequestLogout -> _state.update { it.copy(showsLogoutDialog = true) }
                SettingsAction.DismissLogout -> _state.update { it.copy(showsLogoutDialog = false) }
                SettingsAction.ConfirmLogout -> logout()
                SettingsAction.Withdraw -> withdraw()
                is SettingsAction.ToastShown -> _state.update { if (it.offlineToast == action.id) it.copy(offlineToast = null) else it }
            }
        }

        /** 이미 보인 값이 있으면 실패해도 그대로 둔다(AC-6). */
        private fun load() {
            loadJob?.cancel()
            if (_state.value.member == null) _state.update { it.copy(loadState = SettingsLoadState.LOADING) }
            loadJob =
                viewModelScope.launch {
                    try {
                        val member = account.me()
                        val provider = account.loginProvider()
                        _state.update { it.copy(loadState = SettingsLoadState.LOADED, member = member, provider = provider) }
                        runLaunchAction()
                    } catch (e: AppError) {
                        if (_state.value.member == null) _state.update { it.copy(loadState = SettingsLoadState.FAILED) }
                    }
                }
        }

        /** 설정을 떠나므로 탈퇴 준비를 멈춘다. 늦게 온 계획이 돌아온 설정 위에 열리지 않는다(AC-18). */
        private fun editProfile() {
            val member = _state.value.member ?: return
            withdrawJob?.cancel()
            flow.showMyProfile(member)
        }

        /** 서버의 결과와 상관없이 이 기기는 로그아웃된다(AC-14). */
        private fun logout() {
            _state.update { it.copy(showsLogoutDialog = false) }
            if (isSigningOut) return
            isSigningOut = true
            // 먼저 세션을 끝내고 로그인 화면으로 간다(AC-15). 기기 값 지우기와 서버 로그아웃은 화면보다 오래 산다.
            flow.signOut()
            requests.detach { account.signOut() }
        }

        /** 다음 가족장이 필요한 가족을 불러와 G5나 G6으로 간다(AC-16, AC-17). */
        private fun withdraw(fillsChoices: Boolean = false) {
            if (_state.value.isPreparingWithdraw) return
            _state.update { it.copy(isPreparingWithdraw = true) }
            withdrawJob =
                viewModelScope.launch {
                    try {
                        var draft = WithdrawDraft(account.withdrawalPlan())
                        // 디버그 시작 화면(withdraw)은 첫 구성원을 골라 G6까지 간다.
                        while (fillsChoices) {
                            val choice = draft.pendingChoice ?: break
                            draft = draft.choosing(choice.candidates.first().id)
                        }
                        flow.showWithdraw(draft)
                    } catch (e: AppError) {
                        nextToastId += 1
                        _state.update { it.copy(offlineToast = nextToastId) }
                    } finally {
                        _state.update { it.copy(isPreparingWithdraw = false) }
                    }
                }
        }

        private fun runLaunchAction() {
            when (flow.consumeSettingsLaunchAction()) {
                LaunchScreen.MY_PROFILE -> _state.value.member?.let(flow::showMyProfile)
                LaunchScreen.NEXT_LEADER -> withdraw()
                LaunchScreen.WITHDRAW -> withdraw(fillsChoices = true)
                else -> Unit
            }
        }
    }
