package app.yakmeogeotgae.di

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.platform.MockSocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/**
 * 백엔드가 준비되기 전의 목 API와 목 소셜 로그인. 디버그 빌드에만 있다(#56).
 * 릴리스에는 이 바인딩이 없어, 실제 구현을 붙이기 전에는 의존성 그래프가 완성되지 않는다.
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

    @Provides
    fun apiClient(mock: MockApiClient): ApiClient = mock

    @Provides
    @Singleton
    fun socialLoginClient(): SocialLoginClient = MockSocialLoginClient()
}
