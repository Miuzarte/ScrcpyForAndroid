package io.github.miuzarte.scrcpyforandroid.password

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

object BiometricGate {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private val allowedAuthenticators: Int
        get() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ALLOWED_AUTHENTICATORS
            } else {
                BiometricManager.Authenticators.BIOMETRIC_STRONG
            }

    private val sessionIds = AtomicLong(0L)

    fun canAuthenticate(): Boolean {
        return BiometricManager.from(AppRuntime.context).canAuthenticate(allowedAuthenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun isDeviceSecure(): Boolean {
        val manager =
            AppRuntime.context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return manager.isDeviceSecure
    }

    suspend fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
    ): Boolean = suspendCancellableCoroutine { continuation ->
        val sessionId = sessionIds.incrementAndGet()
        var resumed = false
        lateinit var prompt: BiometricPrompt
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                prompt.cancelAuthentication()
                if (!resumed && continuation.isActive) {
                    resumed = true
                    continuation.resume(false)
                }
            }
        }
        activity.lifecycle.addObserver(observer)

        fun finish(result: Boolean) {
            if (resumed || !continuation.isActive) return
            if (sessionId != sessionIds.get()) return
            resumed = true
            activity.runOnMain { activity.lifecycle.removeObserver(observer) }
            continuation.resume(result)
        }

        prompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult
                    ) {
                        finish(true)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        finish(false)
                    }

                    override fun onAuthenticationFailed() = Unit
                },
            )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setAllowedAuthenticators(allowedAuthenticators)
                .setTitle(title)
                .setSubtitle(subtitle)
                .apply {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        setNegativeButtonText(activity.getString(R.string.button_cancel))
                    }
                }
                .build()
        )

        continuation.invokeOnCancellation {
            activity.runOnMain {
                activity.lifecycle.removeObserver(observer)
                prompt.cancelAuthentication()
            }
        }
    }

    private inline fun FragmentActivity.runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            runOnUiThread { block() }
        }
    }
}
