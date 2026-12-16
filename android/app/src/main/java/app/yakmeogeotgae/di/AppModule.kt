package app.yakmeogeotgae.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.data.family.LastFamilyStore
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.data.today.TodayRepository
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.platform.AesGcmTokenCipher
import app.yakmeogeotgae.platform.DataStoreLastFamilyStore
import app.yakmeogeotgae.platform.InviteSender
import app.yakmeogeotgae.platform.KeystoreKeys
import app.yakmeogeotgae.platform.KeystoreTokenStore
import app.yakmeogeotgae.platform.LegalLinks
import app.yakmeogeotgae.platform.MockSocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SystemInviteSender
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

/** 파일과 암호화처럼 메인 스레드 밖에서 할 일의 디스패처. 테스트는 바꿔 끼운다(.claude/rules/android.md). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/**
 * 앱이 쓰는 의존성(ADR-0009 Hilt). 백엔드가 준비되기 전에는 목 API와 목 소셜 로그인이다.
 * 실제 연결은 #41, #42, #44의 Android 짝에서 여기서 바꾼다. 그 전까지 릴리스 꾸러미는 만들어지지 않는다(`verifyReleaseConfig`).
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

    /** 디버그 빌드의 `yakMember`, `yakFail`을 따른다. 릴리스 빌드는 기본값이다. */
    @Provides
    @Singleton
    fun mockApiClient(
        launch: LaunchOptionsStore,
        clock: Clock,
    ): MockApiClient {
        val options = launch.options
        return MockApiClient(
            clock = clock,
            currentMemberId = options.member?.let { "member-$it" } ?: MockData.ID.TAEPUNG,
            socialAccountSignedUp = options.socialAccountSignedUp,
            failure = if (options.failsRequests) ApiError.Server else null,
            scenario = options.scenario ?: MockScenario.DESIGN,
        )
    }

    @Provides
    fun apiClient(mock: MockApiClient): ApiClient = mock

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
    ): AuthRepository = AuthRepository(api, tokenStore)

    @Provides
    @Singleton
    fun lastFamilyStore(
        @ApplicationContext context: Context,
        @IoDispatcher io: CoroutineDispatcher,
        launch: LaunchOptionsStore,
    ): LastFamilyStore {
        // 시나리오로 열면 그 시나리오의 가족(콩이네)에서 시작하고, 기기에 남은 마지막 가족을 쓰지도 바꾸지도 않는다.
        if (launch.options.scenario != null) return InMemoryLastFamilyStore(MockData.ID.FAMILY)
        return DataStoreLastFamilyStore(
            PreferenceDataStoreFactory.create(
                // 파일이 망가지면 비운다. 첫 가족을 열면 된다.
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(io + SupervisorJob()),
                produceFile = { context.preferencesDataStoreFile(DataStoreLastFamilyStore.FILE) },
            ),
        )
    }

    @Provides
    fun familyRepository(
        api: ApiClient,
        lastFamilyStore: LastFamilyStore,
    ): FamilyRepository = FamilyRepository(api, lastFamilyStore)

    @Provides
    fun todayRepository(api: ApiClient): TodayRepository = TodayRepository(api)

    @Provides
    fun petRepository(api: ApiClient): PetRepository = PetRepository(api)

    @Provides
    @Singleton
    fun socialLoginClient(): SocialLoginClient = MockSocialLoginClient()

    @Provides
    fun inviteSender(
        @ApplicationContext context: Context,
    ): InviteSender = SystemInviteSender(context)

    @Provides
    fun legalLinks(): LegalLinks = LegalLinks.of(terms = BuildConfig.TERMS_URL, privacy = BuildConfig.PRIVACY_URL)
}
