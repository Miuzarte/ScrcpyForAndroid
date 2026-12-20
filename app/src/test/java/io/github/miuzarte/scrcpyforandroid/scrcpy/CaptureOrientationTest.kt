package io.github.miuzarte.scrcpyforandroid.scrcpy

import io.github.miuzarte.scrcpyforandroid.scrcpy.Shared.Orientation
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureOrientationTest {
    @Test
    fun defaultCaptureOrientationOmitsServerArgument() {
        val params = ClientOptions().toServerParams(0u).toList(preview = true)

        assertFalse(params.any { it.startsWith("capture_orientation=") })
    }

    @Test
    fun flipCaptureOrientationsAreSentToServer() {
        val flips = Orientation.entries.filter { it.isMirror() }

        for (orientation in flips) {
            val params =
                ClientOptions(captureOrientation = orientation)
                    .toServerParams(0u)
                    .toList(preview = true)
            assertTrue(
                "missing ${orientation.string}",
                "capture_orientation=${orientation.string}" in params,
            )
        }
    }

    @Test
    fun lockedCaptureOrientationUsesAtPrefix() {
        val params =
            ClientOptions(
                    captureOrientation = Orientation.FLIP_0,
                    captureOrientationLock = Shared.OrientationLock.LOCKED_VALUE,
                )
                .toServerParams(0u)
                .toList(preview = true)

        assertTrue("capture_orientation=@flip0" in params)
    }
}
