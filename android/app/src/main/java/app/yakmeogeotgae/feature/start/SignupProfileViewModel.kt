package app.yakmeogeotgae.feature.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.launch.LaunchOptionsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignupProfileUiState(
    /** 고른 아이콘. 처음에는 아무것도 골라 두지 않는다(10-exceptions 1절) */
    val selectedIcon: String? = null,
    val nickname: String = "",
    /** 칸 아래에 보이는 오류. 입력을 멈추고 0.4초 뒤에 바뀐다(10-exceptions 0절) */
    val visibleError: NicknameError? = null,
    val isSubmitting: Boolean = false,
    /** `저장하지 못했어요` 다이얼로그(10-exceptions 7절) */
    val showsSaveFailure: Boolean = false,
) {
    /** 줄인 닉네임의 글자 수(MEM-7) */
    val count: Int get() = NicknameRules.count(nickname)

    val maxLength: Int get() = NicknameRules.MAX_LENGTH

    /** 아이콘을 골랐고 닉네임이 규칙에 맞을 때만 켠다(10-exceptions 0절) */
    val canSubmit: Boolean get() = selectedIcon != null && NicknameRules.validate(nickname) == null && !isSubmitting

    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "SignupProfileUiState(icon=$selectedIcon, error=$visibleError, submitting=$isSubmitting)"
}

sealed interface SignupProfileAction {
    data class SelectIcon(
        val code: String,
    ) : SignupProfileAction

    data class ChangeNickname(
        val text: String,
    ) : SignupProfileAction {
        override fun toString(): String = "ChangeNickname(<redacted>)"
    }

    data object Submit : SignupProfileAction

    data object DismissSaveFailure : SignupProfileAction

    data object Retry : SignupProfileAction
}

/** A2-SignupProfile. 아이콘과 닉네임을 정해 가입한다(MEM-3, MEM-7, MEM-8, MEM-11). */
@HiltViewModel
class SignupProfileViewModel
    @Inject
    constructor(
        private val auth: AuthRepository,
        private val flow: AppFlow,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        /** 가입에 쓸 소셜 로그인 결과. 약관을 지나 왔으면 있다 */
        private val draft = flow.signupDraft
        private val _state = MutableStateFlow(SignupProfileUiState())
        val state: StateFlow<SignupProfileUiState> = _state.asStateFlow()
        private var validationJob: Job? = null

        init {
            val options = launch.options
            if (options.fillsDesignSample) {
                _state.update { it.copy(selectedIcon = "cloud", nickname = "태풍") }
            }
            options.sampleNickname?.let(::changeNickname)
        }

        fun onAction(action: SignupProfileAction) {
            when (action) {
                is SignupProfileAction.SelectIcon -> _state.update { it.copy(selectedIcon = action.code) }
                is SignupProfileAction.ChangeNickname -> changeNickname(action.text)
                SignupProfileAction.Submit -> submit()
                SignupProfileAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                SignupProfileAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    submit()
                }
            }
        }

        private fun submit() {
            val current = _state.value
            val icon = current.selectedIcon
            if (!current.canSubmit || icon == null || draft == null) return
            _state.update { it.copy(isSubmitting = true) }
            val request =
                SignupRequest(
                    provider = draft.provider,
                    providerToken = draft.providerToken,
                    nickname = NicknameRules.normalize(current.nickname),
                    profileIcon = icon,
                    termsAgreed = true,
                    privacyAgreed = true,
                    ageConfirmed = true,
                )
            viewModelScope.launch {
                try {
                    flow.go(auth.signup(request))
                } catch (e: AppError) {
                    // 오프라인, 5xx. 적은 내용은 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
                    _state.update { it.copy(showsSaveFailure = true) }
                } finally {
                    _state.update { it.copy(isSubmitting = false) }
                }
            }
        }

        private fun changeNickname(text: String) {
            _state.update { it.copy(nickname = text) }
            validationJob?.cancel()
            val error = NicknameRules.validate(text)
            if (error == null) {
                _state.update { it.copy(visibleError = null) }
                return
            }
            validationJob =
                viewModelScope.launch {
                    delay(StartTiming.ERROR_DELAY_MS)
                    _state.update { it.copy(visibleError = error) }
                }
        }
    }

/** 입력 오류를 보여 주기 전에 기다리는 시간(10-exceptions 0절 "입력을 멈추고 0.4초 뒤"). iOS `StartTiming`과 같다. */
object StartTiming {
    const val ERROR_DELAY_MS = 400L
}
