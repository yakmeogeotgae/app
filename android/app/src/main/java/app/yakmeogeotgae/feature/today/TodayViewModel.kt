package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.LatestLoad
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.component.DoseRowEffectKind
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.DoseRowTiming
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.push.PushPayload
import app.yakmeogeotgae.core.domain.time.KoreanTime
import app.yakmeogeotgae.recorder
import app.yakmeogeotgae.runRefresh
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

    data class Skip(
        val doseId: String,
        val reason: String?,
    ) : TodayRetry {
        /** 사유를 로그에 남기지 않는다(AC-24) */
        override fun toString(): String = "Skip"
    }
}

sealed interface TodayToast {
    /** 그사이 지워진 복용(404) */
    data object Deleted : TodayToast

    /** 누른 푸시의 복용을 이미 처리했다(#43 AC-7) */
    data class AlreadyRecorded(
        val message: String,
    ) : TodayToast

    /** `누나, 엄마에게 잔소리를 보냈어요` */
    data class Nudged(
        val message: String,
    ) : TodayToast

    /** 먹였어요·늦은 기록. `되돌리기`가 그 복용의 기록을 취소한다 */
    data class Given(
        val message: String,
        val doseId: String,
    ) : TodayToast

    data object Canceled : TodayToast

    data object Skipped : TodayToast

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
    /** 열린 시트. 다시 불러올 때마다 새 값으로 만든다(#22 AC-22) */
    val sheet: DoseSheetContent? = null,
    val dialog: TodayDialogRequest? = null,
    /** 건너뛰기 시트에 적는 사유 */
    val skipReason: String = "",
    /** 잔소리 시트의 상태. 시트가 닫히는 동안에도 그릴 수 있게 남긴다 */
    val nudge: NudgeUiState? = null,
    /** 잔소리를 서버가 받을 때마다 커진다. 화면이 햅틱을 한 번 울린다(M6) */
    val nudgeSent: Int? = null,
    /** 누른 푸시가 열라고 한 시각 묶음. 화면이 스크롤하면 비운다(#43 AC-5) */
    val scrollTarget: Instant? = null,
    /** 당겨서 새로고침(M10) */
    val refresh: MascotRefreshState = MascotRefreshState.IDLE,
) {
    /** 보내는 값(앞뒤 공백을 뺀 값)을 서버처럼 코드 포인트로 센다(DOSE-15) */
    val skipReasonCount: Int get() = skipReason.trim().let { it.codePointCount(0, it.length) }

    val canConfirmSkip: Boolean get() = skipReasonCount <= SKIP_REASON_LIMIT
}

/** 건너뛰기 사유의 최대 글자 수(DOSE-15) */
const val SKIP_REASON_LIMIT = 200

/** 먹였어요의 완료 효과: 평소 발도장(M3b), 그날 마지막 약이면 마스코트(M3c) */
data class Celebration(
    val id: Int,
    val doseId: String,
    val kind: DoseRowEffectKind,
)

sealed interface TodayAction {
    /** 누른 푸시의 복용 메뉴나 시각 묶음을 연다(#43 AC-5~AC-8) */
    data class OpenPush(
        val push: PushPayload,
    ) : TodayAction

    data object Scrolled : TodayAction

    /** 지금 가족. 가족이 바뀌면 처음부터, 같은 가족이면 값만 바꾼다(AC-28) */
    data class Open(
        val family: Family,
    ) : TodayAction

    /** 화면이 앞에 옴: 불러오고 경계 시각마다 다시 불러온다(AC-22, AC-23) */
    data object Start : TodayAction

    data object Stop : TodayAction

    data object Close : TodayAction

    data object RetryLoad : TodayAction

    /** 목록을 당김(M10) */
    data object Refresh : TodayAction

    data class Give(
        val doseId: String,
    ) : TodayAction

    data class Undo(
        val doseId: String,
    ) : TodayAction

    data class RetryRecord(
        val retry: TodayRetry,
    ) : TodayAction

    /** 줄의 버튼 밖을 누름. 기록이 있으면 기록 시트, 없으면 복용 시트다 */
    data class RowTapped(
        val doseId: String,
    ) : TodayAction

    data object GiveFromSheet : TodayAction

    data object OpenSkip : TodayAction

    data object CloseSheet : TodayAction

    /** 줄의 종 버튼(#30) */
    data class OpenNudge(
        val doseId: String,
    ) : TodayAction

