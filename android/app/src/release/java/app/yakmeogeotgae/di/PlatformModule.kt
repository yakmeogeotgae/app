package app.yakmeogeotgae.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.yakmeogeotgae.feature.alerts.AlertStore
import app.yakmeogeotgae.feature.alerts.DataStoreAlertStore
import app.yakmeogeotgae.flow.SituationRunner
import app.yakmeogeotgae.platform.NetworkMonitor
import app.yakmeogeotgae.platform.NotificationPermission
import app.yakmeogeotgae.platform.SystemNetworkMonitor
import app.yakmeogeotgae.platform.SystemNotificationPermission
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 릴리스의 네트워크, 알림 권한, 안내 저장. 디버그 짝은 `MockApiModule`이 상황을 흉내 낼 수 있게 감싼다. */
@Module
@InstallIn(SingletonComponent::class)
object PlatformModule {
    @Provides
    @Singleton
    fun networkMonitor(
        @ApplicationContext context: Context,
    ): NetworkMonitor = SystemNetworkMonitor(context)

    @Provides
    @Singleton
    fun alertStore(
        @SettingsStore dataStore: Lazy<DataStore<Preferences>>,
    ): AlertStore = DataStoreAlertStore(dataStore.get())

    @Provides
    fun notificationPermission(
        @ApplicationContext context: Context,
        store: AlertStore,
    ): NotificationPermission = SystemNotificationPermission(context, store)

    /** 릴리스에는 상황 메뉴가 없다 */
    @Provides
    @Singleton
    fun situationRunner(): SituationRunner = SituationRunner { }
}
