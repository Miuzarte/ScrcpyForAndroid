package io.github.miuzarte.scrcpyforandroid.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugLogTest {
    @Test
    fun textSummaryDescribesLengthWithoutRawContent() {
        val summary = summarizeTextForLog("abc密钥")

        assertTrue(summary.startsWith("len=5,nonAscii=2,blank=false,hash="))
        assertFalse(summary.contains("密钥"))
    }

    @Test
    fun textSummaryHandlesNullAndBlankText() {
        assertEquals("null", summarizeTextForLog(null))
        assertTrue(summarizeTextForLog(" \t").contains("blank=true"))
    }
}
