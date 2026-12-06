package app.yakmeogeotgae.core.data.auth

import app.yakmeogeotgae.core.domain.auth.AuthTokens
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 서버 토큰의 저장소. 앱은 Keystore로 암호화한 DataStore 구현(`KeystoreTokenStore`)을 쓴다(ADR-0010). */
interface TokenStore {
    suspend fun load(): AuthTokens?

    suspend fun save(tokens: AuthTokens)

    suspend fun clear()
}

/** 메모리에만 두는 저장소. 테스트와 프리뷰가 쓴다. */
class InMemoryTokenStore(
    private var tokens: AuthTokens? = null,
) : TokenStore {
    private val mutex = Mutex()

    override suspend fun load(): AuthTokens? = mutex.withLock { tokens }

    override suspend fun save(tokens: AuthTokens) {
        mutex.withLock { this.tokens = tokens }
    }

    override suspend fun clear() {
        mutex.withLock { tokens = null }
    }
}
