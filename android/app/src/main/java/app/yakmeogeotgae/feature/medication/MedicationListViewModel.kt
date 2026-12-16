package app.yakmeogeotgae.feature.medication

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.data.medication.MedicationSnapshot
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.MedicationNavRequest
import app.yakmeogeotgae.flow.MedicationRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

enum class MedicationSegment {
    ACTIVE,
    ALL,
}

enum class MedicationPhase {
    LOADING,
    LOADED,
    FAILED,
}

/** D1의 한 줄 */
@Immutable
data class MedicationItem(
    val id: String,
    val name: String,
    val unit: String,
    val lines: List<PetLine>,
) {
    data class PetLine(
        val id: String,
        val petIcon: String,
        val text: String,
    ) {
        override fun toString(): String = "PetLine(<redacted>)"
    }

    override fun toString(): String = "MedicationItem(lines=${lines.size})"
}

/** D2의 처방 한 줄 */
data class MedicationPrescriptionItem(
    val id: String,
    val petName: String,
    val petIcon: String,
    val schedule: String,
    val period: String,
) {
    override fun toString(): String = "MedicationPrescriptionItem(<redacted>)"
}

/** D2에 그릴 값 */
@Immutable
data class MedicationDetail(
    val name: String,
    val unit: String,
    val memo: String?,
    val isLocked: Boolean,
    val canDelete: Boolean,
    val active: List<MedicationPrescriptionItem>,
    val ended: List<MedicationPrescriptionItem>,
) {
    override fun toString(): String = "MedicationDetail(locked=$isLocked)"
}

/** 약 저장과 삭제의 거절을 알리는 것(10-exceptions 7절) */
enum class MedicationNotice {
    /** 저장 화면을 떠난 뒤에 저장이 실패했다 */
    SAVE_FAILED,
    FORBIDDEN,
    NOT_FOUND,
    STALE,
}

@Immutable
data class MedicationListUiState(
    val phase: MedicationPhase = MedicationPhase.LOADING,
    val segment: MedicationSegment = MedicationSegment.ACTIVE,
    val snapshot: MedicationSnapshot? = null,
    val items: List<MedicationItem> = emptyList(),
    /** 약 ID별 상세(D2) */
    val details: Map<String, MedicationDetail> = emptyMap(),
    val activeCount: Int = 0,
    val totalCount: Int = 0,
    val notice: MedicationNotice? = null,
) {
    override fun toString(): String = "MedicationListUiState(phase=$phase, segment=$segment, total=$totalCount)"
}

sealed interface MedicationListAction {
    data object Load : MedicationListAction

    data object Retry : MedicationListAction

    data class SelectSegment(
        val segment: MedicationSegment,
    ) : MedicationListAction

    /** 지금 맨 위의 약 화면. 목록이면 null이다 */
    data class RouteChanged(
        val route: MedicationRoute?,
    ) : MedicationListAction

    data object NoticeShown : MedicationListAction
}

