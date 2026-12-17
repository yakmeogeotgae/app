package app.yakmeogeotgae.di

import android.content.Context
import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.live.LiveApiClient
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.platform.AppleConfig
import app.yakmeogeotgae.platform.AppleWebLogin
import app.yakmeogeotgae.platform.CurrentActivity
import app.yakmeogeotgae.platform.CustomTabOpener
import app.yakmeogeotgae.platform.KakaoSocialLoginClient
import app.yakmeogeotgae.platform.LiveKakaoGateway
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.UnavailableSocialLoginClient
import app.yakmeogeotgae.platform.appleLoginClientFor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/** 릴리스의 API와 소셜 로그인 바인딩. 실제 서버와 실제 SDK만 쓴다(spec #44 AC-7). 값이 없으면 `verifyReleaseConfig`가 먼저 실패한다. */
@Module
@InstallIn(SingletonComponent::class)
object LiveApiModule {
    @Provides
    @Singleton
    fun apiClient(
        tokenStore: TokenStore,
        clock: Clock,
    ): ApiClient = LiveApiClient(BuildConfig.API_BASE_URL, tokenStore, clock)

    @Provides
    @Singleton
    fun socialLoginClient(
        @ApplicationContext context: Context,
        activities: CurrentActivity,
        apple: AppleWebLogin,
    ): SocialLoginClient =
        appleLoginClientFor(
            AppleConfig.current,
            apple,
            CustomTabOpener(activities),
            KakaoSocialLoginClient(LiveKakaoGateway(context, activities), UnavailableSocialLoginClient()),
        )
}
