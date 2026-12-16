package app.yakmeogeotgae.platform

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.yakmeogeotgae.core.data.account.LoginProviderStore
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 로그인 수단을 마지막 가족과 같은 설정 DataStore(`yak_settings`)에 `KAKAO`나 `APPLE`로 둔다(spec #36 "AI가 정한 것").
 * 읽거나 쓰지 못하면 값이 없는 것으로 보고 넘어간다. `로그아웃` 줄의 보조 글만 없어진다.
 */
class DataStoreLoginProviderStore(
    private val dataStore: DataStore<Preferences>,
) : LoginProviderStore {
    override suspend fun load(): SocialProvider? =
        quietly { dataStore.data.first()[KEY] }?.let { value -> SocialProvider.entries.firstOrNull { it.name == value } }

    override suspend fun save(provider: SocialProvider) {
        quietly { dataStore.edit { it[KEY] = provider.name } }
    }

    override suspend fun clear() {
        quietly { dataStore.edit { it.remove(KEY) } }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private companion object {
        val KEY = stringPreferencesKey(LoginProviderStore.KEY)
    }
}