    /** 복용 시트의 `잔소리하기` */
    data object OpenNudgeFromSheet : TodayAction

    data class ToggleNudgeRecipient(
        val memberId: String,
    ) : TodayAction

    data class SelectNudgeMessage(
        val index: Int,
    ) : TodayAction

    /** [flies]면 종이비행기(M6)가 날아간 뒤 닫는다. 동작 줄이기면 거짓이다 */
    data class ConfirmNudge(
        val flies: Boolean,
    ) : TodayAction

    /** 저장 실패 다이얼로그의 `다시 시도` */
    data object RetryNudge : TodayAction

    data class ChangeSkipReason(
        val reason: String,
    ) : TodayAction

    data object ConfirmSkip : TodayAction

    /** `기록 취소하기` */
    data object RequestCancel : TodayAction

    data class ConfirmCancel(
        val doseId: String,
    ) : TodayAction

    data object CloseDialog : TodayAction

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
            val loads = LatestLoad()
            var openSheet: Pair<DoseSheetContent.Kind, String>? = null

            /** 취소 확인을 받는 복용. 확인하는 사이에 날짜가 바뀌어 목록에서 빠질 수 있다 */
            var cancelTarget: Dose? = null

            /** 새로 불러온 값으로 열 푸시 */
            var pendingPush: PushPayload? = null
            var nudge: NudgeViewModel? = null
            var countDownJob: Job? = null

