package app.yakmeogeotgae.flow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.push.PushTokens
import app.yakmeogeotgae.core.domain.push.PushPayload
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 기기 토큰 등록과, 누른 푸시의 가족으로 바꾸고 화면을 여는 일(#43). iOS `PushOpener`와 `AppRootView`의 등록과 같다. */
@HiltViewModel
class PushViewModel
    @Inject
    constructor(
        private val inbox: PushInbox,
        private val flow: AppFlow,
        private val auth: AuthRepository,
        private val family: FamilyRepository,
        private val tokens: PushTokens,
    ) : ViewModel() {
        val pending: StateFlow<PushPayload?> = inbox.pending
        val tokenRevision: StateFlow<Int> = inbox.tokenRevision
        private var openJob: Job? = null

        /** 로그인한 기기를 등록한다(AC-1) */
        fun register() {
            viewModelScope.launch { tokens.currentToken()?.let { auth.registerDevice(it) } }
        }

        /**
         * 지금 가족이 다르면 바꾸기만 하고, 그 가족의 오늘 화면이 생기면 다시 불려 [openToday]로 연다.
         * [todayFamilyId]는 오늘 화면이 지금 보는 가족이다.
         */
        @Suppress("SwallowedException")
        fun open(
            todayFamilyId: String?,
            openToday: (PushPayload) -> Unit,
        ) {
            openJob?.cancel()
            val payload = inbox.pending.value ?: return
            val current = flow.currentFamily.value ?: return
            if (current.id == payload.familyId) {
                if (todayFamilyId != current.id) return
                inbox.consume(payload)
                flow.showPushTarget(current)
                openToday(payload)
                return
            }
            openJob =
                viewModelScope.launch {
                    // 속하지 않은 가족이거나 읽지 못하면 화면을 바꾸지 않는다(AC-9)
                    val found =
                        try {
                            family.families().firstOrNull { it.id == payload.familyId }
                        } catch (e: AppError) {
                            // 로그인이 만료됐으면 다시 로그인한 뒤에 연다(AC-10)
                            if (e == AppError.Unauthorized) return@launch
                            null
                        }
                    if (inbox.pending.value != payload) return@launch
                    if (found == null) {
                        inbox.consume(payload)
                        return@launch
                    }
                    family.select(found)
                    flow.showPushTarget(found)
                }
        }
    }
