package io.github.miuzarte.scrcpyforandroid.services

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import io.github.miuzarte.scrcpyforandroid.util.IME_LOG_TAG

object LocalInputService {
    fun showSoftKeyboard(view: View) {
        view.requestFocus()
        val inputManager =
            view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                ?: return
        val shown = inputManager.showSoftInput(view, 0)
        Log.d(IME_LOG_TAG, "showSoftKeyboard: shown=$shown focused=${view.isFocused}")
    }

    fun getClipboardText(context: Context): String? {
        val clipboard =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        if (!clipboard.hasPrimaryClip()) {
            return null
        }
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) {
            return null
        }
        val description = clipboard.primaryClipDescription
        if (
            description != null &&
                !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) &&
                !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) &&
                !description.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST)
        ) {
            return null
        }
        return clip.getItemAt(0).coerceToText(context)?.toString()
    }

    fun setClipboardText(context: Context, text: String) {
        val clipboard =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("scrcpy", text))
    }

    fun clearClipboardText(context: Context) {
        val clipboard =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("scrcpy", ""))
        }
    }
}
