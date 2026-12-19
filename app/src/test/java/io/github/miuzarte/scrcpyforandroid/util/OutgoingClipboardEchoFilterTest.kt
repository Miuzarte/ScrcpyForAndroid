package io.github.miuzarte.scrcpyforandroid.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutgoingClipboardEchoFilterTest {
    @Test
    fun recentOutgoingTextIsIgnoredAsEcho() {
        val filter = OutgoingClipboardEchoFilter()
        filter.note("typed text", nowMs = 100L)

        assertTrue(filter.shouldIgnore("typed text", nowMs = 200L))
        assertTrue(filter.shouldIgnore("typed text", nowMs = 500L))
        assertFalse(filter.shouldIgnore("remote copy", nowMs = 500L))
    }

    @Test
    fun defaultWindowCoversDelayedSystemClipboardSync() {
        val filter = OutgoingClipboardEchoFilter()
        filter.note("typed text", nowMs = 100L)

        assertTrue(filter.shouldIgnore("typed text", nowMs = 9_000L))
        assertFalse(filter.shouldIgnore("typed text", nowMs = 10_101L))
    }

    @Test
    fun echoesExpireAfterTtl() {
        val filter = OutgoingClipboardEchoFilter(ttlMs = 3_000L)
        filter.note("text", nowMs = 100L)

        assertFalse(filter.shouldIgnore("text", nowMs = 3_101L))
        assertFalse(filter.shouldIgnore("text", nowMs = 3_102L))
    }

    @Test
    fun repeatedOutgoingWriteRefreshesTimestamp() {
        val filter = OutgoingClipboardEchoFilter(ttlMs = 3_000L)
        filter.note("text", nowMs = 100L)
        filter.note("text", nowMs = 2_000L)

        assertTrue(filter.shouldIgnore("text", nowMs = 4_500L))
        assertFalse(filter.shouldIgnore("text", nowMs = 5_001L))
    }

    @Test
    fun oldestEntriesAreEvictedBeyondLimit() {
        val filter = OutgoingClipboardEchoFilter(maxEntries = 2)
        filter.note("a", nowMs = 1L)
        filter.note("b", nowMs = 2L)
        filter.note("c", nowMs = 3L)

        assertFalse(filter.shouldIgnore("a", nowMs = 4L))
        assertTrue(filter.shouldIgnore("b", nowMs = 4L))
        assertTrue(filter.shouldIgnore("c", nowMs = 4L))
    }
}
