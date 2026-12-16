package app.yakmeogeotgae.flow

import app.yakmeogeotgae.launch.DebugSituation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** 상황을 일으키는 목 조작. 디버그 빌드만 일을 한다(#39 AC-12). */
fun interface SituationControls {
    suspend fun run(situation: DebugSituation)
}

/** 갤러리나 시작 인자가 고른 상황을 탭 화면에 넘긴다. */
class SituationRunner(
    private val controls: SituationControls,
) {
    private val channel = Channel<DebugSituation>(Channel.BUFFERED)
    val requests: Flow<DebugSituation> = channel.receiveAsFlow()

    fun request(situation: DebugSituation) {
        channel.trySend(situation)
    }

    suspend fun apply(situation: DebugSituation) = controls.run(situation)
}
