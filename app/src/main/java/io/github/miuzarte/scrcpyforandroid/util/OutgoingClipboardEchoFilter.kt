package io.github.miuzarte.scrcpyforandroid.util

/**
 * 识别远端回传的、由本机刚写入的剪贴板内容
 *
 * 远端在应用剪贴板后可能异步回传同一段文本, 不应再覆盖本机剪贴板
 */
internal class OutgoingClipboardEchoFilter(
    private val ttlMs: Long = 10_000L,
    private val maxEntries: Int = 32,
) {
    private val sentAt = LinkedHashMap<String, Long>()

    fun clear() {
        sentAt.clear()
    }

    fun note(text: String, nowMs: Long) {
        sentAt.remove(text)
        sentAt[text] = nowMs
        while (sentAt.size > maxEntries) {
            val iterator = sentAt.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    fun shouldIgnore(text: String, nowMs: Long): Boolean {
        val timestamp = sentAt[text] ?: return false
        if (nowMs - timestamp > ttlMs) {
            sentAt.remove(text)
            return false
        }
        return true
    }
}
