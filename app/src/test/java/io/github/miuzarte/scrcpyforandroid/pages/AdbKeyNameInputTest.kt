package io.github.miuzarte.scrcpyforandroid.pages

import org.junit.Assert.assertEquals
import org.junit.Test

class AdbKeyNameInputTest {
    @Test
    fun whitelistCharactersArePreserved() {
        val allowed = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_.-"

        assertEquals(allowed, filterAdbKeyNameInput(allowed))
    }

    @Test
    fun whitespaceIsRemoved() {
        assertEquals("myphone2", filterAdbKeyNameInput("my phone\t2\n"))
    }

    @Test
    fun symbolsAndNonAsciiCharactersAreRemoved() {
        assertEquals("adbhost22path", filterAdbKeyNameInput("adb@host:22/path!密钥"))
    }

    @Test
    fun inputMadeOnlyOfDisallowedCharactersBecomesEmpty() {
        assertEquals("", filterAdbKeyNameInput(" @:/！密钥"))
    }
}
