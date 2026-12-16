package app.yakmeogeotgae.feature.alerts

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** 이 기기에서 이미 보여 준 안내. 구현은 실패를 던지지 않는다. iOS `AlertStore`와 같다. */
interface AlertStore {
    suspend fun seenTermsDate(): LocalDate?

    suspend fun saveSeenTermsDate(date: LocalDate)

    /** Z6c 시트를 보여 줬다 */
    suspend fun askedPermission(): Boolean

    suspend fun saveAskedPermission()

    /** 시스템 권한 창을 띄웠거나 알림이 켜진 적이 있다. Android는 권한 상태만으로 `묻기 전`과 `거절`을 가릴 수 없다 */
    suspend fun requestedPermission(): Boolean

    suspend fun saveRequestedPermission()

    suspend fun offDialogDay(): LocalDate?

    suspend fun saveOffDialogDay(day: LocalDate)
}

/** 설정 DataStore(`yak_settings`)에 둔다. 읽거나 쓰지 못하면 값이 없는 것으로 본다. */
class DataStoreAlertStore(
    private val dataStore: DataStore<Preferences>,
) : AlertStore {
    override suspend fun seenTermsDate(): LocalDate? = date(TERMS)

    override suspend fun saveSeenTermsDate(date: LocalDate) = edit { it[TERMS] = date.toString() }

    override suspend fun askedPermission(): Boolean = read { it[ASKED] } == true

    override suspend fun saveAskedPermission() = edit { it[ASKED] = true }

    override suspend fun requestedPermission(): Boolean = read { it[REQUESTED] } == true

    override suspend fun saveRequestedPermission() = edit { it[REQUESTED] = true }

    override suspend fun offDialogDay(): LocalDate? = date(OFF_DAY)

    override suspend fun saveOffDialogDay(day: LocalDate) = edit { it[OFF_DAY] = day.toString() }

    private suspend fun date(key: Preferences.Key<String>): LocalDate? =
        read { it[key] }?.let { value -> runCatching { LocalDate.parse(value) }.getOrNull() }

    private suspend fun <T> read(block: (Preferences) -> T): T? = quietly { block(dataStore.data.first()) }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        quietly { dataStore.edit(block) }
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
        val TERMS = stringPreferencesKey("seenTermsDate")
        val ASKED = booleanPreferencesKey("askedNotification")
        val REQUESTED = booleanPreferencesKey("requestedNotification")
        val OFF_DAY = stringPreferencesKey("notificationOffDialogDay")
    }
}

/** 테스트와 디버그 상황용. 매번 처음이다 */
class InMemoryAlertStore : AlertStore {
    @Volatile private var terms: LocalDate? = null

    @Volatile private var asked = false

    @Volatile private var requested = false

    @Volatile private var offDay: LocalDate? = null

    override suspend fun seenTermsDate(): LocalDate? = terms

    override suspend fun saveSeenTermsDate(date: LocalDate) {
        terms = date
    }

    override suspend fun askedPermission(): Boolean = asked

    override suspend fun saveAskedPermission() {
        asked = true
    }

    override suspend fun requestedPermission(): Boolean = requested

    override suspend fun saveRequestedPermission() {
        requested = true
    }

    override suspend fun offDialogDay(): LocalDate? = offDay

    override suspend fun saveOffDialogDay(day: LocalDate) {
        offDay = day
    }
}
