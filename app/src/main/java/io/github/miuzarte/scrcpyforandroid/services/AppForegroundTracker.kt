package io.github.miuzarte.scrcpyforandroid.services

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log

/**
 * 跟踪整个应用是否至少有一个 Activity 处于前台
 *
 * 回到前台时通知当前 [AppRuntime.scrcpy] 读取一次剪贴板
 */
internal object AppForegroundTracker : Application.ActivityLifecycleCallbacks {
    private const val TAG = "AppForeground"

    private var registeredApplication: Application? = null
    private var startedActivityCount = 0

    @Volatile
    var isForeground: Boolean = false
        private set

    fun install(context: Context) {
        val application = context.applicationContext as? Application ?: return
        if (registeredApplication === application) return
        registeredApplication = application
        startedActivityCount = 0
        isForeground = false
        application.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        startedActivityCount++
        Log.d(
            TAG,
            "onActivityStarted ${activity.javaClass.simpleName} count=$startedActivityCount",
        )
        if (startedActivityCount == 1) {
            isForeground = true
            Log.d(TAG, "app entered foreground")
            AppRuntime.scrcpy?.onAppForeground()
        }
    }

    override fun onActivityStopped(activity: Activity) {
        startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
        Log.d(
            TAG,
            "onActivityStopped ${activity.javaClass.simpleName} count=$startedActivityCount",
        )
        if (startedActivityCount == 0) {
            isForeground = false
            Log.d(TAG, "app entered background")
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
