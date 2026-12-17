package app.yakmeogeotgae.feature.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.LatestLoad
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.history.HistoryRepository
import app.yakmeogeotgae.core.data.history.HistorySnapshot
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.runRefresh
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
import java.time.YearMonth
import javax.inject.Inject

enum class HistoryPhase {
    LOADING,

    /** 지금 고른 것을 한 번도 읽지 못함(AC-14) */
    FAILED,
    LOADED,
}

@Immutable
data class HistoryUiState(
    val familyId: String? = null,
    val familyName: String = "",
    val phase: HistoryPhase = HistoryPhase.LOADING,
    val content: HistoryContent? = null,
    /** 당겨서 새로고침(M10) */
    val refresh: MascotRefreshState = MascotRefreshState.IDLE,
)

sealed interface HistoryAction {
    /** 지금 가족. 가족이 바뀌면 이번 달·오늘·`전체`부터다(AC-16) */
    data class Open(
        val family: Family,
    ) : HistoryAction

    /** 화면이 앞에 옴: 불러오고 경계 시각마다 다시 불러온다(AC-15) */
    data object Start : HistoryAction

    data object Stop : HistoryAction

    data object Close : HistoryAction

    data object Retry : HistoryAction

    /** 목록을 당김(M10) */
    data object Refresh : HistoryAction

    data class SelectDay(
        val date: LocalDate,
    ) : HistoryAction

    data class SelectPet(
        val petId: String?,
    ) : HistoryAction

    /** 디버그 시작 화면 `historyPet`: 콩이를 고르고 어제를 연다 */
    data object ShowPetSample : HistoryAction

    /** 이전(-1)·다음(1) 달 */
    data class MoveMonth(
        val months: Long,
    ) : HistoryAction
}

