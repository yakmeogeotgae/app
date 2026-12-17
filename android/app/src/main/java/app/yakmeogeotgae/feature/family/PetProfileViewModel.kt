package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.pet.PetDeleteOutcome
import app.yakmeogeotgae.core.data.pet.PetMedication
import app.yakmeogeotgae.core.data.pet.PetProfile
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.data.pet.PetUpdateOutcome
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.pet.PetIcons
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.feature.medication.MedicationText
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.PetExitNotice
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** G3의 `먹는 약` 한 줄. 셋 이상이면 첫 줄 뒤에 `{약} 외 {n}개`([More])로 접는다(#64 AC-5). */
sealed interface PetMedicationRow {
    val id: String

    data class Medicine(
        override val id: String,
        val medicationId: String,
        val title: String,
        val schedule: String,
    ) : PetMedicationRow

    data class More(
        val name: String,
        val count: Int,
    ) : PetMedicationRow {
        override val id: String get() = "more"
    }
}

@Immutable
data class PetMedicationRows(
    val items: List<PetMedicationRow> = emptyList(),
)

/** G3의 다이얼로그(Z2). */
enum class PetProfileDialog {
    CONFIRM_STAR,
    CONFIRM_DELETE,
    CANNOT_DELETE,
    SAVE_FAILURE,
}

/** 반려동물 화면의 다시 시도 토스트와 안내 토스트. */
data class PetToast(
    val kind: Kind,
    val id: Long,
) {
    enum class Kind { OFFLINE, FORBIDDEN }

    val retry: Boolean get() = kind == Kind.OFFLINE
}

@Immutable
data class PetProfileUiState(
    val familyName: String,
    val loadState: LoadState = LoadState.LOADING,
    /** 서버의 반려동물. 앱 바의 이름, 다이얼로그, 바뀐 값의 기준이다 */
    val pet: Pet? = null,
    val species: PetSpecies = PetSpecies.DOG,
    val selectedIcon: String? = null,
    val name: NameFieldState = NameFieldState(),
    val rejectedName: String? = null,
    val starredNames: List<String> = emptyList(),
    val medications: PetMedicationRows = PetMedicationRows(),
    /** 별이 된 아이의 프로필은 읽기만 한다(AC-14) */
    val isReadOnly: Boolean = false,
    val isLeader: Boolean = false,
    val canDelete: Boolean = false,
    val isBusy: Boolean = false,
    val dialog: PetProfileDialog? = null,
    val toast: PetToast? = null,
) {
    val title: String get() = pet?.name.orEmpty()

    val icons: List<String> get() = PetIcons.icons(species)

    val isDuplicate: Boolean get() = rejectedName != null && rejectedName == name.normalized

    /** 같은 이름이 별로 보낸 반려동물의 이름이다(PET-8) */
    val isStarredDuplicate: Boolean
        get() = isDuplicate && starredNames.any { it.equals(rejectedName, ignoreCase = true) }

    private val isChanged: Boolean
        get() = pet != null && (species != pet.species || selectedIcon != pet.icon || name.normalized != pet.name)

    val canSave: Boolean
        get() = !isReadOnly && isChanged && selectedIcon != null && name.isValid && !isDuplicate && !isBusy

    val showsMedications: Boolean get() = !isReadOnly && medications.items.isNotEmpty()

    val showsLeaderSection: Boolean get() = !isReadOnly && isLeader

    /** `{이름}를/을` */
    val nameObject: String get() = Josa.attach(title, Josa.Particle.EUL_REUL)

    /** `{이름}가/이` */
    val nameSubject: String get() = Josa.attach(title, Josa.Particle.I_GA)

    /** 거절된 이름에 `이`/`가`를 붙인 것 */
    val rejectedNameSubject: String get() = Josa.attach(rejectedName.orEmpty(), Josa.Particle.I_GA)

    /** 고치던 값이 있다. 다시 불러올 때 덮지 않는다 */
    val keepsEdits: Boolean get() = isChanged

    /** 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "PetProfileUiState(loadState=$loadState, readOnly=$isReadOnly, busy=$isBusy)"
}

sealed interface PetProfileAction {
    data object Load : PetProfileAction

    data class SelectSpecies(
        val species: PetSpecies,
    ) : PetProfileAction

    data class SelectIcon(
        val code: String,
    ) : PetProfileAction

    data class ChangeName(
        val text: String,
    ) : PetProfileAction {
        override fun toString(): String = "ChangeName(<redacted>)"
    }

    data object Save : PetProfileAction

    data object ExpandMedications : PetProfileAction

    data object StarTapped : PetProfileAction

    data object DeleteTapped : PetProfileAction

    data object ConfirmStar : PetProfileAction

    data object ConfirmDelete : PetProfileAction

    data object DismissDialog : PetProfileAction

    /** 저장 실패 다이얼로그의 `다시 시도`. 실패한 값을 그대로 다시 보낸다 */
    data object RetrySave : PetProfileAction

    /** 토스트의 `다시 시도` */
    data object RetryLastAction : PetProfileAction

    data class ToastShown(
        val id: Long,
    ) : PetProfileAction
}

/**
 * G3-PetProfile. 모든 구성원이 정보를 고치고, 가족장만 별로 보내고 삭제한다(PET-5, PET-6, PET-9). iOS `PetProfileViewModel`과 같다.
 * 저장, 보내기, 삭제는 화면을 떠나도 끝까지 둔다. 늦은 결과는 이 화면이 남아 있을 때만 닫는다.
 */
@HiltViewModel(assistedFactory = PetProfileViewModel.Factory::class)
class PetProfileViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        @Assisted private val petId: String,
        @Assisted readOnly: Boolean,
        private val pets: PetRepository,
        private val clock: Clock,
        private val text: MedicationText,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(
                family: Family,
                petId: String,
                readOnly: Boolean,
            ): PetProfileViewModel
        }

        private val _state = MutableStateFlow(PetProfileUiState(familyName = family.name, isReadOnly = readOnly))
        val state: StateFlow<PetProfileUiState> = _state.asStateFlow()
        private val name = NameFieldEditor(viewModelScope) { change -> _state.update { it.copy(name = change(it.name)) } }

        private var profile: PetProfile? = null

        /** 마지막으로 불러온 날. 다시 읽기가 실패하면 이날의 값으로 다음 0시를 건다 */
        private var loadedDay: LocalDate? = null
        private var isExpanded = false
        private var lastAction: Request? = null
        private var lastSave: Request.Save? = null
        private var loadJob: Job? = null
        private var midnightJob: Job? = null
        private var nextToastId = 0L
        private var isCleared = false
        private var hasExited = false

        private sealed interface Request {
            data class Save(
                val species: PetSpecies,
                val name: String,
                val icon: String,
            ) : Request

            data object Star : Request

            data object Delete : Request
        }

        fun onAction(action: PetProfileAction) {
            when (action) {
                PetProfileAction.Load -> load()
                // 종류를 바꾸면 고른 아이콘이 풀린다(AC-2)
                is PetProfileAction.SelectSpecies ->
                    edit { if (it.species == action.species) it else it.copy(species = action.species, selectedIcon = null) }
                is PetProfileAction.SelectIcon -> edit { it.copy(selectedIcon = action.code) }
                is PetProfileAction.ChangeName -> if (!_state.value.isReadOnly) name.change(action.text)
                PetProfileAction.Save -> save()
                PetProfileAction.ExpandMedications -> {
                    isExpanded = true
                    _state.update { it.copy(medications = rows()) }
                }
                PetProfileAction.StarTapped -> open(PetProfileDialog.CONFIRM_STAR)
                PetProfileAction.DeleteTapped ->
                    open(if (_state.value.canDelete) PetProfileDialog.CONFIRM_DELETE else PetProfileDialog.CANNOT_DELETE)
                PetProfileAction.ConfirmStar -> perform(Request.Star)
                PetProfileAction.ConfirmDelete -> perform(Request.Delete)
                PetProfileAction.DismissDialog -> _state.update { it.copy(dialog = null) }
                PetProfileAction.RetrySave -> lastSave?.let(::perform)
                PetProfileAction.RetryLastAction -> lastAction?.let(::perform)
                is PetProfileAction.ToastShown -> _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
            }
        }

        override fun onCleared() {
            isCleared = true
        }

        private fun edit(change: (PetProfileUiState) -> PetProfileUiState) {
            _state.update { if (it.isReadOnly) it else change(it) }
        }

        private fun open(dialog: PetProfileDialog) {
            _state.update { if (it.showsLeaderSection && !it.isBusy) it.copy(dialog = dialog) else it }
        }

        private fun load() {
            loadJob?.cancel()
            loadJob = viewModelScope.launch { reload() }
        }

        /** 처음 불러오면 칸을 채운다. 다시 불러올 때 고치던 값은 그대로 둔다. */
        private suspend fun reload(watchesMidnight: Boolean = true) {
            try {
                val today = FamilyCalendar.date(clock.instant())
                val loaded = pets.profile(family.id, petId, today)
                profile = loaded
                loadedDay = today
                val keeps = _state.value.keepsEdits
                _state.update {
                    it.copy(
                        loadState = LoadState.LOADED,
                        pet = loaded.pet,
                        species = if (keeps) it.species else loaded.pet.species,
                        selectedIcon = if (keeps) it.selectedIcon else loaded.pet.icon,
                        starredNames = loaded.starredNames,
                        medications = rows(),
                        isReadOnly = it.isReadOnly || loaded.pet.isStarred,
                        isLeader = loaded.isLeader,
                        canDelete = loaded.canDelete,
                    )
                }
                if (!keeps) name.change(loaded.pet.name)
                if (watchesMidnight) watchMidnight(loaded, since = today)
            } catch (e: AppError) {
                if (e == AppError.NotFound) {
                    exit(PetExitNotice.Gone)
                } else {
                    val shown = profile
                    val day = loadedDay
                    if (shown == null || day == null) {
                        _state.update { it.copy(loadState = LoadState.FAILED) }
                    } else if (watchesMidnight) {
                        watchMidnight(shown, since = day)
                    }
                }
            }
        }

        /** 종료일이 남은 처방이 있으면 다음 0시(가족 시간대)에 다시 읽는다. 그래야 끝난 처방이 `먹는 약`에서 빠진다. */
        private fun watchMidnight(
            loaded: PetProfile,
            since: LocalDate,
        ) {
            midnightJob?.cancel()
            val now = clock.instant()
            val today = FamilyCalendar.date(now)
            if (loaded.medications.none { medication -> medication.prescription.endDate?.let { it >= since } == true }) return
            val midnight = FamilyCalendar.instant(today.plusDays(1), LocalTime.MIDNIGHT)
            midnightJob =
                viewModelScope.launch {
                    delay(Duration.between(now, midnight).toMillis())
                    // 날짜가 넘어갔을 때만 다음 0시를 다시 기다린다. 일찍 깨면 되풀이하지 않는다
                    reload(watchesMidnight = FamilyCalendar.date(clock.instant()) > today)
                }
        }

        private fun save() {
            val current = _state.value
            val icon = current.selectedIcon
            if (!current.canSave || icon == null) return
            perform(Request.Save(current.species, current.name.normalized, icon))
        }

        private fun perform(request: Request) {
            _state.update { it.copy(dialog = null) }
            val pet = _state.value.pet
            if (_state.value.isBusy || pet == null) return
            if (request is Request.Save) lastSave = request else lastAction = request
            _state.update { it.copy(isBusy = true) }
            val session = flow.session
            requests.detach {
                try {
                    if (request is Request.Save) send(request, session) else send(request, pet, session)
                } finally {
                    _state.update { it.copy(isBusy = false) }
                }
            }
        }

        private suspend fun send(
            request: Request.Save,
            session: Int,
        ) {
            try {
                when (pets.update(family.id, petId, request.species, request.name, request.icon)) {
                    is PetUpdateOutcome.Saved -> if (flow.session == session) exit(null)
                    PetUpdateOutcome.DuplicateName -> _state.update { it.copy(rejectedName = request.name) }
                }
            } catch (e: AppError) {
                when (e) {
                    AppError.NotFound -> if (flow.session == session) exit(PetExitNotice.Gone)
                    AppError.Forbidden -> forbidden()
                    else -> _state.update { it.copy(dialog = PetProfileDialog.SAVE_FAILURE) }
                }
            }
        }

        private suspend fun send(
            request: Request,
            pet: Pet,
            session: Int,
        ) {
            try {
                if (request == Request.Star) {
                    pets.star(family.id, petId)
                    if (flow.session == session) {
                        exit(PetExitNotice.Starred(Josa.attach(pet.name, Josa.Particle.EUL_REUL), pet.species))
                    }
                } else {
                    when (pets.delete(family.id, petId)) {
                        PetDeleteOutcome.Deleted -> if (flow.session == session) exit(null)
                        PetDeleteOutcome.HasRecords -> {
                            reload()
                            _state.update { it.copy(dialog = PetProfileDialog.CANNOT_DELETE) }
                        }
                    }
                }
            } catch (e: AppError) {
                when (e) {
                    AppError.Offline, AppError.Server -> toast(PetToast.Kind.OFFLINE)
                    AppError.Forbidden -> forbidden()
                    AppError.NotFound -> if (flow.session == session) exit(PetExitNotice.Gone)
                    AppError.Unauthorized, is AppError.Conflict, is AppError.Cooldown -> reload()
                }
            }
        }

        private suspend fun forbidden() {
            toast(PetToast.Kind.FORBIDDEN)
            reload()
        }

        private fun toast(kind: PetToast.Kind) {
            nextToastId += 1
            _state.update { it.copy(toast = PetToast(kind, nextToastId)) }
        }

        /** 한 번만 닫는다. 화면이 이미 사라졌으면 닫지 않고 안내만 띄운다 */
        private fun exit(notice: PetExitNotice?) {
            if (hasExited) return
            hasExited = true
            flow.closePetProfile(petId, pop = !isCleared, notice = notice)
        }

        private fun rows(): PetMedicationRows {
            val medications = profile?.medications.orEmpty()
            val folds = medications.size >= FOLD_FROM && !isExpanded
            val shown = if (folds) medications.take(1) else medications
            val rows = shown.map(::row)
            val more =
                if (folds) listOf(PetMedicationRow.More(medications[1].medication.name, medications.size - 2)) else emptyList()
            return PetMedicationRows(rows + more)
        }

        private fun row(item: PetMedication) =
            PetMedicationRow.Medicine(
                id = item.id,
                medicationId = item.medication.id,
                title = item.medication.name,
                schedule = text.petSchedule(item.prescription, item.medication.unit),
            )

        private companion object {
            /** 처방이 이만큼이면 둘째 줄부터 접는다(#64 AC-5) */
            const val FOLD_FROM = 3
        }
    }
