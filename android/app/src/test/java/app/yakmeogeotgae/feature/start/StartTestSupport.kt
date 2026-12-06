package app.yakmeogeotgae.feature.start

import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** 뷰모델 테스트의 Main 디스패처를 테스트 디스패처로 바꾼다. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

/** 소셜 로그인의 가짜. 부른 횟수를 세고, [gate]를 주면 풀 때까지 기다린다. */
class FakeSocialLoginClient(
    private val failure: SocialLoginError? = null,
    private val gate: CompletableDeferred<Unit>? = null,
) : SocialLoginClient {
    var calls = 0
        private set

    override suspend fun signIn(provider: SocialProvider): String {
        calls += 1
        gate?.await()
        failure?.let { throw it }
        return "social-${provider.name}"
    }
}
