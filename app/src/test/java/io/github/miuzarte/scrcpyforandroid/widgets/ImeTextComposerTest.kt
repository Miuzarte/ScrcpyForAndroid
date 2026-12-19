package io.github.miuzarte.scrcpyforandroid.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImeTextComposerTest {
    @Test
    fun finishComposingTextCommitsLatestPendingTextOnce() {
        val composer = ImeTextComposer()
        composer.setComposingText("你")
        composer.setComposingText("你好")

        assertEquals(2, composer.pendingLength)
        assertEquals("你好", composer.finishComposingText())
        assertNull(composer.finishComposingText())
        assertEquals(0, composer.pendingLength)
    }

    @Test
    fun commitTextReplacesPendingCompositionAndClearsIt() {
        val composer = ImeTextComposer()
        composer.setComposingText("ni")

        assertEquals("你", composer.commitText("你"))
        assertNull(composer.finishComposingText())
        assertEquals(0, composer.pendingLength)
    }

    @Test
    fun emptyCommitClearsPendingCompositionWithoutOutput() {
        val composer = ImeTextComposer()
        composer.setComposingText("ni")

        assertNull(composer.commitText(""))
        assertEquals(0, composer.pendingLength)
    }

    @Test
    fun commitWithoutCompositionReturnsText() {
        val composer = ImeTextComposer()

        assertEquals("hello", composer.commitText("hello"))
        assertEquals(0, composer.pendingLength)
    }

    @Test
    fun finishWithoutCompositionProducesNoOutput() {
        val composer = ImeTextComposer()

        assertNull(composer.finishComposingText())
    }
}
