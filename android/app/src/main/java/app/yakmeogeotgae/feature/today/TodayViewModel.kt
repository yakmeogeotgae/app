package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.component.DoseRowEffectKind
import app.yakmeogeotgae.core.domain.DoseRowTiming
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.time.KoreanTime
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

enum class TodayPhase {
    LOADING,

    /** 처음 불러오기가 실패함. 전체 화면 오류(AC-27) */
    FAILED,
    LOADED,
}

/** 기록 실패 토스트의 `다시 시도`가 다시 할 일 */
sealed interface TodayRetry {
    data class Give(
        val doseId: String,
    ) : TodayRetry

    data class Undo(
        val doseId: String,
    ) : TodayRetry
}

sealed interface TodayToast {
    /** 먹였어요·늦은 기록. `되돌리기`가 그 복용의 기록을 취소한다 */
    data class Given(
        val message: String,
        val doseId: String,
    ) : TodayToast

    data object Canceled : TodayToast

    data class Failed(
        val retry: TodayRetry,
    ) : TodayToast

    /** 앞의 토스트를 닫는다(409 등으로 다시 불러올 때) */
    data object Dismiss : TodayToast
}

data class TodayToastRequest(
    val id: Int,
    val toast: TodayToast,
)

@Immutable
data class TodayUiState(
    val familyId: String? = null,
    val familyName: String = "",
    val phase: TodayPhase = TodayPhase.LOADING,
    val content: TodayContent? = null,
    val toast: TodayToastRequest? = null,
    val celebration: Celebration? = null,
)

/** 먹였어요의 완료 효과: 평소 발도장(M3b), 그날 마지막 약이면 마스코트(M3c) */
data class Celebration(
    val id: Int,
    val doseId: String,
    val kind: DoseRowEffectKind,
)

sealed interface TodayAction {
    /** 지금 가족. 가족이 바뀌면 처음부터, 같은 가족이면 값만 바꾼다(AC-28) */
    data class Open(
        val family: Family,
    ) : TodayAction

    /** 화면이 앞에 옴: 불러오고 경계 시각마다 다시 불러온다(AC-22, AC-23) */
    data object Start : TodayAction

    data object Stop : TodayAction

    data object Close : TodayAction

    data object RetryLoad : TodayAction

    data class Give(
        val doseId: String,
    ) : TodayAction

    data class Undo(
        val doseId: String,
    ) : TodayAction

    data class RetryRecord(
        val retry: TodayRetry,
    ) : TodayAction

    /** 토스트를 띄웠다. 화면이 다시 만들어져도 또 띄우지 않는다 */
    data class ToastShown(
        val id: Int,
    ) : TodayAction
}

/**
 * 오늘 화면의 상태(#21, #23). 서버 값을 불러오고, 먹였어요와 되돌리기를 누른 즉시 반영한 뒤 서버 결과로 맞춘다.
 * 실패하면 누르기 전으로 되돌린다(architecture.md 상태와 데이터 흐름). 오프라인의 기록은 쌓아 두지 않는다(DOSE-3).
 * 탭을 바꿔도 결과의 토스트가 나오도록 `MainHost`가 든다. iOS `TodayViewModel`과 같다.
 */
