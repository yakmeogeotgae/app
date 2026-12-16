package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InviteCheckOutcome
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.JoinRejection
import app.yakmeogeotgae.launch.LaunchOptionsStore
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
import java.time.Instant
import javax.inject.Inject

data class JoinCodeUiState(
    /** 칸의 코드. `CodeInput`이 대문자로 바꾸고 영문·숫자만 남긴다 */
    val code: String = "",
    val error: JoinRejection? = null,
    /** 입력을 막은 동안 풀리는 시각(FAM-21) */
    val lockedUntil: Instant? = null,
    /** 풀리기까지 남은 초. 1초마다 줄어든다 */
    val remainingSeconds: Long = 0,
    val isChecking: Boolean = false,
    val showsSaveFailure: Boolean = false,
    /** 이미 참여한 가족. 다이얼로그로 알린다(FAM-13) */
    val alreadyJoined: Family? = null,
) {
    val isLocked: Boolean get() = lockedUntil != null

    val isError: Boolean get() = error != null

    /** 코드와 가족 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "JoinCodeUiState(error=$error, locked=$isLocked, checking=$isChecking)"
}

sealed interface JoinCodeAction {
    data class ChangeCode(
        val code: String,
    ) : JoinCodeAction {
        override fun toString(): String = "ChangeCode(<redacted>)"
    }

    /** `CodeInput`이 6자리가 찼을 때 보낸다(AC-20) */
    data class Submit(
        val code: String,
    ) : JoinCodeAction {
        override fun toString(): String = "Submit(<redacted>)"
    }

    /** 이미 참여한 가족 다이얼로그의 확인(AC-23) */
    data object ConfirmAlreadyJoined : JoinCodeAction

    /**
     * 화면이 보였다. 참여 확인에서 거절돼 돌아왔으면 칸을 비우고 거절을 보여 준다(AC-30).
     * 화면이 보인 뒤에 오류가 바뀌어야 칸이 흔들린다(iOS `onAppear`의 `takeRejection`과 같다).
     */
    data object Appear : JoinCodeAction

    data object DismissSaveFailure : JoinCodeAction

    data object Retry : JoinCodeAction
}

/**
 * B2-JoinCode. 6자리를 다 넣으면 바로 코드의 가족을 확인한다(FAM-11, FAM-13, FAM-14, FAM-21).
 * 확인은 화면을 떠나면 멈추고 결과를 버린다. 떠난 흐름에 화면을 쌓지 않는다.
 */
@HiltViewModel
class JoinCodeViewModel
    @Inject
    constructor(
        private val family: FamilyRepository,
        private val flow: AppFlow,
        private val requests: FamilyRequestGate,
        private val clock: Clock,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        private val _state = MutableStateFlow(JoinCodeUiState())
        val state: StateFlow<JoinCodeUiState> = _state.asStateFlow()
        private var lastCode = ""
        private var lockJob: Job? = null
        private var clearJob: Job? = null

        init {
            if (launch.options.fillsDesignSample) _state.update { it.copy(code = "KG4A2") }
        }

        fun onAction(action: JoinCodeAction) {
            when (action) {
                is JoinCodeAction.ChangeCode -> changeCode(action.code)
                is JoinCodeAction.Submit -> submit(action.code)
                JoinCodeAction.ConfirmAlreadyJoined -> confirmAlreadyJoined()
                JoinCodeAction.Appear -> flow.consumeJoinRejection()?.let(::apply)
                JoinCodeAction.DismissSaveFailure -> _state.update { it.copy(showsSaveFailure = false) }
                JoinCodeAction.Retry -> {
                    _state.update { it.copy(showsSaveFailure = false) }
                    submit(lastCode)
                }
            }
        }

        /** 다시 입력하면 오류가 사라진다(AC-21). */
        private fun changeCode(code: String) {
            _state.update {
                if (code.isNotEmpty() && code != it.code && !it.isLocked) it.copy(code = code, error = null) else it.copy(code = code)
            }
        }

        private fun submit(code: String) {
            val current = _state.value
            if (current.isChecking || current.isLocked || code.length != CODE_LENGTH) return
            _state.update { it.copy(isChecking = true) }
            lastCode = code
            clearJob?.cancel()
            viewModelScope.launch {
                val session = flow.session
                try {
                    when (val outcome = family.checkInvite(code)) {
                        is InviteCheckOutcome.Found -> {
                            _state.update { it.copy(code = "") }
                            if (flow.session == session) flow.showJoinConfirm(outcome.check, code)
                        }
                        is InviteCheckOutcome.AlreadyJoined -> _state.update { it.copy(alreadyJoined = outcome.family) }
                        InviteCheckOutcome.InvalidCode -> reject(JoinRejection.InvalidCode, code)
                        InviteCheckOutcome.Banned -> reject(JoinRejection.Banned, code)
                        is InviteCheckOutcome.Limited -> apply(JoinRejection.Limited(outcome.until))
                    }
                } catch (e: AppError) {
                    // 오프라인, 5xx. 코드는 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
                    _state.update { it.copy(showsSaveFailure = true) }
                } finally {
                    _state.update { it.copy(isChecking = false) }
                }
            }
        }

        private fun apply(rejection: JoinRejection) {
            _state.update { it.copy(code = "") }
            when (rejection) {
                is JoinRejection.Limited -> lock(rejection.until)
                JoinRejection.InvalidCode, JoinRejection.Banned -> _state.update { it.copy(error = rejection) }
            }
        }

        /** 틀린 코드를 0.6초 보인 뒤 비운다(12-motion M12). 그 전에 글자를 고치면 오류가 사라지고 비우지 않는다. */
        private fun reject(
            rejection: JoinRejection,
            submitted: String,
        ) {
            _state.update { it.copy(error = rejection) }
            clearJob =
                viewModelScope.launch {
                    delay(ComponentMotion.CODE_ERROR_HOLD)
                    _state.update { if (it.error != null && it.code == submitted) it.copy(code = "") else it }
                }
        }

        private fun confirmAlreadyJoined() {
            val joined = _state.value.alreadyJoined ?: return
            _state.update { it.copy(alreadyJoined = null) }
            // 사용자가 고른 가족이라 저장한 뒤에는 화면을 떠났어도 그 가족으로 간다.
            val session = flow.session
            requests.detach {
                family.select(joined)
                if (flow.session == session) flow.enterFamily(joined)
            }
        }

        private fun lock(until: Instant) {
            _state.update { it.copy(error = JoinRejection.Limited(until), lockedUntil = until) }
            lockJob?.cancel()
            lockJob = viewModelScope.launch { countDown(until) }
        }

        /** 풀리는 시각이 되면 잠금을 풀고 칸을 비운다(10-exceptions 2절 "0초가 되면 자동으로 풀어요"). */
        private suspend fun countDown(until: Instant) {
            while (true) {
                val left = Duration.between(clock.instant(), until).toMillis()
                if (left <= 0) break
                _state.update { it.copy(remainingSeconds = (left + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND) }
                delay(MILLIS_PER_SECOND)
            }
            _state.update { it.copy(lockedUntil = null, remainingSeconds = 0, error = null, code = "") }
        }

        private companion object {
            const val CODE_LENGTH = 6
            const val MILLIS_PER_SECOND = 1_000L
        }
    }
