package io.github.miuzarte.scrcpyforandroid.pages

import android.util.Log
import android.view.KeyEvent
import io.github.miuzarte.scrcpyforandroid.scrcpy.ClientOptions
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.util.IME_LOG_TAG
import io.github.miuzarte.scrcpyforandroid.util.summarizeTextForLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun submitImeText(
    scrcpy: Scrcpy,
    text: String,
    keyInjectMode: ClientOptions.KeyInjectMode = ClientOptions.KeyInjectMode.MIXED,
    onFailure: suspend (error: Throwable, useClipboardPaste: Boolean) -> Unit,
) {
    if (text.isEmpty() || keyInjectMode == ClientOptions.KeyInjectMode.RAW) {
        Log.d(
            IME_LOG_TAG,
            "submitImeText skipped: reason=${if (text.isEmpty()) "empty" else "raw-mode"} " +
                "mode=$keyInjectMode",
        )
        return
    }
    val useClipboardPaste = text.any { it.code > 0x7F }
    val route = if (useClipboardPaste) "clipboard-paste" else "injectText"
    Log.d(
        IME_LOG_TAG,
        "submitImeText start: mode=$keyInjectMode route=$route ${summarizeTextForLog(text)}",
    )
    runCatching {
        withContext(Dispatchers.IO) {
            if (useClipboardPaste) {
                Log.d(IME_LOG_TAG, "submitImeText requesting remote clipboard paste")
                scrcpy.setClipboard(text, paste = true)
                Log.d(IME_LOG_TAG, "submitImeText remote clipboard paste request returned")
            } else {
                Log.d(IME_LOG_TAG, "submitImeText requesting injectText")
                scrcpy.injectText(text)
                Log.d(IME_LOG_TAG, "submitImeText injectText request returned")
            }
        }
    }
        .onFailure { error ->
            Log.w(IME_LOG_TAG, "submitImeText failed: mode=$keyInjectMode route=$route", error)
            onFailure(error, useClipboardPaste)
        }
}

internal suspend fun submitImeKeyEvent(
    scrcpy: Scrcpy,
    event: KeyEvent,
    keyInjectMode: ClientOptions.KeyInjectMode,
    forwardKeyRepeat: Boolean,
): Boolean {
    if (keyInjectMode == ClientOptions.KeyInjectMode.PREFER_TEXT) {
        Log.d(
            IME_LOG_TAG,
            "submitImeKeyEvent skipped: reason=prefer-text mode=$keyInjectMode " +
                "action=${event.action} keyCode=${event.keyCode}",
        )
        return false
    }
    if (!forwardKeyRepeat && event.repeatCount > 0) {
        Log.d(
            IME_LOG_TAG,
            "submitImeKeyEvent skipped: reason=repeat mode=$keyInjectMode " +
                "action=${event.action} keyCode=${event.keyCode} repeat=${event.repeatCount}",
        )
        return true
    }
    Log.d(
        IME_LOG_TAG,
        "submitImeKeyEvent start: mode=$keyInjectMode action=${event.action} " +
            "keyCode=${event.keyCode} repeat=${event.repeatCount} metaState=${event.metaState}",
    )
    withContext(Dispatchers.IO) {
        scrcpy.injectKeycode(
            action = event.action,
            keycode = event.keyCode,
            repeat = if (forwardKeyRepeat) event.repeatCount else 0,
            metaState = event.metaState,
        )
    }
    Log.d(IME_LOG_TAG, "submitImeKeyEvent returned: keyCode=${event.keyCode}")
    return true
}

internal suspend fun submitImeDeleteSurroundingText(
    scrcpy: Scrcpy,
    beforeLength: Int,
    afterLength: Int,
) {
    Log.d(
        IME_LOG_TAG,
        "submitImeDeleteSurroundingText start: beforeLength=$beforeLength afterLength=$afterLength",
    )
    withContext(Dispatchers.IO) {
        repeat(beforeLength.coerceAtLeast(0)) {
            scrcpy.injectKeycode(0, KeyEvent.KEYCODE_DEL)
            scrcpy.injectKeycode(1, KeyEvent.KEYCODE_DEL)
        }
        repeat(afterLength.coerceAtLeast(0)) {
            scrcpy.injectKeycode(0, KeyEvent.KEYCODE_FORWARD_DEL)
            scrcpy.injectKeycode(1, KeyEvent.KEYCODE_FORWARD_DEL)
        }
    }
    Log.d(IME_LOG_TAG, "submitImeDeleteSurroundingText returned")
}
