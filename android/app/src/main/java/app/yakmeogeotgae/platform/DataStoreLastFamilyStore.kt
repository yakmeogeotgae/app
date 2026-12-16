package app.yakmeogeotgae.platform

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.yakmeogeotgae.core.data.family.LastFamilyStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 마지막으로 본 가족을 설정 DataStore(`yak_settings`)에 둔다(architecture.md 저장, ADR-0010). 나중에 위젯이 같은 값을 읽는다(04 11절).
 * 읽거나 쓰지 못하면 값이 없는 것으로 보고 넘어간다. 첫 가족을 열면 되기 때문이다(spec #20 "AI가 정한 것").
 */
class DataStoreLastFamilyStore(
    private val dataStore: DataStore<Preferences>,
) : LastFamilyStore {
    @Volatile
    override var generation: Int = 0
        private set

    override suspend fun clear() {
        generation += 1
        quietly { dataStore.edit { it.remove(KEY) } }
    }

    override suspend fun load(): String? = quietly { dataStore.data.first()[KEY] }

    override suspend fun save(familyId: String) {
        quietly { dataStore.edit { it[KEY] = familyId } }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    companion object {
        const val FILE = "yak_settings"
        private val KEY = stringPreferencesKey(LastFamilyStore.KEY)
    }
}
