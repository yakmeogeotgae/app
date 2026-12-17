package app.yakmeogeotgae.platform

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton

/** 지금 앞에 있는 액티비티. 카카오 로그인 창은 액티비티에서 열어야 한다(#41). 약하게 들고 있어 새지 않는다. */
@Singleton
class CurrentActivity
    @Inject
    constructor() : Application.ActivityLifecycleCallbacks {
        private var reference = WeakReference<Activity>(null)

        fun get(): Activity? = reference.get()

        override fun onActivityResumed(activity: Activity) {
            reference = WeakReference(activity)
        }

        override fun onActivityDestroyed(activity: Activity) {
            if (reference.get() === activity) reference = WeakReference(null)
        }

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) = Unit

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit
    }
