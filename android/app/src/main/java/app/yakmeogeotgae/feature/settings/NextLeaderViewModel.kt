package app.yakmeogeotgae.feature.settings

import androidx.lifecycle.ViewModel
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.flow.AppFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Collections
import javax.inject.Inject

data class NextLeaderUiState(
    val familyName: String = "",
    /** 나를 뺀 구성원, 서버 순서 */
    val candidates: List<Member> = emptyList(),
    /** 고른 구성원. 처음에는 첫 구성원이다(G5 시안) */
    val selectedId: String? = null,
) {
    val selectedName: String get() = candidates.firstOrNull { it.id == selectedId }?.nickname.orEmpty()

    /** 값이 없으면(프로세스를 다시 만듦) 화면을 닫는다 */
    val isMissing: Boolean get() = candidates.isEmpty()

    /** 가족 이름과 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "NextLeaderUiState(${candidates.size})"
}

sealed interface NextLeaderAction {
    data class Select(
        val memberId: String,
    ) : NextLeaderAction

    data object Continue : NextLeaderAction
}

/** G5-NextLeader. 가족장이 탈퇴하기 전에 한 가족의 다음 가족장을 고른다(FAM-22). iOS `NextLeaderViewModel`과 같다. */
@HiltViewModel
class NextLeaderViewModel
    @Inject
    constructor(
        private val flow: AppFlow,
    ) : ViewModel() {
        private val draft = flow.withdrawDraft
        private val _state =
            MutableStateFlow(
                draft?.pendingChoice.let { choice ->
                    NextLeaderUiState(
                        familyName = choice?.family?.name.orEmpty(),
                        candidates = Collections.unmodifiableList(choice?.candidates.orEmpty()),
                        selectedId = choice?.candidates?.firstOrNull()?.id,
                    )
                },
            )
        val state: StateFlow<NextLeaderUiState> = _state.asStateFlow()

        fun onAction(action: NextLeaderAction) {
            when (action) {
                is NextLeaderAction.Select -> _state.update { it.copy(selectedId = action.memberId) }
                NextLeaderAction.Continue -> {
                    val selected = _state.value.selectedId ?: return
                    draft?.let { flow.showWithdraw(it.choosing(selected)) }
                }
            }
        }
    }
