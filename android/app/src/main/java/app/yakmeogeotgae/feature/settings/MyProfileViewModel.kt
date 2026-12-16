package app.yakmeogeotgae.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MyProfileUiState(
    /** 바꾸기 전의 회원. 없으면(프로세스를 다시 만듦) 화면을 닫는다 */
    val member: Member? = null,
    val selectedIcon: String = ProfileIcons.all.first(),
    val nickname: String = "",
    /** 칸 아래에 보이는 오류. 입력을 멈추고 0.4초 뒤에 바뀐다(10-exceptions 0절) */
    val visibleError: NicknameError? = null,
    val isSaving: Boolean = false,
    /** `저장하지 못했어요` 다이얼로그(10-exceptions 7절) */
    val showsSaveFailure: Boolean = false,
) {
    /** 줄인 닉네임의 글자 수(MEM-7) */
    val count: Int get() = NicknameRules.count(nickname)

    val maxLength: Int get() = NicknameRules.MAX_LENGTH

    /** 규칙에 맞고 지금 값과 다를 때만 켠다(AC-9, AC-10). */
    val canSave: Boolean
        get() =
            member != null &&
                !isSaving &&
                NicknameRules.validate(nickname) == null &&
                (selectedIcon != member.icon || NicknameRules.normalize(nickname) != member.nickname)

    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "MyProfileUiState(icon=$selectedIcon, error=$visibleError, saving=$isSaving)"
}

sealed interface MyProfileAction {
    data class SelectIcon(
        val code: String,
    ) : MyProfileAction

    data class ChangeNickname(
        val text: String,
    ) : MyProfileAction {
        override fun toString(): String = "ChangeNickname(<redacted>)"
    }

    data object Save : MyProfileAction

    /** 저장 실패의 `다시 시도`. 실패한 값을 그대로 다시 보낸다 */
    data object Retry : MyProfileAction

    data object DismissSaveFailure : MyProfileAction
}

/** G4-MyProfile. 아이콘과 닉네임을 바꾼다(MEM-7, MEM-8, MEM-10, MEM-11). iOS `MyProfileViewModel`과 같다. */
@HiltViewModel
class MyProfileViewModel
    @Inject
    constructor(
        private val account: AccountRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        private val _state =
            MutableStateFlow(
                flow.profileToEdit.let { member ->
                    MyProfileUiState(
                        member = member,
                        selectedIcon = member?.icon ?: ProfileIcons.all.first(),
                        nickname = member?.nickname.orEmpty(),
                    )
                },
            )
        val state: StateFlow<MyProfileUiState> = _state.asStateFlow()
        private var validationJob: Job? = null

        /** 마지막으로 보낸 닉네임과 아이콘 */
        private var lastRequest: Pair<String, String>? = null

        /** 화면을 떠났는지. 떠난 뒤에 끝난 저장은 화면을 닫지 않는다 */
        private var isGone = false

        fun onAction(action: MyProfileAction) {
            when (action) {
                is MyProfileAction.SelectIcon -> _state.update { it.copy(selectedIcon = action.code) }
                is MyProfileAction.ChangeNickname -> changeNickname(action.text)
                MyProfileAction.Save -> save()
                MyProfileAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    lastRequest?.let { (nickname, icon) -> send(nickname, icon) }
                }
                MyProfileAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
            }
        }

        private fun save() {
            val current = _state.value
            if (current.canSave) send(current.nickname, current.selectedIcon)
        }

        private fun send(
            nickname: String,
            icon: String,
        ) {
            if (_state.value.isSaving) return
            lastRequest = nickname to icon
            _state.update { it.copy(isSaving = true) }
            // 뒤로 가도 보낸 저장은 끝까지 간다(iOS와 같다).
            requests.detach {
                try {
                    account.updateProfile(nickname, icon)
                    if (!isGone) flow.finishMyProfile()
                } catch (e: AppError) {
                    // 적은 내용은 그대로 두고 다시 시도하게 한다(AC-12).
                    _state.update { it.copy(showsSaveFailure = true) }
                } finally {
                    _state.update { it.copy(isSaving = false) }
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
                    delay(ERROR_DELAY_MS)
                    _state.update { it.copy(visibleError = error) }
                }
        }

        override fun onCleared() {
            isGone = true
        }

        private companion object {
            /** 입력 오류를 보여 주기 전에 기다리는 시간(10-exceptions 0절) */
            const val ERROR_DELAY_MS = 400L
        }
    }
