package app.yakmeogeotgae.feature.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.LoginOutcome
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    /** 로그인 중. 다시 눌러도 요청을 보내지 않는다(AC-10) */
    val isSigningIn: Boolean = false,
    /** 로그인하지 못한 수단. 있으면 다이얼로그를 보여 준다(AC-9) */
    val failedProvider: SocialProvider? = null,
    /** 회원이 아니다. 화면이 약관으로 가고 [LoginAction.SignupShown]으로 되돌린다(AC-7) */
    val needsSignup: Boolean = false,
)

sealed interface LoginAction {
    data class SignIn(
        val provider: SocialProvider,
    ) : LoginAction

    data object DismissFailure : LoginAction

    data object SignupShown : LoginAction
}

/** App-1-Login. 소셜 로그인 뒤 회원이면 들어가고, 아니면 가입을 시작한다(MEM-1, MEM-3). */
@HiltViewModel
class LoginViewModel
    @Inject
    constructor(
        private val socialLogin: SocialLoginClient,
        private val auth: AuthRepository,
        private val flow: AppFlow,
    ) : ViewModel() {
        private val _state = MutableStateFlow(LoginUiState())
        val state: StateFlow<LoginUiState> = _state.asStateFlow()

        fun onAction(action: LoginAction) {
            when (action) {
                is LoginAction.SignIn -> signIn(action.provider)
                LoginAction.DismissFailure -> _state.update { it.copy(failedProvider = null) }
                LoginAction.SignupShown -> _state.update { it.copy(needsSignup = false) }
            }
        }

        private fun signIn(provider: SocialProvider) {
            if (_state.value.isSigningIn) return
            _state.update { it.copy(isSigningIn = true) }
            viewModelScope.launch {
                try {
                    performSignIn(provider)
                } finally {
                    _state.update { it.copy(isSigningIn = false) }
                }
            }
        }

        private suspend fun performSignIn(provider: SocialProvider) {
            val providerToken =
                try {
                    socialLogin.signIn(provider)
                } catch (e: SocialLoginError.Canceled) {
                    return // 취소하면 조용히 머문다(10-exceptions 1절)
                } catch (e: SocialLoginError.Failed) {
                    _state.update { it.copy(failedProvider = provider) }
                    return
                }
            try {
                when (val outcome = auth.login(provider, providerToken)) {
                    is LoginOutcome.SignedIn -> flow.go(outcome.destination)
                    LoginOutcome.NeedsSignup -> {
                        flow.startSignup(provider, providerToken)
                        _state.update { it.copy(needsSignup = true) }
                    }
                }
            } catch (e: AppError) {
                // 소셜 로그인 확인에 실패하면 안내를 보여 주고 다시 시작한다(features/member-login.md).
                _state.update { it.copy(failedProvider = provider) }
            }
        }
    }