/** 기록 탭의 상태(#31). 고른 달, 날, 반려동물을 서버 값으로 불러온다. iOS `HistoryViewModel`과 같다. */
@HiltViewModel
class HistoryViewModel
    @Inject
    constructor(
        private val repository: HistoryRepository,
        private val clock: Clock,
        private val text: HistoryText,
    ) : ViewModel() {
        /** 가족 하나의 상태. 가족을 바꾸면 새로 만들어 앞 가족의 늦은 결과를 버린다 */
        private class Session(
            var family: Family,
            var selection: HistoryContent.Selection,
        ) {
            var loaded: Pair<HistoryContent.Selection, HistorySnapshot>? = null
            val loads = LatestLoad()

            /** 다른 날이나 달을 고르기 전에는 선택이 오늘을 따라간다(AC-1) */
            var followsToday = true
            var selectionJob: Job? = null
        }

        private val _state = MutableStateFlow(HistoryUiState())
        val state: StateFlow<HistoryUiState> = _state.asStateFlow()

        private var session: Session? = null
        private var isStarted = false
        private var startJob: Job? = null
        private var timerJob: Job? = null
        private var pullJob: Job? = null

        fun onAction(action: HistoryAction) {
            when (action) {
                is HistoryAction.Open -> return open(action.family)
                HistoryAction.Close -> return close()
                HistoryAction.Stop -> return stop()
                else -> Unit
            }
            val current = session ?: return
            when (action) {
                HistoryAction.Start -> start(current)
                HistoryAction.Retry -> reload(current)
                HistoryAction.Refresh -> pull(current)
                is HistoryAction.SelectDay -> selectDay(current, action.date)
                is HistoryAction.SelectPet -> selectPet(current, action.petId)
                is HistoryAction.MoveMonth -> moveMonth(current, action.months)
                HistoryAction.ShowPetSample -> {
                    selectPet(current, MockData.ID.KONGI)
                    selectDay(current, today().minusDays(1))
                }
                is HistoryAction.Open, HistoryAction.Close, HistoryAction.Stop -> Unit
            }
        }

        private fun open(family: Family) {
            val current = session
            if (current != null && current.family.id == family.id) {
                current.family = family
                _state.update { it.copy(familyName = family.name) }
                return
            }
            current?.selectionJob?.cancel()
            startJob?.cancel()
            timerJob?.cancel()
            val today = today()
            session = Session(family, HistoryContent.Selection(YearMonth.from(today), today, petId = null))
            _state.update { HistoryUiState(familyId = family.id, familyName = family.name) }
        }

        private fun close() {
            stop()
            session?.selectionJob?.cancel()
            session = null
            _state.update { HistoryUiState() }
        }

        private fun start(current: Session) {
            isStarted = true
            startJob?.cancel()
            startJob = viewModelScope.launch { load(current) }
        }

        private fun stop() {
            isStarted = false
            startJob?.cancel()
            timerJob?.cancel()
            pullJob?.cancel()
            _state.update { it.copy(refresh = MascotRefreshState.IDLE) }
        }

        /** 당겨서 새로고침. 이미 하고 있으면 무시한다. */
        private fun pull(current: Session) {
            if (pullJob?.isActive == true) return
            pullJob =
                viewModelScope.launch {
                    runRefresh({ state -> _state.update { it.copy(refresh = state) } }) { load(current) }
                }
        }

        /** 다음 경계 시각(오늘 복용의 경계, 밤 11시, 자정)에 다시 불러온다. 앞의 기다림은 버린다 */
        private fun scheduleRefresh(current: Session) {
            timerJob?.cancel()
            if (!isStarted) return
            val now = clock.instant()
            val scheduledAts =
                current.loaded
                    ?.second
                    ?.todayScheduledAts
                    .orEmpty()
            val next = TimeRules.nextRefresh(scheduledAts, now)
            val wait = Duration.between(now, next).plusNanos(NANOS_PER_MILLI - 1).toMillis()
            timerJob =
                viewModelScope.launch {
                    delay(wait)
                    viewModelScope.launch { load(current) }
                }
        }

        private suspend fun load(current: Session): Boolean = current.loads.run { load(current, it) }

        @Suppress("SwallowedException")
        private suspend fun load(
            current: Session,
            isLatest: () -> Boolean,
        ): Boolean {
            followToday(current)
            val target = current.selection
            try {
                val snapshot = repository.load(current.family, target.month, target.date, target.petId, today())
                if (session !== current || !isLatest()) return false
                // 고른 반려동물이 별이 됐으면 `전체`로 돌아간다(PET-10).
                if (target.petId != null && snapshot.day.pets.none { it.id == target.petId && !it.isStarred }) {
                    return selectAllAfterLoss(current)
                }
                current.loaded = target to snapshot
                render(current, HistoryPhase.LOADED)
            } catch (error: AppError) {
                if (session !== current || !isLatest()) return false
                // 고른 반려동물이 지워졌다(백엔드 spec 168 AC-14)
                if (error == AppError.NotFound && target.petId != null) {
                    return selectAllAfterLoss(current)
                }
                // 같은 선택을 다시 불러오다 실패하면 보던 화면을 둔다(AC-14).
                if (current.loaded?.first != target) render(current, HistoryPhase.FAILED)
                scheduleRefresh(current)
                return false
            }
            scheduleRefresh(current)
            return true
        }

        /** 뒤의 날짜와 다른 달의 날짜는 무시한다(AC-4) */
        private fun selectDay(
            current: Session,
            date: LocalDate,
        ) {
            val selection = current.selection
            if (date > today() || YearMonth.from(date) != selection.month || date == selection.date) return
            current.followsToday = date == today()
            select(current, selection.copy(date = date))
        }

        private fun selectPet(
            current: Session,
            petId: String?,
        ) {
            if (petId != current.selection.petId) select(current, current.selection.copy(petId = petId))
        }

        /** 이번 달이면 오늘, 지난 달이면 마지막 날, 뒤의 달이면 고른 날이 없다(AC-6) */
        private fun moveMonth(
            current: Session,
            months: Long,
        ) {
            val month = current.selection.month.plusMonths(months)
            val today = today()
            val thisMonth = YearMonth.from(today)
            val date =
                when {
                    month == thisMonth -> today
                    month < thisMonth -> month.atEndOfMonth()
                    else -> null
                }
            current.followsToday = month == thisMonth
            select(current, current.selection.copy(month = month, date = date))
        }

        private fun followToday(current: Session) {
            val today = today()
            if (!current.followsToday || current.selection.date == today) return
            current.selection = current.selection.copy(month = YearMonth.from(today), date = today)
            render(current)
        }

        private fun select(
            current: Session,
            selection: HistoryContent.Selection,
        ) {
            current.selection = selection
            render(current)
            reload(current)
        }

        private fun reload(current: Session) {
            current.selectionJob?.cancel()
            current.selectionJob = viewModelScope.launch { load(current) }
        }

        private suspend fun selectAllAfterLoss(current: Session): Boolean {
            current.selection = current.selection.copy(petId = null)
            render(current)
            return load(current)
        }

        /** 읽은 값 가운데 지금 고른 것에 맞는 부분만 보인다 */
        private fun render(
            current: Session,
            phase: HistoryPhase? = null,
        ) {
            val content =
                current.loaded?.let { (key, snapshot) ->
                    val selection = current.selection
                    HistoryContent.of(
                        selection = selection,
                        pets = snapshot.day.pets,
                        marks = snapshot.marks.takeIf { key.month == selection.month && key.petId == selection.petId },
                        snapshot = snapshot.day.takeIf { key.date == selection.date },
                        now = clock.instant(),
                        text = text,
                    )
                }
            _state.update { it.copy(phase = phase ?: it.phase, content = content) }
        }

        private fun today(): LocalDate = FamilyCalendar.date(clock.instant())

        private companion object {
            const val NANOS_PER_MILLI = 1_000_000L
        }
    }
