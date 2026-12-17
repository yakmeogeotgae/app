package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.domain.push.PushPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** 누른 푸시와 FCM 토큰의 갱신을 화면에 넘긴다. 누른 푸시는 탭 화면에 들어가 열 때까지 남는다(#43 AC-10). iOS `PushInbox`와 같다. */
@Singleton
class PushInbox
    @Inject
    constructor() {
        private val _pending = MutableStateFlow<PushPayload?>(null)
        val pending: StateFlow<PushPayload?> = _pending.asStateFlow()

        private val _tokenRevision = MutableStateFlow(0)

        /** FCM 토큰이 바뀐 횟수. 바뀌면 다시 등록한다(AC-1) */
        val tokenRevision: StateFlow<Int> = _tokenRevision.asStateFlow()

        fun receive(payload: PushPayload) {
            _pending.value = payload
        }

        /** [payload]가 아직 남아 있을 때만 지운다. 그새 누른 다른 푸시는 남긴다 */
        fun consume(payload: PushPayload) {
            _pending.compareAndSet(payload, null)
        }

        fun tokenChanged() {
            _tokenRevision.update { it + 1 }
        }
    }
