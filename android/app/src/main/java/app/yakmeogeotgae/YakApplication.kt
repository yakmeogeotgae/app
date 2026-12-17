package app.yakmeogeotgae

import android.app.Application
import app.yakmeogeotgae.platform.CurrentActivity
import app.yakmeogeotgae.platform.KakaoAppKey
import app.yakmeogeotgae.platform.PushNotifications
import com.kakao.sdk.common.KakaoSdk
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class YakApplication : Application() {
    @Inject lateinit var currentActivity: CurrentActivity

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(currentActivity)
        KakaoAppKey.current?.let { KakaoSdk.init(this, it) }
        PushNotifications.createChannel(this)
    }
}
