package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.launch.LaunchDialog
import app.yakmeogeotgae.launch.LaunchOptionsStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 내보낸 사람 한 줄(G8-Blocked). [bannedOn]은 내보낸 날(가족 시간대)이고 없으면 줄을 보이지 않는다. */
data class BlockedItem(
    val member: BannedMember,
    val name: String,
    val bannedOn: LocalDate?,
) {
    val id: String get() = member.id

    override fun toString(): String = "BlockedItem(id=$id)"
}

@Immutable
data class BlockedItems(
    val items: List<BlockedItem> = emptyList(),
)

data class BlockedUiState(
    val loadState: LoadState = LoadState.LOADING,
    val items: BlockedItems = BlockedItems(),
    /** 차단 풀기 다이얼로그(Z3) */
    val unbanTarget: BannedMember? = null,
    /** 차단 풀기 요청 중. `차단 풀기`를 끈다 */
    val isUnbanning: Boolean = false,
    val toast: FamilyTabToast? = null,
)

sealed interface BlockedAction {
    data object Load : BlockedAction

    data class RequestUnban(
        val member: BannedMember,
    ) : BlockedAction

    data object DismissDialog : BlockedAction

    data object ConfirmUnban : BlockedAction

    /** 관리 실패 토스트의 `다시 시도`(AC-16) */
    data object RetryLastAction : BlockedAction

    data class ToastShown(
        val id: Long,
    ) : BlockedAction
}

/** G8-Blocked. 가족장이 내보낸 사람의 차단을 푼다(FAM-15, FAM-20). iOS `BlockedViewModel`과 같다. */
@HiltViewModel(assistedFactory = BlockedViewModel.Factory::class)
class BlockedViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        private val repository: FamilyRepository,
        private val flow: AppFlow,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(family: Family): BlockedViewModel
        }

        private val _state = MutableStateFlow(BlockedUiState())
        val state: StateFlow<BlockedUiState> = _state.asStateFlow()

        /** 디버그 시작 화면(`yakDialog unban`)이면 불러온 뒤 첫 줄의 다이얼로그를 연다 */
        private var opensUnbanOnLoad = launch.options.dialog == LaunchDialog.UNBAN
        private var lastTarget: BannedMember? = null
        private var loadJob: Job? = null
        private var nextToastId = 0L

        fun onAction(action: BlockedAction) {
            when (action) {
                BlockedAction.Load -> load()
                is BlockedAction.RequestUnban -> _state.update { it.copy(unbanTarget = action.member) }
                BlockedAction.DismissDialog -> _state.update { it.copy(unbanTarget = null) }
                BlockedAction.ConfirmUnban -> {
                    val member = _state.value.unbanTarget ?: return
                    _state.update { it.copy(unbanTarget = null) }
                    unban(member)
                }
                BlockedAction.RetryLastAction -> lastTarget?.let(::unban)
                is BlockedAction.ToastShown -> _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
            }
        }

        private fun load() {
            if (_state.value.items.items
                    .isEmpty()
            ) {
                _state.update { it.copy(loadState = LoadState.LOADING) }
            }
            loadJob?.cancel()
            loadJob = viewModelScope.launch { reload() }
        }

        private suspend fun reload() {
            try {
                val items = repository.bans(family.id).map(::item)
                _state.update { it.copy(loadState = LoadState.LOADED, items = BlockedItems(items)) }
                if (opensUnbanOnLoad) {
                    opensUnbanOnLoad = false
                    _state.update { it.copy(unbanTarget = items.firstOrNull()?.member) }
                }
            } catch (e: AppError) {
                if (_state.value.items.items
                        .isEmpty()
                ) {
                    _state.update { it.copy(loadState = LoadState.FAILED) }
                }
            }
        }

        /** 줄을 바로 지우고, 실패하면 되돌린다(AC-22, architecture.md). 앞 요청이 끝나기 전에는 새 요청을 받지 않는다. */
        private fun unban(member: BannedMember) {
            if (_state.value.isUnbanning) return
            val before = _state.value.items
            lastTarget = member
            _state.update { state ->
                state.copy(isUnbanning = true, items = BlockedItems(state.items.items.filterNot { it.id == member.id }))
            }
            viewModelScope.launch {
                try {
                    repository.unban(family.id, member.id)
                    _state.update { it.copy(isUnbanning = false) }
                    reload()
                } catch (e: AppError) {
                    _state.update { it.copy(isUnbanning = false, items = before) }
                    when (e) {
                        AppError.Offline, AppError.Server -> {
                            nextToastId += 1
                            _state.update { it.copy(toast = FamilyTabToast(FamilyTabToastMessage.Offline, nextToastId)) }
                        }
                        // 가족장이 아니게 됐다. 가족 탭으로 돌아가 다시 불러온다.
                        AppError.Forbidden -> flow.blockedForbidden()
                        AppError.NotFound, AppError.Unauthorized, is AppError.Conflict, is AppError.Cooldown -> reload()
                    }
                }
            }
        }

        private fun item(member: BannedMember) = BlockedItem(member, member.nickname.orEmpty(), member.bannedAt?.let(FamilyCalendar::date))
    }
