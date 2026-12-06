package app.yakmeogeotgae.di

import app.yakmeogeotgae.flow.FamilyRequestGate
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.ActivityRetainedLifecycle
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** 화면보다 오래 사는 가족 요청의 범위(spec #20 "AI가 정한 것"). 액티비티가 완전히 끝나면 취소한다. */
@Module
@InstallIn(ActivityRetainedComponent::class)
object FlowModule {
    @Provides
    @ActivityRetainedScoped
    fun familyRequestGate(lifecycle: ActivityRetainedLifecycle): FamilyRequestGate {
        // 뷰모델과 같은 메인 스레드에서 상태를 바꾼다(viewModelScope와 같은 디스패처).
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        lifecycle.addOnClearedListener { scope.cancel() }
        return FamilyRequestGate(scope)
    }
}