@HiltViewModel
class TodayViewModel
    @Inject
    constructor(
        private val repository: TodayRepository,
        private val clock: Clock,
        private val text: TodayText,
    ) : ViewModel() {
        /** 가족 하나의 값. 가족을 바꾸면 새로 만들어, 앞 가족의 결과는 화면에 반영하지 않는다(AC-28). */
        private class Session(
            var family: Family,
        ) {
            var phase = TodayPhase.LOADING
            var snapshot: TodaySnapshot? = null

            /** 누른 즉시 보인 복용. 요청이 끝나면 지운다 */
            val overrides = mutableMapOf<String, Dose>()

            /** 서버가 돌려준 기록·취소 결과와 그 순번. 늦게 온 불러오기가 기록 전의 값을 읽었어도 이 값으로 덮는다 */
            val saved = mutableMapOf<String, Pair<Dose, Int>>()
            var saveOrder = 0
            var display = TodayContent.Display()
            val gives = mutableMapOf<String, Job>()
            val undoing = mutableSetOf<String>()
            var recentJob: Job? = null
            var loadToken = 0
        }

        private val _state = MutableStateFlow(TodayUiState())
        val state: StateFlow<TodayUiState> = _state.asStateFlow()

        private var session: Session? = null
        private var refreshJob: Job? = null
        private var eventId = 0

        fun onAction(action: TodayAction) {
            if (action is TodayAction.Open) return open(action.family)
            if (action == TodayAction.Close) return close()
            if (action == TodayAction.Stop) {
                refreshJob?.cancel()
                return
            }
            if (action is TodayAction.ToastShown) {
                _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
                return
            }
            val current = session ?: return
            when (action) {
                TodayAction.Start -> start(current)
                TodayAction.RetryLoad -> viewModelScope.launch { load(current) }
                is TodayAction.Give -> give(current, action.doseId)
                is TodayAction.Undo -> viewModelScope.launch { undo(current, action.doseId) }
                is TodayAction.RetryRecord ->
                    when (val retry = action.retry) {
                        is TodayRetry.Give -> give(current, retry.doseId)
                        is TodayRetry.Undo -> viewModelScope.launch { undo(current, retry.doseId) }
                    }
                is TodayAction.Open, TodayAction.Close, TodayAction.Stop, is TodayAction.ToastShown -> Unit
            }
        }

        private fun open(family: Family) {
            val current = session
            if (current != null && current.family.id == family.id) {
                current.family = family
                _state.update { it.copy(familyName = family.name) }
                return
            }
            refreshJob?.cancel()
            current?.recentJob?.cancel()
            session = Session(family)
            // 앞 가족의 토스트는 `MainHost`가 새 가족의 토스트를 띄우기 전에 닫는다(AC-28, #20 AC-28).
            _state.update { TodayUiState(familyId = family.id, familyName = family.name) }
        }

        /** 로그인한 화면을 벗어남. 다시 들어오면 처음부터 불러온다 */
        private fun close() {
            refreshJob?.cancel()
            session?.recentJob?.cancel()
            session = null
            _state.update { TodayUiState() }
        }

        private fun start(current: Session) {
            refreshJob?.cancel()
            refreshJob =
                viewModelScope.launch {
                    load(current)
                    while (true) {
                        delay(nextRefreshDelay(current))
                        load(current)
                    }
                }
        }

        /** 다음 경계 시각(복용의 경계, 밤 11시, 자정)까지 남은 밀리초. 올림한다 */
        private fun nextRefreshDelay(current: Session): Long {
            val now = clock.instant()
            val doses = current.snapshot?.let { it.doses + it.tomorrowDoses }.orEmpty()
            val next = TimeRules.nextRefresh(doses.map { it.scheduledAt }, now)
            return Duration.between(now, next).plusNanos(NANOS_PER_MILLI - 1).toMillis()
        }

        /** 서버 값으로 다시 그린다. 실패하면 처음이면 오류 화면, 아니면 보던 목록을 둔다(AC-27). */
        @Suppress("SwallowedException")
        private suspend fun load(current: Session) {
            val token = ++current.loadToken
            val startOrder = current.saveOrder
            try {
                var loaded = repository.load(current.family, clock.instant())
                if (token != current.loadToken) return
                // 불러오는 사이에 받은 기록 결과는 읽은 값보다 새것이다. 그 전의 결과는 읽은 값에 들어 있다(리뷰 #21).
                current.saved.values
                    .filter { it.second > startOrder }
                    .forEach { loaded = loaded.replacing(it.first) }
                current.saved.values.removeAll { it.second <= startOrder }
                current.snapshot = loaded
                current.phase = TodayPhase.LOADED
            } catch (error: AppError) {
                if (token != current.loadToken) return
                // 다시 불러오기가 실패하면 보던 목록을 다시 그리지 않고 그대로 둔다(AC-27).
                if (current.snapshot != null) return
                current.phase = TodayPhase.FAILED
            }
            render(current)
        }

        /** 확인 없이 바로 기록한다(AC-11). 요청이 진행 중이거나 기록이 있거나 기록할 수 없는 때면 무시한다(AC-13). */
        private fun give(
            current: Session,
            doseId: String,
        ) {
            if (doseId in current.gives || doseId in current.undoing) return
            val snapshot = current.snapshot ?: return
            val dose = current.dose(doseId)?.takeIf { it.activeRecord == null } ?: return
            val now = clock.instant()
            if (!TimeRules.canRecord(dose.scheduledAt, now)) return
            val isLate = TimeRules.rowTiming(dose.scheduledAt, now) == DoseRowTiming.MISS
            val isToday = snapshot.doses.any { it.id == doseId }
            val isLast = isToday && snapshot.doses.all { it.id == doseId || current.dose(it.id)?.activeRecord != null }

            current.overrides[doseId] = dose.given(snapshot.meId, now)
            showRecent(current, doseId, isLast)
            val kind = if (isLast) DoseRowEffectKind.MASCOT else DoseRowEffectKind.PAW
            _state.update { it.copy(celebration = Celebration(++eventId, doseId, kind)) }
            show(current, TodayToast.Given(givenMessage(dose, isLate, snapshot), doseId))
            render(current)

            val job =
                viewModelScope.launch(start = CoroutineStart.LAZY) {
                    try {
                        apply(current, repository.give(doseId))
                    } catch (error: AppError) {
                        current.overrides.remove(doseId)
                        endRecent(current, doseId)
                        fail(current, error, TodayRetry.Give(doseId))
                    } finally {
                        current.gives.remove(doseId)
                    }
                }
            current.gives[doseId] = job
            job.start()
        }

        /** 토스트의 `되돌리기`: 확인 없이 내 기록을 취소한다(AC-14). 기록 요청이 진행 중이면 끝난 뒤에 한다. */
        private suspend fun undo(
            current: Session,
            doseId: String,
        ) {
            current.gives[doseId]?.join()
            if (doseId in current.undoing) return
            val snapshot = current.snapshot ?: return
            val dose = current.dose(doseId) ?: return
            if (dose.activeRecord?.memberId != snapshot.meId) return
            current.undoing += doseId
            endRecent(current, doseId)
            current.overrides[doseId] = dose.canceled(clock.instant())
            show(current, TodayToast.Canceled)
            render(current)
            try {
                apply(current, repository.cancel(doseId))
            } catch (error: AppError) {
                current.overrides.remove(doseId)
                render(current)
                fail(current, error, TodayRetry.Undo(doseId))
            } finally {
                current.undoing -= doseId
            }
        }

        private fun Session.dose(doseId: String): Dose? =
            overrides[doseId] ?: snapshot?.let { loaded -> (loaded.doses + loaded.tomorrowDoses).firstOrNull { it.id == doseId } }

        private fun apply(
            current: Session,
            saved: Dose,
        ) {
            current.saved[saved.id] = saved to ++current.saveOrder
            current.snapshot = current.snapshot?.replacing(saved)
            current.overrides.remove(saved.id)
            render(current)
        }

        /** 오프라인과 5xx는 기록 실패 토스트, 그 밖의 거절은 서버 값으로 다시 불러온다(AC-15~AC-17). */
        private suspend fun fail(
            current: Session,
            error: AppError,
            retry: TodayRetry,
        ) {
            if (error == AppError.Offline || error == AppError.Server) {
                show(current, TodayToast.Failed(retry))
                render(current)
            } else {
                show(current, TodayToast.Dismiss)
                render(current)
                load(current)
            }
        }

        /** 먹였어요 뒤: cheer와 그 묶음을 펼친 채로 둔다. 마지막 약이면 마스코트(M3c) 동안 다 챙김(M7)을 미룬다. */
        private fun showRecent(
            current: Session,
            doseId: String,
            isLast: Boolean,
        ) {
            current.recentJob?.cancel()
            current.display = TodayContent.Display(cheer = true, heldDoseIds = setOf(doseId), holdsAllDone = isLast)
            val wait = if (isLast) ComponentMotion.DONE_POP.toLong() else Motion.UNDO_WINDOW
            current.recentJob =
                viewModelScope.launch {
                    delay(wait)
                    endRecent(current, doseId)
                }
        }

        private fun endRecent(
            current: Session,
            doseId: String,
        ) {
            if (doseId !in current.display.heldDoseIds) return
            current.recentJob?.cancel()
            current.recentJob = null
            current.display = TodayContent.Display()
            render(current)
        }

        private fun show(
            current: Session,
            toast: TodayToast,
        ) {
            if (current !== session) return
            _state.update { it.copy(toast = TodayToastRequest(++eventId, toast)) }
        }

        private fun givenMessage(
            dose: Dose,
            isLate: Boolean,
            snapshot: TodaySnapshot,
        ): String {
            if (isLate) return text.lateToast(KoreanTime.time(dose.scheduledAt))
            val pet =
                snapshot.pets
                    .firstOrNull { it.id == dose.petId }
                    ?.name
                    .orEmpty()
            val medication =
                snapshot.medications
                    .firstOrNull { it.id == dose.medicationId }
                    ?.name
                    .orEmpty()
            return text.givenToast(pet, medication)
        }

        private fun render(current: Session) {
            if (current !== session) return
            var shown = current.snapshot
            current.overrides.values.forEach { shown = shown?.replacing(it) }
            val content = shown?.let { TodayContent.of(it, clock.instant(), text, current.display) }
            _state.update { it.copy(phase = current.phase, content = content) }
        }

        private companion object {
            const val NANOS_PER_MILLI = 1_000_000L
        }
    }

/** 누른 즉시 보일 먹임. 서버 값이 오면 바뀐다. */
private fun Dose.given(
    memberId: String,
    now: Instant,
): Dose =
    copy(
        status = DoseStatus.GIVEN,
        recordedBy = memberId,
        recordedAt = now,
        givenAt = null,
        skipReason = null,
        history = history + DoseRecord(DoseRecordKind.GIVEN, memberId, now, givenAt = null, skipReason = null, canceledAt = null),
    )

/** 누른 즉시 보일 취소. 상태는 취소한 시각으로 정한다(DOSE-8). */
private fun Dose.canceled(now: Instant): Dose =
    copy(
        status = TimeRules.statusAfterCancel(scheduledAt, now),
        recordedBy = null,
        recordedAt = null,
        givenAt = null,
        skipReason = null,
        history = history.map { if (it.canceledAt == null) it.copy(canceledAt = now) else it },
    )