            /** 저장에 실패한 잔소리. `다시 시도`는 시트를 그사이 바꿔도 이 요청을 그대로 보낸다 */
            var failedNudge: NudgeRequest? = null
        }

        /** 보낸 잔소리 하나. 다시 시도가 같은 값을 보낸다 */
        private class NudgeRequest(
            val nudge: NudgeViewModel,
            val dose: Dose,
            val recipientIds: List<String>,
            val recipientNames: List<String>,
            val message: String,
            val flies: Boolean,
        )

        private val _state = MutableStateFlow(TodayUiState())
        val state: StateFlow<TodayUiState> = _state.asStateFlow()

        private var session: Session? = null
        private var refreshJob: Job? = null
        private var pullJob: Job? = null
        private var eventId = 0

        fun onAction(action: TodayAction) {
            if (action is TodayAction.Open) return open(action.family)
            if (action == TodayAction.Close) return close()
            if (action == TodayAction.Stop) {
                refreshJob?.cancel()
                stopPull()
                return
            }
            if (action is TodayAction.ToastShown) {
                _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
                return
            }
            val current = session ?: return
            when (action) {
                is TodayAction.OpenPush -> openPush(current, action.push)
                TodayAction.Scrolled -> _state.update { it.copy(scrollTarget = null) }
                TodayAction.Start -> start(current)
                TodayAction.RetryLoad -> viewModelScope.launch { load(current) }
                TodayAction.Refresh -> pull(current)
                is TodayAction.Give -> give(current, action.doseId)
                is TodayAction.Undo -> viewModelScope.launch { undo(current, action.doseId) }
                is TodayAction.RetryRecord ->
                    when (val retry = action.retry) {
                        is TodayRetry.Give -> give(current, retry.doseId)
                        is TodayRetry.Undo -> viewModelScope.launch { undo(current, retry.doseId) }
                        is TodayRetry.Skip -> skip(current, retry.doseId, retry.reason)
                    }
                is TodayAction.RowTapped -> openRow(current, action.doseId)
                TodayAction.GiveFromSheet -> giveFromSheet(current)
                TodayAction.OpenSkip -> openSkip(current)
                TodayAction.CloseSheet -> closeSheet(current)
                is TodayAction.OpenNudge -> openNudge(current, action.doseId)
                TodayAction.OpenNudgeFromSheet -> current.openSheet?.let { openNudge(current, it.second) }
                is TodayAction.ToggleNudgeRecipient -> editNudge(current) { it.toggle(action.memberId, clock.instant()) }
                is TodayAction.SelectNudgeMessage -> editNudge(current) { it.selectMessage(action.index) }
                is TodayAction.ConfirmNudge -> confirmNudge(current, action.flies)
                TodayAction.RetryNudge -> retryNudge(current)
                is TodayAction.ChangeSkipReason -> _state.update { it.copy(skipReason = action.reason) }
                TodayAction.ConfirmSkip -> confirmSkip(current)
                TodayAction.RequestCancel -> requestCancel(current)
                is TodayAction.ConfirmCancel -> confirmCancel(current, action.doseId)
                TodayAction.CloseDialog -> _state.update { it.copy(dialog = null) }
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
            stopPull()
            current?.recentJob?.cancel()
            current?.countDownJob?.cancel()
            session = Session(family)
            // 앞 가족의 토스트는 `MainHost`가 새 가족의 토스트를 띄우기 전에 닫는다(AC-28, #20 AC-28).
            _state.update { TodayUiState(familyId = family.id, familyName = family.name) }
        }

        /** 로그인한 화면을 벗어남. 다시 들어오면 처음부터 불러온다 */
        private fun close() {
            refreshJob?.cancel()
            stopPull()
            session?.recentJob?.cancel()
            session?.countDownJob?.cancel()
            session = null
            _state.update { TodayUiState() }
        }

        /** 당겨서 새로고침. 이미 하고 있으면 무시한다. */
        private fun pull(current: Session) {
            if (pullJob?.isActive == true) return
            pullJob =
                viewModelScope.launch {
                    runRefresh({ state -> _state.update { it.copy(refresh = state) } }) { load(current) }
                }
        }

        private fun stopPull() {
            pullJob?.cancel()
            _state.update { it.copy(refresh = MascotRefreshState.IDLE) }
        }

        private fun start(current: Session) {
            refreshJob?.cancel()
            refreshJob =
                viewModelScope.launch {
                    load(current)
                    // 뒤에 있던 동안 지난 시간만큼 남은 분을 다시 센다
                    countDown(current)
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
        private suspend fun load(current: Session): Boolean = current.loads.run { load(current, it) }

        private suspend fun load(
            current: Session,
            isLatest: () -> Boolean,
        ): Boolean {
            val startOrder = current.saveOrder
            try {
                var loaded = repository.load(current.family, clock.instant())
                if (!isLatest()) return false
                // 불러오는 사이에 받은 기록 결과는 읽은 값보다 새것이다. 그 전의 결과는 읽은 값에 들어 있다(리뷰 #21).
                current.saved.values
                    .filter { it.second > startOrder }
                    .forEach { loaded = loaded.replacing(it.first) }
                current.saved.values.removeAll { it.second <= startOrder }
                current.snapshot = loaded
                current.phase = TodayPhase.LOADED
            } catch (error: AppError) {
                if (!isLatest()) return false
                // 만료가 아닌 실패면 누른 푸시를 버린다. 남기면 나중의 새로고침에서 메뉴가 갑자기 뜬다.
                if (error != AppError.Unauthorized) current.pendingPush = null
                // 다시 불러오기가 실패하면 보던 목록을 다시 그리지 않고 그대로 둔다(AC-27).
                if (current.snapshot != null) return false
                current.phase = TodayPhase.FAILED
                render(current)
                return false
            }
            render(current)
            openPendingPush(current)
            return true
        }

        /** 서버에서 다시 읽은 값으로 연다. 화면의 불러오기와 겹치면 늦게 시작한 쪽만 반영되므로, 어느 쪽이든 읽은 뒤에 연다. */
        private fun openPush(
            current: Session,
            push: PushPayload,
        ) {
            closeSheet(current)
            _state.update { it.copy(dialog = null) }
            current.pendingPush = push
            viewModelScope.launch { load(current) }
        }

        private fun openPendingPush(current: Session) {
            val push = current.pendingPush ?: return
            val snapshot = current.snapshot ?: return
            if (current !== session) return
            current.pendingPush = null
            if (push.kind == PushPayload.Kind.DOSE_GIVEN || push.kind == PushPayload.Kind.OTHER) return
            val doseId = push.doseId.takeIf { push.kind != PushPayload.Kind.DOSE_MISSED }
            if (doseId == null) {
                _state.update { it.copy(scrollTarget = push.scheduledAt) }
                return
            }
            val dose = current.dose(doseId) ?: return
            val record = dose.activeRecord
            if (record != null) {
                show(current, TodayToast.AlreadyRecorded(text.alreadyGivenTitle(snapshot.recorder(record, text).nickname)))
            } else {
                open(current, DoseSheetContent.Kind.ACTIONS, doseId)
            }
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
            if (expiresNow(current, dose) || !TimeRules.canRecord(dose.scheduledAt, now)) return
            val isLate = TimeRules.rowTiming(dose.scheduledAt, now) == DoseRowTiming.MISS
            val isToday = snapshot.doses.any { it.id == doseId }
            val isLast = isToday && snapshot.doses.all { it.id == doseId || current.dose(it.id)?.activeRecord != null }

            current.overrides[doseId] = dose.recorded(DoseRecordKind.GIVEN, snapshot.meId, now)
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
                        fail(current, error, dose, TodayRetry.Give(doseId))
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
            if (dose.activeRecord?.memberId != snapshot.meId || expiresNow(current, dose)) return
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
                fail(current, error, dose, TodayRetry.Undo(doseId))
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

        private fun openRow(
            current: Session,
            doseId: String,
        ) {
            val dose = current.dose(doseId) ?: return
            open(current, if (dose.activeRecord == null) DoseSheetContent.Kind.ACTIONS else DoseSheetContent.Kind.RECORD, doseId)
        }

        private fun giveFromSheet(current: Session) {
            val doseId = current.openSheet?.second ?: return
            closeSheet(current)
            give(current, doseId)
        }

        private fun openSkip(current: Session) {
            val doseId = current.openSheet?.second ?: return
            _state.update { it.copy(skipReason = "") }
            open(current, DoseSheetContent.Kind.SKIP, doseId)
        }

        private fun open(
            current: Session,
            kind: DoseSheetContent.Kind,
            doseId: String,
        ) {
            current.openSheet = kind to doseId
            render(current)
        }

        private fun closeSheet(current: Session) {
            current.openSheet = null
            render(current)
        }

        private fun confirmSkip(current: Session) {
            val state = _state.value
            if (!state.canConfirmSkip) return
            val (kind, doseId) = current.openSheet ?: return
            if (kind != DoseSheetContent.Kind.SKIP) return
            val reason = state.skipReason.trim()
            closeSheet(current)
            skip(current, doseId, reason.ifEmpty { null })
        }

        /** 누른 즉시 건너뜀으로 보이고 요청을 보낸다. 요청이 진행 중이거나 기록이 있으면 무시한다. */
        private fun skip(
            current: Session,
            doseId: String,
            reason: String?,
        ) {
            if (doseId in current.gives || doseId in current.undoing) return
            val snapshot = current.snapshot ?: return
            val dose = current.dose(doseId)?.takeIf { it.activeRecord == null } ?: return
            val now = clock.instant()
            if (expiresNow(current, dose) || !TimeRules.canSkip(dose.scheduledAt, now)) return

            current.overrides[doseId] = dose.recorded(DoseRecordKind.SKIPPED, snapshot.meId, now, reason)
            show(current, TodayToast.Skipped)
            render(current)

            val job =
                viewModelScope.launch(start = CoroutineStart.LAZY) {
                    try {
                        apply(current, repository.skip(doseId, reason))
                    } catch (error: AppError) {
                        current.overrides.remove(doseId)
                        fail(current, error, dose, TodayRetry.Skip(doseId, reason))
                    } finally {
                        current.gives.remove(doseId)
                    }
                }
            current.gives[doseId] = job
            job.start()
        }

        /** 시트를 닫고 확인을 받는다 */
        private fun requestCancel(current: Session) {
            val doseId = current.openSheet?.second ?: return
            closeSheet(current)
            val snapshot = current.snapshot ?: return
            val dose = current.dose(doseId) ?: return
            val record = dose.activeRecord ?: return
            if (expiresNow(current, dose)) return
            val now = clock.instant()
            if (!TimeRules.canCancel(dose.scheduledAt, now, isRecorder = record.memberId == snapshot.meId)) return
            current.cancelTarget = dose
            show(current, TodayDialog.cancel(dose, record, snapshot, now, text))
        }

        private fun confirmCancel(
            current: Session,
            doseId: String,
        ) {
            _state.update { it.copy(dialog = null) }
            val target = current.cancelTarget
            if (target != null && target.id == doseId && expiresNow(current, target)) return
            viewModelScope.launch { undo(current, doseId) }
        }

        /** 예정한 날의 밤 12시가 지났으면 안내하고 다시 불러온다. 지났는지를 돌려준다. */
        private fun expiresNow(
            current: Session,
            dose: Dose,
        ): Boolean {
            if (TimeRules.deadline(dose.scheduledAt) > clock.instant()) return false
            closeSheet(current)
            show(current, TodayDialog.TimePassed)
            viewModelScope.launch { load(current) }
            return true
        }

        // 잔소리

        /** 예정 시각 전이거나 처리한 복용이면 무시한다(NOTI-4) */
        private fun openNudge(
            current: Session,
            doseId: String,
        ) {
            val snapshot = current.snapshot ?: return
            val dose = current.dose(doseId)?.takeIf { it.activeRecord == null } ?: return
            if (expiresNow(current, dose) || !TimeRules.canNudge(dose.scheduledAt, clock.instant())) return
            val nudge = NudgeViewModel(dose, snapshot, text)
            current.nudge = nudge
            open(current, DoseSheetContent.Kind.NUDGE, doseId)
            viewModelScope.launch {
                // 읽지 못하면 대기 줄 없이 두고, 보낼 때 서버가 거절한다
                val waits =
                    try {
                        repository.nudgeWaits(current.family.id)
                    } catch (_: AppError) {
                        return@launch
                    }
                nudge.apply(waits, clock.instant())
                if (current.nudge === nudge) countDown(current)
            }
        }

        private fun editNudge(
            current: Session,
            edit: (NudgeViewModel) -> Unit,
        ) {
            current.nudge?.let(edit)
            publishNudge(current)
        }

        private fun publishNudge(current: Session) {
            if (current !== session) return
            val nudge = current.nudge?.uiState(clock.instant())
            _state.update { it.copy(nudge = nudge) }
        }

        /** 남은 분이 바뀌는 때마다 다시 그린다. 대기가 모두 끝나거나 시트가 닫히면 끝난다 */
        private fun countDown(current: Session) {
            current.countDownJob?.cancel()
            if (current.openSheet?.first != DoseSheetContent.Kind.NUDGE) return
            current.countDownJob =
                viewModelScope.launch {
                    while (true) {
                        publishNudge(current)
                        delay(current.nudge?.millisUntilNextMinute(clock.instant()) ?: break)
                    }
                }
        }

        private fun confirmNudge(
            current: Session,
            flies: Boolean,
        ) {
            if (current.openSheet?.first != DoseSheetContent.Kind.NUDGE) return
            val nudge = current.nudge ?: return
            val state = nudge.uiState(clock.instant())
            val dose = current.dose(nudge.doseId) ?: return
            if (!state.canSend || expiresNow(current, dose)) return
            val chosen = state.recipients.filter { it.isSelected }
            send(current, NudgeRequest(nudge, dose, chosen.map { it.id }, chosen.map { it.name }, nudge.message, flies))
        }

        private fun retryNudge(current: Session) {
            _state.update { it.copy(dialog = null) }
            val request = current.failedNudge?.takeIf { !it.nudge.isSending } ?: return
            current.failedNudge = null
            if (expiresNow(current, current.dose(request.dose.id) ?: request.dose)) return
            send(current, request)
        }

        private fun send(
            current: Session,
            request: NudgeRequest,
        ) {
            val nudge = request.nudge
            nudge.isSending = true
            publishNudge(current)
            viewModelScope.launch {
                try {
                    repository.nudge(request.dose.id, request.recipientIds, request.message)
                    nudge.isSent = true
                    publishNudge(current)
                    if (current === session) _state.update { it.copy(nudgeSent = ++eventId) }
                    if (request.flies) delay(ComponentMotion.PLANE_FLIGHT.toLong())
                    closeNudge(current, nudge)
                    show(current, TodayToast.Nudged(text.nudgedToast(request.recipientNames)))
                } catch (error: AppError) {
                    fail(current, error, request)
                } finally {
                    nudge.isSending = false
                    publishNudge(current)
                }
            }
        }

        private fun closeNudge(
            current: Session,
            target: NudgeViewModel,
        ) {
            if (current.nudge !== target || current.openSheet?.first != DoseSheetContent.Kind.NUDGE) return
            closeSheet(current)
        }

        private suspend fun fail(
            current: Session,
            error: AppError,
            request: NudgeRequest,
        ) {
            val nudge = request.nudge
            val dose = request.dose
            when (error) {
                is AppError.Cooldown -> {
                    nudge.reject(error.waits, request.recipientIds, clock.instant())
                    // 보내는 중에 닫은 시트는 다시 열어 보내지 못했음을 알린다
                    if (current.openSheet == null && current.nudge === nudge) {
                        open(current, DoseSheetContent.Kind.NUDGE, dose.id)
                    }
                    countDown(current)
                }
                AppError.Offline, AppError.Server -> {
                    current.failedNudge = request
                    show(current, TodayDialog.NudgeFailed)
                }
                is AppError.Conflict -> {
                    // 그사이 기록했거나 마감이 지났다. 409의 기록을 먼저 쓰고, 없으면 다시 불러온 값을 본다
                    closeNudge(current, nudge)
                    if (error.conflict is ApiConflict.AlreadyRecorded) {
                        explain(current, error.conflict, dose)
                        render(current)
                        load(current)
                        return
                    }
                    load(current)
                    val latest = current.dose(dose.id)
                    val record = latest?.activeRecord
                    if (latest != null && record != null) {
                        explain(current, ApiConflict.AlreadyRecorded(record), latest)
                        render(current)
                    } else {
                        explain(current, ApiConflict.Stale, dose)
                    }
                }
                else -> {
                    closeNudge(current, nudge)
                    load(current)
                }
            }
        }

        private fun show(
            current: Session,
            dialog: TodayDialog,
        ) {
            if (current !== session) return
            _state.update { it.copy(dialog = TodayDialogRequest(++eventId, dialog)) }
        }

        /** 오프라인과 5xx는 기록 실패 토스트다. 409는 다이얼로그로 알리고, 그 밖의 거절과 함께 다시 불러온다. */
        private suspend fun fail(
            current: Session,
            error: AppError,
            dose: Dose,
            retry: TodayRetry,
        ) {
            if (error == AppError.Offline || error == AppError.Server) {
                show(current, TodayToast.Failed(retry))
                render(current)
            } else {
                show(current, if (error == AppError.NotFound) TodayToast.Deleted else TodayToast.Dismiss)
                if (error is AppError.Conflict) explain(current, error.conflict, dose)
                render(current)
                load(current)
            }
        }

        /** [dose]는 요청 전의 값이다. 그사이 날짜가 바뀌어 목록에서 빠져도 안내한다. */
        private fun explain(
            current: Session,
            conflict: ApiConflict,
            dose: Dose,
        ) {
            val snapshot = current.snapshot ?: return
            closeSheet(current)
            when (conflict) {
                is ApiConflict.AlreadyRecorded -> {
                    // 다시 불러오기가 실패해도 줄은 서버의 기록이다.
                    apply(current, dose.applying(conflict.record))
                    // 앞 요청의 응답만 잃은 내 기록이면 알릴 것이 없다.
                    if (conflict.record.memberId == snapshot.meId) return
                    show(current, TodayDialog.alreadyRecorded(conflict.record, dose, snapshot, text))
                }
                ApiConflict.Stale -> {
                    val passed = TimeRules.deadline(dose.scheduledAt) <= clock.instant()
                    show(current, if (passed) TodayDialog.TimePassed else TodayDialog.Stale)
                }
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
            val sheet =
                current.openSheet?.let { (kind, doseId) ->
                    shown?.let { DoseSheetContent.of(kind, doseId, it, clock.instant(), text) }
                }
            if (sheet == null) current.openSheet = null
            if (current.openSheet?.first != DoseSheetContent.Kind.NUDGE) current.countDownJob?.cancel()
            val nudge = current.nudge?.uiState(clock.instant())
            _state.update { it.copy(phase = current.phase, content = content, sheet = sheet, nudge = nudge) }
        }

        private companion object {
            const val NANOS_PER_MILLI = 1_000_000L
        }
    }

/** 누른 즉시 보일 먹임이나 건너뜀. 서버 값이 오면 바뀐다. */
private fun Dose.recorded(
    kind: DoseRecordKind,
    memberId: String,
    now: Instant,
    reason: String? = null,
): Dose = applying(DoseRecord(kind, memberId, now, givenAt = null, skipReason = reason, canceledAt = null))

/** 그 기록을 담은 값. 409 이미 기록됨은 서버가 알려 준 다른 사람의 기록이다. */
private fun Dose.applying(record: DoseRecord): Dose =
    copy(
        status = if (record.kind == DoseRecordKind.GIVEN) DoseStatus.GIVEN else DoseStatus.SKIPPED,
        recordedBy = record.memberId,
        recordedAt = record.recordedAt,
        givenAt = record.givenAt,
        skipReason = record.skipReason,
        history = history + record,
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
