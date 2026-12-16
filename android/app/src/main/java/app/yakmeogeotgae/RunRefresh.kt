package app.yakmeogeotgae

import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import kotlinx.coroutines.delay

/**
 * 당겨서 새로고침 한 번(12-motion M10). 불러오고, 성공하면 1초 동안 알린 뒤 돌아온다.
 * [load]는 새로 불러왔으면 참을 돌려준다.
 */
suspend fun runRefresh(
    show: (MascotRefreshState) -> Unit,
    load: suspend () -> Boolean,
) {
    show(MascotRefreshState.LOADING)
    val state = MascotRefreshState.finished(load())
    show(state)
    if (state == MascotRefreshState.DONE) {
        delay(ComponentMotion.REFRESH_DONE)
        show(MascotRefreshState.IDLE)
    }
}