/** D1-MedList. 지금 가족의 약 목록을 든다. 상세와 수정 화면도 이 목록을 읽는다. iOS `MedicationListViewModel`과 같다. */
@HiltViewModel(assistedFactory = MedicationListViewModel.Factory::class)
class MedicationListViewModel
    @AssistedInject
    constructor(
        @Assisted val family: Family,
        val repository: MedicationRepository,
        private val clock: Clock,
        private val text: MedicationText,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(family: Family): MedicationListViewModel
        }

        private val _state = MutableStateFlow(MedicationListUiState())
        val state: StateFlow<MedicationListUiState> = _state.asStateFlow()

        private val navChannel = Channel<MedicationNavRequest>(Channel.BUFFERED)
        val navRequests = navChannel.receiveAsFlow()

        var currentRoute: MedicationRoute? = null
            private set
        private var loadCount = 0

        private val today: LocalDate get() = FamilyCalendar.date(clock.instant())

        fun onAction(action: MedicationListAction) {
            when (action) {
                MedicationListAction.Load -> viewModelScope.launch { load() }
                MedicationListAction.Retry -> {
                    _state.update { it.copy(phase = MedicationPhase.LOADING) }
                    viewModelScope.launch { load() }
                }
                is MedicationListAction.SelectSegment -> _state.update { rebuild(it.copy(segment = action.segment)) }
                is MedicationListAction.RouteChanged -> {
                    currentRoute = action.route
                    leaveMissingMedication()
                }
                MedicationListAction.NoticeShown -> _state.update { it.copy(notice = null) }
            }
        }

        suspend fun load() {
            val current = ++loadCount
            try {
                val loaded = repository.load(family.id)
                // 더 늦게 시작한 불러오기가 있으면 앞의 결과는 버린다.
                if (current != loadCount) return
                _state.update { rebuild(it.copy(snapshot = loaded, phase = MedicationPhase.LOADED)) }
                leaveMissingMedication()
            } catch (e: AppError) {
                if (current != loadCount) return
                _state.update { if (it.snapshot == null) it.copy(phase = MedicationPhase.FAILED) else it }
            }
        }

        /**
         * 저장한 약을 목록에 바로 반영하고 화면을 옮긴 뒤 다시 불러온다(#25 AC-7, AC-8, AC-11).
         * 그사이 뒤로 가서 [from]을 떠났으면 화면은 옮기지 않는다.
         */
        suspend fun saved(
            medication: Medication,
            from: MedicationRoute,
            opensDetail: Boolean,
        ) {
            _state.update { rebuild(it.copy(snapshot = it.snapshot?.saving(medication))) }
            if (currentRoute == from) {
                if (from == MedicationRoute.Add && opensDetail) {
                    move(MedicationNavRequest.OpenDetail(from, medication.id))
                } else {
                    if (from == MedicationRoute.Add) _state.update { rebuild(it.copy(segment = MedicationSegment.ALL)) }
                    move(MedicationNavRequest.Pop(from))
                }
            }
            load()
        }

        suspend fun deleted(medicationId: String) {
            _state.update { rebuild(it.copy(snapshot = it.snapshot?.removing(medicationId))) }
            val route = MedicationRoute.Detail(medicationId)
            if (currentRoute == route) move(MedicationNavRequest.Pop(route))
            load()
        }

        /** 403·404·409로 거절되면 알리고 다시 불러온다(#25 AC-16). 지워진 약이면 목록으로 돌아간다. */
        suspend fun rejected(
            error: AppError,
            from: MedicationRoute,
        ) {
            when (error) {
                AppError.Forbidden -> notify(MedicationNotice.FORBIDDEN)
                AppError.NotFound -> {
                    notify(MedicationNotice.NOT_FOUND)
                    if (currentRoute == from) move(MedicationNavRequest.ToList(from))
                }
                else -> {
                    notify(MedicationNotice.STALE)
                    if (currentRoute == from && from is MedicationRoute.Edit) move(MedicationNavRequest.Pop(from))
                }
            }
            load()
        }

        fun saveFailedAfterLeaving() = notify(MedicationNotice.SAVE_FAILED)

        private fun notify(notice: MedicationNotice) = _state.update { it.copy(notice = notice) }

        /** 옮기기로 한 화면은 더는 맨 위로 보지 않는다. 같은 이동을 두 번 보내지 않는다. */
        private fun move(request: MedicationNavRequest) {
            currentRoute = null
            navChannel.trySend(request)
        }

        /** 다른 가족이 지운 약의 화면에 있으면 목록으로 돌아가 알린다(10-exceptions 7절). */
        private fun leaveMissingMedication() {
            val snapshot = _state.value.snapshot ?: return
            val route = currentRoute ?: return
            val id =
                when (route) {
                    MedicationRoute.Add -> return
                    is MedicationRoute.Edit -> route.medicationId
                    is MedicationRoute.Detail -> route.medicationId
                }
            if (snapshot.medication(id) != null) return
            notify(MedicationNotice.NOT_FOUND)
            move(MedicationNavRequest.ToList(route))
        }

        private fun rebuild(state: MedicationListUiState): MedicationListUiState {
            val snapshot = state.snapshot ?: return state
            val today = today
            val all =
                snapshot.medications.map { medication ->
                    val lines =
                        snapshot.prescriptions
                            .filter { it.medicationId == medication.id && snapshot.isActive(it, today) }
                            .mapNotNull { prescription ->
                                snapshot.pet(prescription.petId)?.let { pet ->
                                    MedicationItem.PetLine(prescription.id, pet.icon, text.summary(pet.name, prescription))
                                }
                            }
                    MedicationItem(medication.id, medication.name, text.unit(medication.unit), lines)
                }
            val active = all.filter { it.lines.isNotEmpty() }
            return state.copy(
                items = if (state.segment == MedicationSegment.ACTIVE) active else all,
                activeCount = active.size,
                totalCount = all.size,
                details = snapshot.medications.associate { it.id to detail(it, snapshot, today) },
            )
        }

        private fun detail(
            medication: Medication,
            snapshot: MedicationSnapshot,
            today: LocalDate,
        ): MedicationDetail {
            val prescriptions = snapshot.prescriptions.filter { it.medicationId == medication.id }

            fun items(isActive: Boolean): List<MedicationPrescriptionItem> =
                prescriptions.mapNotNull { prescription ->
                    val pet = snapshot.pet(prescription.petId)
                    if (pet == null || pet.starredAt != null || snapshot.isActive(prescription, today) != isActive) {
                        null
                    } else {
                        MedicationPrescriptionItem(
                            id = prescription.id,
                            petName = pet.name,
                            petIcon = pet.icon,
                            schedule = text.schedule(prescription, medication.unit),
                            period = text.period(prescription, isActive),
                        )
                    }
                }
            return MedicationDetail(
                name = medication.name,
                unit = text.unit(medication.unit),
                memo = medication.memo,
                isLocked = snapshot.isPrescribed(medication.id),
                canDelete = snapshot.isLeader,
                active = items(isActive = true),
                ended = items(isActive = false),
            )
        }
    }
