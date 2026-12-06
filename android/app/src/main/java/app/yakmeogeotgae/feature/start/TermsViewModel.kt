package app.yakmeogeotgae.feature.start

import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.launch.LaunchOptionsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** A1-Terms의 필수 동의 3개(MEM-13). */
enum class TermsItem {
    TERMS,
    PRIVACY,
    AGE,
}

data class TermsUiState(
    val termsAgreed: Boolean = false,
    val privacyAgreed: Boolean = false,
    val ageAgreed: Boolean = false,
) {
    val allAgreed: Boolean get() = termsAgreed && privacyAgreed && ageAgreed

    /** 필수 3개에 모두 동의해야 계속한다(MEM-13) */
    val canContinue: Boolean get() = allAgreed

    fun isAgreed(item: TermsItem): Boolean =
        when (item) {
            TermsItem.TERMS -> termsAgreed
            TermsItem.PRIVACY -> privacyAgreed
            TermsItem.AGE -> ageAgreed
        }

    fun toggling(item: TermsItem): TermsUiState =
        when (item) {
            TermsItem.TERMS -> copy(termsAgreed = !termsAgreed)
            TermsItem.PRIVACY -> copy(privacyAgreed = !privacyAgreed)
            TermsItem.AGE -> copy(ageAgreed = !ageAgreed)
        }

    companion object {
        fun all(agreed: Boolean) = TermsUiState(agreed, agreed, agreed)
    }
}

sealed interface TermsAction {
    data class Toggle(
        val item: TermsItem,
    ) : TermsAction

    data object ToggleAll : TermsAction

    /** `동의하고 계속하기`. 화면이 [TermsUiState.canContinue]일 때만 가입 프로필로 간다 */
    data object Continue : TermsAction
}

/**
 * A1-Terms. 필수 3개에 모두 동의해야 계속한다(MEM-13).
 * 약관 화면이 경로에서 빠지면(로그인으로 돌아감) 가입 초안의 소셜 토큰을 지운다. 가입 프로필로 가는 동안에는 경로에 남는다.
 */
@HiltViewModel
class TermsViewModel
    @Inject
    constructor(
        launch: LaunchOptionsStore,
        flow: AppFlow,
    ) : ViewModel() {
        private val _state = MutableStateFlow(TermsUiState.all(launch.options.fillsDesignSample))
        val state: StateFlow<TermsUiState> = _state.asStateFlow()

        init {
            addCloseable { flow.clearDraft() }
        }

        fun onAction(action: TermsAction) {
            when (action) {
                is TermsAction.Toggle -> _state.update { it.toggling(action.item) }
                // 모두 켜져 있으면 모두 끄고, 아니면 모두 켠다.
                TermsAction.ToggleAll -> _state.update { TermsUiState.all(!it.allAgreed) }
                TermsAction.Continue -> Unit
            }
        }
    }
