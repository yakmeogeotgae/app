package app.yakmeogeotgae.core.data.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** 로그인이 만료됐음을 알린다(NOTI-8). 실제 클라이언트는 토큰 갱신이 실패한 401에서 [expire]를 부른다(#44). */
class SessionExpiry {
    private val isExpired = MutableStateFlow(false)

    /** 만료될 때마다 하나를 준다. 이미 만료된 채로 구독하면 바로 하나를 준다 */
    fun events(): Flow<Unit> = isExpired.filter { it }.map { }

    fun expire() {
        isExpired.value = true
    }

    /** 다시 로그인했다 */
    fun clear() {
        isExpired.value = false
    }
}
