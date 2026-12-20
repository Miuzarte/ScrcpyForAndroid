package io.github.miuzarte.scrcpyforandroid.widgets

import android.content.Context
import android.text.InputType
import android.util.AttributeSet
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import io.github.miuzarte.scrcpyforandroid.util.IME_LOG_TAG
import io.github.miuzarte.scrcpyforandroid.util.summarizeTextForLog

internal class ImeTextComposer {
    var pendingText: String = ""
        private set

    val pendingLength: Int
        get() = pendingText.length

    fun setComposingText(text: CharSequence) {
        pendingText = text.toString()
    }

    fun commitText(text: CharSequence): String? {
        pendingText = ""
        return text.toString().takeIf { it.isNotEmpty() }
    }

    fun finishComposingText(): String? {
        val pending = pendingText
        pendingText = ""
        return pending.takeIf { it.isNotEmpty() }
    }
}

class ScrcpyInputSurfaceView
@JvmOverloads
constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : SurfaceView(context, attrs, defStyleAttr) {
    interface InputCallbacks {
        fun handleKeyEvent(event: KeyEvent): Boolean

        fun handleCommitText(text: CharSequence): Boolean

        fun handleDeleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean
    }

    var inputCallbacks: InputCallbacks? = null

    // Gamepad (SOURCE_GAMEPAD) key / generic-motion forwarding. Return true to consume.
    var onGamepadKeyEvent: ((KeyEvent) -> Boolean)? = null
    var onGamepadMotionEvent: ((MotionEvent) -> Boolean)? = null

    private var commitTextEnabled = false
    private var gamepadCaptureEnabled = false

    fun setCommitTextEnabled(enabled: Boolean) {
        commitTextEnabled = enabled
        updateFocusability()
        val focused =
            when {
                enabled -> requestFocus()
                !gamepadCaptureEnabled -> {
                    clearFocus()
                    false
                }

                else -> false
            }
        val inputMethodManager =
            context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (enabled) {
            // 手柄捕获可能已提前聚焦 View, 此时必须重启输入才会重新创建 InputConnection
            inputMethodManager?.restartInput(this)
        }
        Log.d(
            IME_LOG_TAG,
            "setCommitTextEnabled enabled=$enabled focused=$focused " +
                "gamepadCaptureEnabled=$gamepadCaptureEnabled " +
                "restartInput=${enabled && inputMethodManager != null}",
        )
    }

    /**
     * Enable/disable gamepad event capture, requesting focus so SOURCE_GAMEPAD events reach this
     * view.
     */
    fun setGamepadCaptureEnabled(enabled: Boolean) {
        gamepadCaptureEnabled = enabled
        updateFocusability()
        if (enabled) requestFocus() else if (!commitTextEnabled) clearFocus()
    }

    private fun updateFocusability() {
        isFocusable = commitTextEnabled || gamepadCaptureEnabled
        isFocusableInTouchMode = commitTextEnabled || gamepadCaptureEnabled
    }

    override fun onCheckIsTextEditor(): Boolean {
        return commitTextEnabled || super.onCheckIsTextEditor()
    }

    /**
     * Whether the event came from a game controller. We key off the INPUT DEVICE's capabilities
     * rather than the event source, because Android emits gamepad d-pad/axes/key events with
     * varying sources (SOURCE_GAMEPAD, SOURCE_JOYSTICK, or KEYCODE_DPAD_* as plain key events).
     */
    private fun isGameController(deviceId: Int): Boolean {
        val device = InputDevice.getDevice(deviceId) ?: return false
        // SOURCE_* 是"类别位 + 类型位"的复合常量 (KEYBOARD 0x101 / DPAD 0x201 / GAMEPAD 0x401
        // 共用低位 0x01), 所以只能整体比较; 用 `and != 0` 会把键盘/方向键类设备也判成手柄
        return device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
            device.supportsSource(InputDevice.SOURCE_JOYSTICK)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (isGameController(event.deviceId)) {
            // Consume all controller motion events (sticks/triggers/d-pad) so they
            // never fall through to the normal keyboard/mouse motion path.
            onGamepadMotionEvent?.invoke(event)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (isGameController(event.deviceId)) {
            // Consume all controller key events (including DPAD and any unmapped
            // buttons) so they are forwarded as gamepad input instead of being
            // injected as keyboard keys.
            onGamepadKeyEvent?.invoke(event)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (isGameController(event.deviceId)) {
            onGamepadKeyEvent?.invoke(event)
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent): Boolean {
        if (isGameController(event.deviceId)) {
            onGamepadKeyEvent?.invoke(event)
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) return super.onKeyPreIme(keyCode, event)
        if (inputCallbacks?.handleKeyEvent(event) == true) return true
        return super.onKeyPreIme(keyCode, event)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        if (!commitTextEnabled) {
            Log.d(IME_LOG_TAG, "onCreateInputConnection: text input disabled")
            return super.onCreateInputConnection(outAttrs)
        }

        outAttrs.inputType = InputType.TYPE_CLASS_TEXT
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        Log.d(
            IME_LOG_TAG,
            "onCreateInputConnection: returning custom connection " +
                "inputType=${outAttrs.inputType} imeOptions=${outAttrs.imeOptions}",
        )
        val composer = ImeTextComposer()
        return object : BaseInputConnection(this, false) {
            override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                val pendingBefore = composer.pendingLength
                val committed = composer.commitText(text)
                Log.d(
                    IME_LOG_TAG,
                    "commitText: ${summarizeTextForLog(text)} pendingBefore=$pendingBefore " +
                        "commit=${summarizeTextForLog(committed)}",
                )
                if (committed == null) return true
                val handled = inputCallbacks?.handleCommitText(committed) == true
                Log.d(IME_LOG_TAG, "commitText callback handled=$handled")
                if (handled) return true
                return super.commitText(text, newCursorPosition)
            }

            override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean {
                composer.setComposingText(text)
                Log.d(
                    IME_LOG_TAG,
                    "setComposingText: ${summarizeTextForLog(text)} newCursorPosition=$newCursorPosition",
                )
                return true
            }

            override fun finishComposingText(): Boolean {
                val pending = composer.finishComposingText()
                Log.d(
                    IME_LOG_TAG,
                    "finishComposingText: pending=${summarizeTextForLog(pending)}",
                )
                if (pending != null) {
                    val handled = inputCallbacks?.handleCommitText(pending) == true
                    Log.d(IME_LOG_TAG, "finishComposingText callback handled=$handled")
                }
                return true
            }

            override fun setComposingRegion(start: Int, end: Int): Boolean {
                Log.d(IME_LOG_TAG, "setComposingRegion: start=$start end=$end")
                return true
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                Log.d(
                    IME_LOG_TAG,
                    "deleteSurroundingText: beforeLength=$beforeLength afterLength=$afterLength " +
                        "pending=${composer.pendingLength}",
                )
                if (inputCallbacks?.handleDeleteSurroundingText(beforeLength, afterLength) == true)
                    return true
                return super.deleteSurroundingText(beforeLength, afterLength)
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                Log.d(
                    IME_LOG_TAG,
                    "sendKeyEvent: action=${event.action} keyCode=${event.keyCode} " +
                        "repeat=${event.repeatCount}",
                )
                if (isGameController(event.deviceId)) {
                    onGamepadKeyEvent?.invoke(event)
                    return true
                }
                if (event.keyCode == KeyEvent.KEYCODE_BACK) return super.sendKeyEvent(event)
                if (inputCallbacks?.handleKeyEvent(event) == true) return true
                return super.sendKeyEvent(event)
            }
        }
    }
}
