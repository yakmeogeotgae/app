package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.flow.AppFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilyLoadUiState(
    /** 불러오지 못한 이유. 있으면 전체 화면 오류다(#39 AC-13) */
    val error: AppError? = null,
)

sealed interface FamilyLoadAction {
    /** 화면이 열렸다. 불러오는 중이면 다시 부르지 않는다 */
    data object Load : FamilyLoadAction
}

/** 탭 화면에 들어왔는데 지금 가족이 없을 때 마지막으로 본 가족을 불러온다(#20 AC-36). */
@HiltViewModel
class FamilyLoadViewModel
    @Inject
    constructor(
        private val family: FamilyRepository,
        private val flow: AppFlow,
    ) : ViewModel() {
        private val _state = MutableStateFlow(FamilyLoadUiState())
        val state: StateFlow<FamilyLoadUiState> = _state.asStateFlow()
        private var job: Job? = null

        fun onAction(action: FamilyLoadAction) {
            when (action) {
                FamilyLoadAction.Load -> load()
            }
        }

        private fun load() {
            if (job?.isActive == true) return
            _state.update { it.copy(error = null) }
            job =
                viewModelScope.launch {
                    val session = flow.session
                    try {
                        val current = family.currentFamily()
                        if (flow.session != session) return@launch
                        // 디버그 시작 화면(`yakScreen familySwitch`)이 먼저 연 시트는 가족을 불러온 뒤에도 연 채로 둔다.
                        val keepsSwitch = flow.showsFamilySwitch.value
                        if (current != null) flow.enterFamily(current) else flow.go(LaunchDestination.FAMILY_START)
                        if (current != null && keepsSwitch) flow.openFamilySwitch()
                    } catch (e: AppError) {
                        _state.update { it.copy(error = e) }
                    }
                }
        }
    }
