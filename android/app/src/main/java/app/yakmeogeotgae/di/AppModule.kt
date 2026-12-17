package app.yakmeogeotgae.di

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.account.LoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.data.family.LastFamilyStore
import app.yakmeogeotgae.core.data.history.HistoryRepository
import app.yakmeogeotgae.core.data.medication.MedicationRepository
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.data.push.PushTokens
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.platform.AesGcmTokenCipher
import app.yakmeogeotgae.platform.CurrentActivity
import app.yakmeogeotgae.platform.DataStoreLastFamilyStore
import app.yakmeogeotgae.platform.DataStoreLoginProviderStore
import app.yakmeogeotgae.platform.FirebasePushTokens
import app.yakmeogeotgae.platform.InviteSender
import app.yakmeogeotgae.platform.KakaoAppKey
import app.yakmeogeotgae.platform.KeystoreKeys
import app.yakmeogeotgae.platform.KeystoreTokenStore
import app.yakmeogeotgae.platform.LegalLinks
import app.yakmeogeotgae.platform.LiveKakaoGateway
import app.yakmeogeotgae.platform.SystemInviteSender
import app.yakmeogeotgae.platform.inviteSenderFor
import app.yakmeogeotgae.platform.usesKakaoSdk
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

/** 설정 DataStore(`yak_settings`) */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SettingsStore

/** 파일과 암호화처럼 메인 스레드 밖에서 할 일의 디스패처. 테스트는 바꿔 끼운다(.claude/rules/android.md). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** 설치된 앱의 버전 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppVersion

/**
 * 앱이 쓰는 의존성(ADR-0009 Hilt). API와 소셜 로그인은 빌드마다 다르다. 디버그는 `src/debug`의 `MockApiModule`이 목을 준다.
 * 남은 연결(API와 릴리스의 소셜 로그인 바인딩, #44)은 `src/release`(또는 여기)에 더한다. 그 전까지 릴리스 꾸러미는 만들어지지 않는다.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    private const val TOKEN_FILE = "yak_tokens"

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO // lint-ui: allow 주입할 디스패처를 만드는 곳

    @Provides
    @Singleton
    fun clock(launch: LaunchOptionsStore): Clock = launch.options.clock(Clock.systemUTC())

    @Provides
    @Singleton
    fun tokenStore(
        @ApplicationContext context: Context,
        @IoDispatcher io: CoroutineDispatcher,
    ): TokenStore {
        val dataStore: DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                // 파일이 망가지면 비우고 토큰이 없는 것으로 본다. 다시 로그인하면 된다.
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(io + SupervisorJob()),
                produceFile = { context.preferencesDataStoreFile(TOKEN_FILE) },
            )
        return KeystoreTokenStore(dataStore, AesGcmTokenCipher(KeystoreKeys::tokenKey), io)
    }

    @Provides
    fun authRepository(
        api: ApiClient,
        tokenStore: TokenStore,
        providerStore: LoginProviderStore,
    ): AuthRepository = AuthRepository(api, tokenStore, providerStore)

    @Provides
    fun accountRepository(
        api: ApiClient,
        tokenStore: TokenStore,
        lastFamilyStore: LastFamilyStore,
        providerStore: LoginProviderStore,
        push: PushTokens,
    ): AccountRepository = AccountRepository(api, tokenStore, lastFamilyStore, providerStore, push)

    @Provides
    @Singleton
    fun pushTokens(
        @ApplicationContext context: Context,
    ): PushTokens = FirebasePushTokens(context)

    /** 마지막 가족과 로그인 수단이 함께 쓰는 설정 파일. 한 파일에 DataStore는 하나여야 한다 */
    @Provides
    @Singleton
    @SettingsStore
    fun settingsDataStore(
        @ApplicationContext context: Context,
        @IoDispatcher io: CoroutineDispatcher,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            // 파일이 망가지면 비운다. 첫 가족을 열면 된다.
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(io + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile(DataStoreLastFamilyStore.FILE) },
        )

    @Provides
    @Singleton
    fun loginProviderStore(
        @SettingsStore dataStore: Lazy<DataStore<Preferences>>,
    ): LoginProviderStore = DataStoreLoginProviderStore(dataStore.get())

    @Provides
    @Singleton
    fun lastFamilyStore(
        @SettingsStore dataStore: Lazy<DataStore<Preferences>>,
        launch: LaunchOptionsStore,
    ): LastFamilyStore {
        // 시나리오로 열면 그 시나리오의 가족(콩이네)에서 시작하고, 기기에 남은 마지막 가족을 쓰지도 바꾸지도 않는다.
        if (launch.options.scenario != null) return InMemoryLastFamilyStore(MockData.ID.FAMILY)
        return DataStoreLastFamilyStore(dataStore.get())
    }

    @Provides
    fun familyRepository(
        api: ApiClient,
        lastFamilyStore: LastFamilyStore,
    ): FamilyRepository = FamilyRepository(api, lastFamilyStore)

    @Provides
    fun todayRepository(api: ApiClient): TodayRepository = TodayRepository(api)

    @Provides
    fun historyRepository(api: ApiClient): HistoryRepository = HistoryRepository(api)

    @Provides
    fun petRepository(api: ApiClient): PetRepository = PetRepository(api)

    @Provides
    fun medicationRepository(api: ApiClient): MedicationRepository = MedicationRepository(api)

    @Provides
    fun inviteSender(
        @ApplicationContext context: Context,
        activities: CurrentActivity,
        launch: LaunchOptionsStore,
    ): InviteSender =
        inviteSenderFor(
            usesKakaoSdk(KakaoAppKey.current, launch.options, Build.FINGERPRINT),
            context,
            LiveKakaoGateway(context, activities),
            SystemInviteSender(context),
        )

    @Provides
    @AppVersion
    fun appVersion(): String = BuildConfig.VERSION_NAME

    @Provides
    fun legalLinks(): LegalLinks = LegalLinks.of(terms = BuildConfig.TERMS_URL, privacy = BuildConfig.PRIVACY_URL)
}
