package app.yakmeogeotgae.feature.family

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.FamilySummary
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 가족 바꾸기 시트의 줄 목록. 만든 뒤 바꾸지 않는다(.claude/rules/android.md Compose와 성능). */
@Immutable
data class FamilySummaries(
    val items: List<FamilySummary> = emptyList(),
)

data class FamilySwitchUiState(
    val summaries: FamilySummaries = FamilySummaries(),
    val currentFamilyId: String? = null,
    /** 불러오지 못한 이유. 시트는 빈 목록으로 남는다(#39) */
    val error: AppError? = null,
    val isSelecting: Boolean = false,
)

sealed interface FamilySwitchAction {
    /** 시트가 열릴 때마다 다시 불러온다 */
    data object Load : FamilySwitchAction

    data class Select(
        val summary: FamilySummary,
    ) : FamilySwitchAction
}

/** 가족 바꾸기 시트의 글자. 문구는 B7이다. */
class FamilySwitchText
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        /** `구성원 4명 · 반려동물 2마리 · 가족장` */
        fun subtitle(summary: FamilySummary): String {
            val counts = context.getString(R.string.family_switch_counts, summary.memberCount, summary.petCount)
            return if (summary.isLeader) counts + context.getString(R.string.family_switch_leader_suffix) else counts
        }
    }

/** B7-FamilySwitch. 볼 가족을 고른다(FAM-3). 모든 가족의 알림은 계속 받는다(NOTI-7). */
@HiltViewModel
class FamilySwitchViewModel
    @Inject
    constructor(
        private val family: FamilyRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
        private val text: FamilySwitchText,
    ) : ViewModel() {
        private val _state = MutableStateFlow(FamilySwitchUiState())
        val state: StateFlow<FamilySwitchUiState> = _state.asStateFlow()
        private var loadJob: Job? = null

        fun subtitle(summary: FamilySummary): String = text.subtitle(summary)

        fun onAction(action: FamilySwitchAction) {
            when (action) {
                FamilySwitchAction.Load -> load()
                is FamilySwitchAction.Select -> select(action.summary)
            }
        }

        private fun load() {
            // 지난번 목록을 보여 주지 않는다. 그사이 내보내진 가족을 누르지 않게 한다(iOS는 열 때마다 새로 만든다).
            _state.update { FamilySwitchUiState(currentFamilyId = flow.currentFamily.value?.id) }
            // 닫았다 곧바로 다시 열면 앞 불러오기의 늦은 결과가 끼어들지 않게 멈춘다.
            loadJob?.cancel()
            loadJob =
                viewModelScope.launch {
                    try {
                        val summaries = family.summaries()
                        _state.update { it.copy(summaries = FamilySummaries(summaries), error = null) }
                    } catch (e: AppError) {
                        _state.update { it.copy(error = e) }
                    }
                }
        }

        /** 고르는 중에 다시 누르면 무시한다. */
        private fun select(summary: FamilySummary) {
            if (_state.value.isSelecting) return
            _state.update { it.copy(isSelecting = true) }
            val chosen = summary.family
            // 사용자가 고른 가족이라 저장한 뒤에는 시트가 닫혔어도 그 가족으로 간다. 저장과 화면이 어긋나지 않게 한다.
            val session = flow.session
            requests.detach {
                family.select(chosen)
                if (flow.session == session) flow.enterFamily(chosen)
            }
        }
    }
