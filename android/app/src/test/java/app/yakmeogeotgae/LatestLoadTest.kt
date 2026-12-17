package app.yakmeogeotgae

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LatestLoadTest {
    @Test
    fun `앞 불러오기가 밀리면 늦게 시작한 불러오기의 결과를 돌려준다`() =
        runTest {
            listOf(true, false).forEach { result ->
                val loads = LatestLoad()
                val first = CompletableDeferred<Unit>()
                val second = CompletableDeferred<Unit>()
                val older =
                    async {
                        loads.run {
                            first.await()
                            false
                        }
                    }
                val newer =
                    async {
                        loads.run {
                            second.await()
                            result
                        }
                    }
                runCurrent()

                first.complete(Unit)
                runCurrent()
                second.complete(Unit)

                assertEquals(result, older.await())
                assertEquals(result, newer.await())
            }
        }

    @Test
    fun `늦게 시작한 불러오기가 먼저 끝나도 앞 불러오기가 그 결과를 돌려준다`() =
        runTest {
            val loads = LatestLoad()
            val first = CompletableDeferred<Unit>()
            val older =
                async {
                    loads.run {
                        first.await()
                        false
                    }
                }
            runCurrent()

            val newer = loads.run { true }
            first.complete(Unit)

            assertEquals(true, newer)
            assertEquals(true, older.await())
        }

    @Test
    fun `늦게 시작한 불러오기가 취소되면 기다리던 쪽은 실패로 끝난다`() =
        runTest {
            val loads = LatestLoad()
            val first = CompletableDeferred<Unit>()
            val older =
                async {
                    loads.run {
                        first.await()
                        true
                    }
                }
            runCurrent()
            val newer = async { loads.run { CompletableDeferred<Boolean>().await() } }
            runCurrent()
            first.complete(Unit)
            runCurrent()

            newer.cancel()

            assertEquals(false, older.await())
        }
}
