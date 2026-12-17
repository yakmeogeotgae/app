package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.FamilyRequestGate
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

/** G7의 아이 한 장. [starredOn]은 별로 보낸 날(가족 시간대)이고 서버가 주지 않으면 없다. */
data class StarPetItem(
    val pet: Pet,
    val starredOn: LocalDate?,
) {
    val id: String get() = pet.id

    /** `{이름}를/을` */
    val nameObject: String get() = Josa.attach(pet.name, Josa.Particle.EUL_REUL)

    /** `{이름}가/이` */
    val nameSubject: String get() = Josa.attach(pet.name, Josa.Particle.I_GA)

    override fun toString(): String = "StarPetItem(id=$id)"
}

@Immutable
data class StarPetItems(
    val items: List<StarPetItem> = emptyList(),
)

data class StarPetsUiState(
    val loadState: LoadState = LoadState.LOADING,
    val items: StarPetItems = StarPetItems(),
    val isLeader: Boolean = false,
    val isBusy: Boolean = false,
    /** 되돌리기 다이얼로그의 대상 */
    val restoreTarget: StarPetItem? = null,
    val toast: PetToast? = null,
)

sealed interface StarPetsAction {
    data object Load : StarPetsAction

    data class RequestRestore(
        val item: StarPetItem,
    ) : StarPetsAction

    data object DismissDialog : StarPetsAction

    data object ConfirmRestore : StarPetsAction

    data object RetryLastAction : StarPetsAction

    data class ToastShown(
        val id: Long,
    ) : StarPetsAction
}

/** G7-StarPets. 되돌리기는 가족장만 한다(PET-7, PET-10). iOS `StarPetsViewModel`과 같다. */
@HiltViewModel(assistedFactory = StarPetsViewModel.Factory::class)
class StarPetsViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        private val pets: PetRepository,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(family: Family): StarPetsViewModel
        }

        private val _state = MutableStateFlow(StarPetsUiState())
        val state: StateFlow<StarPetsUiState> = _state.asStateFlow()

        private var lastRestore: StarPetItem? = null
        private var loadJob: Job? = null
        private var nextToastId = 0L

        fun onAction(action: StarPetsAction) {
            when (action) {
                StarPetsAction.Load -> {
                    loadJob?.cancel()
                    loadJob = viewModelScope.launch { reload() }
                }
                is StarPetsAction.RequestRestore ->
                    _state.update { if (it.isLeader && !it.isBusy) it.copy(restoreTarget = action.item) else it }
                StarPetsAction.DismissDialog -> _state.update { it.copy(restoreTarget = null) }
                StarPetsAction.ConfirmRestore -> {
                    val target = _state.value.restoreTarget ?: return
                    _state.update { it.copy(restoreTarget = null) }
                    restore(target)
                }
                StarPetsAction.RetryLastAction -> lastRestore?.let(::restore)
                is StarPetsAction.ToastShown -> _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
            }
        }

        private suspend fun reload() {
            try {
                val loaded = pets.starred(family.id)
                val items = loaded.pets.map { StarPetItem(it, it.starredAt?.let(FamilyCalendar::date)) }
                _state.update { it.copy(loadState = LoadState.LOADED, items = StarPetItems(items), isLeader = loaded.isLeader) }
            } catch (e: AppError) {
                _state.update { if (it.loadState == LoadState.LOADED) it else it.copy(loadState = LoadState.FAILED) }
            }
        }

        private fun restore(item: StarPetItem) {
            if (_state.value.isBusy) return
            lastRestore = item
            _state.update { it.copy(isBusy = true) }
            requests.detach {
                try {
                    pets.unstar(family.id, item.id)
                    _state.update { state ->
                        state.copy(items = StarPetItems(state.items.items.filterNot { it.id == item.id }))
                    }
                    // 앞서 시작한 불러오기가 늦게 끝나 되돌린 카드를 되살리지 않게 한다.
                    loadJob?.cancel()
                    reload()
                } catch (e: AppError) {
                    when (e) {
                        AppError.Offline, AppError.Server -> toast(PetToast.Kind.OFFLINE)
                        AppError.Forbidden -> {
                            toast(PetToast.Kind.FORBIDDEN)
                            reload()
                        }
                        AppError.NotFound, AppError.Unauthorized, is AppError.Conflict, is AppError.Cooldown -> reload()
                    }
                } finally {
                    _state.update { it.copy(isBusy = false) }
                }
            }
        }

        private fun toast(kind: PetToast.Kind) {
            nextToastId += 1
            _state.update { it.copy(toast = PetToast(kind, nextToastId)) }
        }
    }
