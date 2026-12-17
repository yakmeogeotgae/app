package app.yakmeogeotgae.feature.medication

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.data.medication.MedicationSnapshot
import app.yakmeogeotgae.core.data.medication.PrescriptionSaveOutcome
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.MedicationNavRequest
import app.yakmeogeotgae.flow.MedicationRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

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
sealed interface MedicationNotice {
    /** 저장 화면을 떠난 뒤에 저장이 실패했다 */
    data object SaveFailed : MedicationNotice

    data object Forbidden : MedicationNotice

    data object NotFound : MedicationNotice

    data object Stale : MedicationNotice

    data object PrescriptionSaved : MedicationNotice

    data class PrescriptionEnded(
        val pet: String,
        val prescriptionId: String,
    ) : MedicationNotice {
        override fun toString(): String = "PrescriptionEnded(<redacted>)"
    }

    data object PrescriptionNotFound : MedicationNotice

    data object PetNotFound : MedicationNotice

    data object PrescriptionStale : MedicationNotice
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

    data object Started : MedicationListAction

    data object Stopped : MedicationListAction

    data object Retry : MedicationListAction

    data class SelectSegment(
        val segment: MedicationSegment,
    ) : MedicationListAction

    /** 지금 맨 위의 약 화면. 목록이면 null이다 */
    data class RouteChanged(
        val route: MedicationRoute?,
    ) : MedicationListAction

    data object NoticeShown : MedicationListAction

    /** 끝낸 처방의 토스트 `되돌리기` */
    data class Restart(
        val prescriptionId: String,
    ) : MedicationListAction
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

        /** 처방을 건 뒤. 알림 권한을 묻는 데 쓴다(#39 AC-7) */
        var onPrescribed: () -> Unit = {}

        private val _state = MutableStateFlow(MedicationListUiState())
        val state: StateFlow<MedicationListUiState> = _state.asStateFlow()

        private val navChannel = Channel<MedicationNavRequest>(Channel.BUFFERED)
        val navRequests = navChannel.receiveAsFlow()

        var currentRoute: MedicationRoute? = null
            private set
        private var loadCount = 0
        private var screenCount = 0
        private var midnightJob: Job? = null

        val today: LocalDate get() = FamilyCalendar.date(clock.instant())

        fun onAction(action: MedicationListAction) {
            when (action) {
                MedicationListAction.Load -> viewModelScope.launch { load() }
                MedicationListAction.Started -> start()
                MedicationListAction.Stopped -> stop()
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
                is MedicationListAction.Restart -> viewModelScope.launch { restart(action.prescriptionId) }
            }
        }

        /** 약 화면이 앞에 온다. 불러오고, 화면이 있는 동안 0시(가족 시간대)마다 다시 불러온다 */
        private fun start() {
            screenCount++
            viewModelScope.launch { load() }
            if (midnightJob != null) return
            midnightJob =
                viewModelScope.launch {
                    while (true) {
                        val now = clock.instant()
                        val midnight = FamilyCalendar.instant(today.plusDays(1), LocalTime.MIDNIGHT)
                        delay(Duration.between(now, midnight).toMillis())
                        // 불러오기가 실패해도 보던 목록은 새 날짜를 따른다
                        _state.update { rebuild(it) }
                        launch { load() }
                    }
                }
        }

        /** 약 화면이 벗어난다. 목록과 상세가 함께 쓰므로 남은 화면이 없을 때만 0시를 기다리지 않는다 */
        private fun stop() {
            if (--screenCount > 0) return
            midnightJob?.cancel()
            midnightJob = null
        }

