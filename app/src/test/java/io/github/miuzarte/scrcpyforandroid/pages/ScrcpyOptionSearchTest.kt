package io.github.miuzarte.scrcpyforandroid.pages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrcpyOptionSearchTest {
    private val entries =
        listOf(
            ScrcpyOptionSearchEntry(
                "flip_option",
                "Capture orientation",
                "--capture-orientation",
                ScrcpyOptionsSection.VideoSource,
            ),
            ScrcpyOptionSearchEntry(
                "max_fps",
                "Maximum frame rate",
                "--max-fps",
                ScrcpyOptionsSection.VideoSource,
            ),
            ScrcpyOptionSearchEntry(
                "log_level",
                "Log level",
                "--verbosity",
                ScrcpyOptionsSection.LogLevel,
            ),
        )

    @Test
    fun blankQueryReturnsNoResults() {
        assertTrue(filterScrcpyOptionSearchEntries(entries, "").isEmpty())
        assertTrue(filterScrcpyOptionSearchEntries(entries, "   ").isEmpty())
    }

    @Test
    fun queryMatchesTitleIgnoringCase() {
        assertEquals(
            listOf("flip_option"),
            filterScrcpyOptionSearchEntries(entries, "  CAPTURE ").map { it.id },
        )
    }

    @Test
    fun queryMatchesSummary() {
        assertEquals(
            listOf("max_fps"),
            filterScrcpyOptionSearchEntries(entries, "max-fps").map { it.id },
        )
    }

    @Test
    fun queryDoesNotMatchInternalId() {
        assertTrue(filterScrcpyOptionSearchEntries(entries, "flip_option").isEmpty())
    }

    @Test
    fun displaySourceIncludesDisplayOnlySectionsBeforeLogLevel() {
        val sections = scrcpyOptionsSections("display")

        assertTrue(ScrcpyOptionsSection.StartApp in sections)
        assertTrue(ScrcpyOptionsSection.NewDisplay in sections)
        assertTrue(ScrcpyOptionsSection.Crop in sections)
        assertEquals(ScrcpyOptionsSection.LogLevel, sections.last())
    }

    @Test
    fun cameraSourceSkipsDisplayOnlySections() {
        val sections = scrcpyOptionsSections("camera")

        assertTrue(ScrcpyOptionsSection.DisplayExtras !in sections)
        assertTrue(ScrcpyOptionsSection.StartApp !in sections)
        assertEquals(ScrcpyOptionsSection.LogLevel, sections.last())
    }
}
