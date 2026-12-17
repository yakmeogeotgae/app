package app.yakmeogeotgae

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.yield

/**
 * 겹친 불러오기는 가장 늦게 시작한 것의 결과를 함께 돌려준다. 앞의 것이 밀려도 당겨서 새로고침은 성공을 안다.
 * 메인 스레드에서만 부른다.
 */
class LatestLoad {
    private var latest = 0
    private var outcome = CompletableDeferred<Boolean>()

    /** [load]는 `isLatest`가 거짓이면 읽은 값을 버린다. 그때 돌려주는 값은 쓰지 않는다. */
    suspend fun run(load: suspend (isLatest: () -> Boolean) -> Boolean): Boolean {
        val token = ++latest
        if (outcome.isCompleted) outcome = CompletableDeferred()
        val round = outcome
        var success = false
        try {
            success = load { token == latest }
        } finally {
            // 늦게 시작한 쪽이 취소되거나 던져도 기다리는 쪽은 풀린다.
            if (token == latest) round.complete(success)
        }
        return if (token == latest) success else awaitLatest()
    }

    private suspend fun awaitLatest(): Boolean {
        while (true) {
            val round = outcome
            val success = round.await()
            // 앞 것을 취소하고 곧바로 다시 시작하는 쪽이 먼저 돌게 한 번 양보한다.
            yield()
            if (round === outcome) return success
        }
    }
}