        suspend fun load() {
            val current = ++loadCount
            try {
                val loaded = repository.load(family.id, today)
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
            val isPrescription = from is MedicationRoute.Prescribe || from is MedicationRoute.EditPrescription

            fun leave() {
                if (currentRoute == from) move(MedicationNavRequest.Pop(from))
            }
            when {
                error == AppError.Forbidden -> notify(MedicationNotice.Forbidden)
                // 걸기의 404는 약이나 반려동물이 없어진 것이다. 약이면 아래의 다시 불러오기가 알린다.
                error == AppError.NotFound && from is MedicationRoute.Prescribe -> {
                    notify(MedicationNotice.PetNotFound)
                    leave()
                }
                error == AppError.NotFound && isPrescription -> {
                    notify(MedicationNotice.PrescriptionNotFound)
                    leave()
                }
                error == AppError.NotFound -> {
                    notify(MedicationNotice.NotFound)
                    if (currentRoute == from) move(MedicationNavRequest.ToList(from))
                }
                isPrescription -> {
                    notify(MedicationNotice.PrescriptionStale)
                    leave()
                }
                else -> {
                    notify(MedicationNotice.Stale)
                    if (from is MedicationRoute.Edit) leave()
                }
            }
            load()
            if (error == AppError.NotFound && from is MedicationRoute.Prescribe && isMissingMedication(from.medicationId)) {
                notify(MedicationNotice.NotFound)
                move(MedicationNavRequest.ToList(currentRoute ?: MedicationRoute.Detail(from.medicationId)))
            }
        }

        private fun isMissingMedication(medicationId: String): Boolean {
            val snapshot = _state.value.snapshot ?: return false
            return snapshot.medication(medicationId) == null
        }

        fun saveFailedAfterLeaving() = notify(MedicationNotice.SaveFailed)

        fun prescribe(medicationId: String) = push(MedicationRoute.Prescribe(medicationId))

        fun editPrescription(prescriptionId: String) = push(MedicationRoute.EditPrescription(prescriptionId))

        /** RX-17 다이얼로그의 `처방 보기`. 걸기 화면은 처방 화면으로 바꾼다. */
        fun showPrescription(prescriptionId: String) {
            val from = currentRoute ?: return
            val to = MedicationRoute.EditPrescription(prescriptionId)
            move(
                if (from is MedicationRoute.Prescribe) {
                    MedicationNavRequest.Replace(from, to)
                } else {
                    MedicationNavRequest.Push(from, to)
                },
            )
        }

        /** 처방을 건 뒤 그 약의 상세로 간다(#26 AC-8). */
        suspend fun prescribed(from: MedicationRoute) {
            if (currentRoute == from) move(MedicationNavRequest.Pop(from))
            onPrescribed()
            load()
        }

        suspend fun prescriptionChanged(
            notice: MedicationNotice?,
            from: MedicationRoute,
        ) {
            if (currentRoute == from) move(MedicationNavRequest.Pop(from))
            _state.update { it.copy(notice = notice) }
            load()
        }

        /** 끝낸 처방을 바로 다시 먹인다(토스트의 `되돌리기`). */
        private suspend fun restart(prescriptionId: String) {
            val prescription =
                _state.value.snapshot
                    ?.prescription(prescriptionId) ?: return
            val start = today.plusDays(1)
            try {
                val outcome = repository.reactivatePrescription(prescriptionId, prescription.endDate?.takeIf { it >= start })
                if (outcome == PrescriptionSaveOutcome.ALREADY_ACTIVE) notify(MedicationNotice.PrescriptionStale)
            } catch (e: AppError) {
                notify(
                    when (e) {
                        AppError.Forbidden -> MedicationNotice.Forbidden
                        AppError.NotFound -> MedicationNotice.PrescriptionNotFound
                        is AppError.Conflict -> MedicationNotice.PrescriptionStale
                        else -> MedicationNotice.SaveFailed
                    },
                )
            }
            load()
        }

        private fun push(to: MedicationRoute) {
            val from = currentRoute ?: return
            move(MedicationNavRequest.Push(from, to))
        }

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
            when (route) {
                MedicationRoute.Add -> return
                is MedicationRoute.Edit -> if (snapshot.medication(route.medicationId) != null) return
                is MedicationRoute.Detail -> if (snapshot.medication(route.medicationId) != null) return
                is MedicationRoute.Prescribe -> if (snapshot.medication(route.medicationId) != null) return
                is MedicationRoute.EditPrescription -> {
                    if (snapshot.prescription(route.prescriptionId) != null) return
                    notify(MedicationNotice.PrescriptionNotFound)
                    move(MedicationNavRequest.Pop(route))
                    return
                }
            }
            notify(MedicationNotice.NotFound)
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
                    if (pet == null || pet.isStarred || snapshot.isActive(prescription, today) != isActive) {
                        null
                    } else {
                        MedicationPrescriptionItem(
                            id = prescription.id,
                            petName = pet.name,
                            petIcon = pet.icon,
                            schedule = text.schedule(prescription, medication.unit),
                            period = text.period(prescription, isActive, today),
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
