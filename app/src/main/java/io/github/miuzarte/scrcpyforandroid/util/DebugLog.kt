package io.github.miuzarte.scrcpyforandroid.util

internal const val CLIPBOARD_LOG_TAG = "ScrcpyClipboard"
internal const val IME_LOG_TAG = "ScrcpyIme"

internal fun summarizeTextForLog(text: CharSequence?): String {
    if (text == null) return "null"
    var nonAscii = 0
    for (char in text) {
        if (char.code > 0x7F) nonAscii++
    }
    val content = text.toString()
    return "len=${content.length},nonAscii=$nonAscii,blank=${content.isBlank()}," +
            "hash=${Integer.toHexString(content.hashCode())}"
}
