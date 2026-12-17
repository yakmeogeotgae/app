package app.yakmeogeotgae.di

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.data.api.live.LiveApiClient
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.domain.model.AppNotice
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.feature.alerts.AlertStore
import app.yakmeogeotgae.feature.alerts.DataStoreAlertStore
import app.yakmeogeotgae.feature.alerts.InMemoryAlertStore
import app.yakmeogeotgae.flow.SituationRunner
import app.yakmeogeotgae.launch.DebugSituation
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.platform.AppleConfig
import app.yakmeogeotgae.platform.AppleWebLogin
import app.yakmeogeotgae.platform.CurrentActivity
import app.yakmeogeotgae.platform.CustomTabOpener
import app.yakmeogeotgae.platform.KakaoAppKey
import app.yakmeogeotgae.platform.LiveKakaoGateway
import app.yakmeogeotgae.platform.MockSocialLoginClient
import app.yakmeogeotgae.platform.NetworkMonitor
import app.yakmeogeotgae.platform.NotificationPermission
import app.yakmeogeotgae.platform.NotificationStatus
import app.yakmeogeotgae.platform.SimulatedNetworkMonitor
import app.yakmeogeotgae.platform.SimulatedNotificationPermission
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SystemNetworkMonitor
import app.yakmeogeotgae.platform.SystemNotificationPermission
import app.yakmeogeotgae.platform.UnavailableSocialLoginClient
import app.yakmeogeotgae.platform.appleLoginClientFor
import app.yakmeogeotgae.platform.socialLoginClientFor
import app.yakmeogeotgae.platform.usesAppleLogin
import app.yakmeogeotgae.platform.usesKakaoSdk
import app.yakmeogeotgae.platform.usesServer
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/**
 * 목 API와 목 소셜 로그인. 디버그 빌드에만 있다(#56). 카카오 앱 키가 있으면 카카오만 실제 SDK를 쓴다(#41).
 * 릴리스의 바인딩은 `src/release`의 `LiveApiModule`이다.
 */
@Module
@InstallIn(SingletonComponent::class)
object MockApiModule {
    /** 시작 인자 `yakMember`, `yakFail`을 따른다. */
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

    /** 서버 주소가 있고 시작 인자가 없으면 실제 서버를 쓴다(spec #44 AC-8). */
    @Provides
    @Singleton
    fun apiClient(
        mock: Lazy<MockApiClient>,
        tokenStore: TokenStore,
        clock: Clock,
        launch: LaunchOptionsStore,
    ): ApiClient =
        if (usesServer(BuildConfig.API_BASE_URL, launch.options, Build.FINGERPRINT)) {
            LiveApiClient(BuildConfig.API_BASE_URL, tokenStore, clock)
        } else {
            mock.get()
        }

    @Provides
    @Singleton
    fun simulatedNetwork(
        @ApplicationContext context: Context,
        launch: LaunchOptionsStore,
    ): SimulatedNetworkMonitor {
        // `yakSituation`은 매번 같은 화면이 나오게 실제 네트워크, 권한, 저장 값을 쓰지 않는다.
        val isolated = launch.options.situation != null
        return SimulatedNetworkMonitor(if (isolated) null else SystemNetworkMonitor(context))
    }

    @Provides
    fun networkMonitor(simulated: SimulatedNetworkMonitor): NetworkMonitor = simulated

    @Provides
    @Singleton
    fun alertStore(
        @SettingsStore dataStore: Lazy<DataStore<Preferences>>,
        launch: LaunchOptionsStore,
    ): AlertStore = if (launch.options.situation != null) InMemoryAlertStore() else DataStoreAlertStore(dataStore.get())

    @Provides
    @Singleton
    fun simulatedPermission(
        @ApplicationContext context: Context,
        launch: LaunchOptionsStore,
        store: AlertStore,
    ): SimulatedNotificationPermission {
        val isolated = launch.options.situation != null
        return SimulatedNotificationPermission(if (isolated) null else SystemNotificationPermission(context, store))
    }

    @Provides
    fun notificationPermission(simulated: SimulatedNotificationPermission): NotificationPermission = simulated

    @Provides
    @Singleton
    fun situationRunner(
        mock: MockApiClient,
        network: SimulatedNetworkMonitor,
        permission: SimulatedNotificationPermission,
        clock: Clock,
        launch: LaunchOptionsStore,
    ): SituationRunner =
        SituationRunner { situation ->
            // 상황은 목에 건다. 실제 서버를 쓰면 아무것도 하지 않는다
            if (usesServer(BuildConfig.API_BASE_URL, launch.options, Build.FINGERPRINT)) return@SituationRunner
            when (situation) {
                // 보던 화면은 그대로 두고 연결만 끊는다(Z6)
                DebugSituation.OFFLINE -> network.set(false)
                DebugSituation.SERVER_ERROR -> mock.simulateFailure(ApiError.Server)
                DebugSituation.SESSION_EXPIRED -> {
                    // `로그인하기`가 성공하게 목의 계정을 회원으로 둔다
                    mock.simulateSignedUpAccount()
                    mock.simulateSessionExpiry()
                }
                DebugSituation.FORCE_UPDATE -> mock.simulateNotice(AppNotice(minimumVersion = "999.0"))
                DebugSituation.TERMS_CHANGED ->
                    mock.simulateNotice(AppNotice(termsChangesOn = FamilyCalendar.date(clock.instant()).plusDays(14)))
                DebugSituation.PERMISSION_SHEET -> permission.set(NotificationStatus.NOT_DETERMINED)
                DebugSituation.NOTIFICATIONS_OFF -> permission.set(NotificationStatus.DENIED)
            }
        }

    @Provides
    @Singleton
    fun socialLoginClient(
        @ApplicationContext context: Context,
        activities: CurrentActivity,
        launch: LaunchOptionsStore,
        apple: AppleWebLogin,
    ): SocialLoginClient =
        socialLoginClientFor(
            usesKakaoSdk(KakaoAppKey.current, launch.options, Build.FINGERPRINT),
            LiveKakaoGateway(context, activities),
            appleLoginClientFor(
                AppleConfig.current.takeIf { usesAppleLogin(it, launch.options, Build.FINGERPRINT) },
                apple,
                CustomTabOpener(activities),
                // 실제 서버에는 목 로그인의 가짜 토큰을 보내지 않는다. 키가 없는 수단은 실패한다
                if (usesServer(BuildConfig.API_BASE_URL, launch.options, Build.FINGERPRINT)) {
                    UnavailableSocialLoginClient()
                } else {
                    MockSocialLoginClient()
                },
            ),
        )
}
