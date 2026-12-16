package app.yakmeogeotgae.core.data.account

import app.yakmeogeotgae.core.domain.auth.SocialProvider

/**
 * 이 기기에서 로그인한 수단. 서버의 내 정보에 없어(백엔드 spec 16) 설정(G1)의 `로그아웃` 줄이 이 값을 보인다.
 * 앱은 설정 DataStore에 `KAKAO`나 `APPLE`로 둔다(`DataStoreLoginProviderStore`).
 * 구현은 실패를 던지지 않는다. iOS `LoginProviderStore`와 같다.
 */
interface LoginProviderStore {
    suspend fun load(): SocialProvider?

    suspend fun save(provider: SocialProvider)

    suspend fun clear()

    companion object {
        /** iOS `UserDefaultsLoginProviderStore.key`와 같다 */
        const val KEY = "loginProvider"
    }
}

/** 테스트와 프리뷰용. */
class InMemoryLoginProviderStore(
    @Volatile private var provider: SocialProvider? = null,
) : LoginProviderStore {
    override suspend fun load(): SocialProvider? = provider

    override suspend fun save(provider: SocialProvider) {
        this.provider = provider
    }

    override suspend fun clear() {
        provider = null
    }
}
