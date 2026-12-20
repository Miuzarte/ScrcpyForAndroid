package io.github.miuzarte.scrcpyforandroid.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemGestureExclusionTest {
    @Test
    fun manualWidthAcceptsValuesAboveSliderRange() {
        assertEquals(48, parseGestureExclusionWidthDp("48"))
        assertEquals(65, parseGestureExclusionWidthDp("65"))
        assertEquals(1000, parseGestureExclusionWidthDp("1000"))
        assertEquals(7, parseGestureExclusionWidthDp("0007"))
    }

    @Test
    fun manualWidthClampsAtIntLimit() {
        assertEquals(Int.MAX_VALUE, parseGestureExclusionWidthDp("999999999999999999999999"))
    }

    @Test
    fun manualWidthRejectsEmptyOrNonNumericInput() {
        assertNull(parseGestureExclusionWidthDp(""))
        assertNull(parseGestureExclusionWidthDp("-1"))
        assertNull(parseGestureExclusionWidthDp("1.5"))
        assertNull(parseGestureExclusionWidthDp("abc"))
    }

    @Test
    fun defaultSettingsExcludeBottomThreeQuartersOfBothEdges() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1080,
                height = 2400,
                density = 2f,
                widthDp = 48,
                leftStartPercent = 0,
                leftEndPercent = 75,
                rightStartPercent = 0,
                rightEndPercent = 75,
            )

        assertEquals(
            listOf(
                GestureExclusionBounds(left = 0, top = 600, right = 96, bottom = 2400),
                GestureExclusionBounds(left = 984, top = 600, right = 1080, bottom = 2400),
            ),
            bounds,
        )
    }

    @Test
    fun zeroWidthDisablesExclusion() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1080,
                height = 2400,
                density = 2f,
                widthDp = 0,
                leftStartPercent = 0,
                leftEndPercent = 100,
                rightStartPercent = 0,
                rightEndPercent = 100,
            )

        assertTrue(bounds.isEmpty())
    }

    @Test
    fun equalEndpointsDisableOnlyThatSide() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1080,
                height = 2400,
                density = 2f,
                widthDp = 48,
                leftStartPercent = 0,
                leftEndPercent = 75,
                rightStartPercent = 40,
                rightEndPercent = 40,
            )

        assertEquals(
            listOf(GestureExclusionBounds(left = 0, top = 600, right = 96, bottom = 2400)),
            bounds,
        )
    }

    @Test
    fun bothSidesCanUseDifferentRanges() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1000,
                height = 2000,
                density = 2f,
                widthDp = 20,
                leftStartPercent = 10,
                leftEndPercent = 50,
                rightStartPercent = 60,
                rightEndPercent = 90,
            )

        assertEquals(
            listOf(
                GestureExclusionBounds(left = 0, top = 1000, right = 40, bottom = 1800),
                GestureExclusionBounds(left = 960, top = 200, right = 1000, bottom = 800),
            ),
            bounds,
        )
    }

    @Test
    fun widthIsClampedToHalfTheWindow() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 100,
                height = 200,
                density = 1f,
                widthDp = 80,
                leftStartPercent = 0,
                leftEndPercent = 100,
                rightStartPercent = 0,
                rightEndPercent = 100,
            )

        assertEquals(
            listOf(
                GestureExclusionBounds(left = 0, top = 0, right = 50, bottom = 200),
                GestureExclusionBounds(left = 50, top = 0, right = 100, bottom = 200),
            ),
            bounds,
        )
    }

    @Test
    fun manualWidthAboveSliderRangeIsHonored() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1080,
                height = 2400,
                density = 2f,
                widthDp = 100,
                leftStartPercent = 0,
                leftEndPercent = 75,
                rightStartPercent = 0,
                rightEndPercent = 75,
            )

        assertEquals(200, bounds.first().right - bounds.first().left)
        assertEquals(200, bounds.last().right - bounds.last().left)
    }

    @Test
    fun boundsRoundToNearestPixel() {
        val bounds =
            calculateGestureExclusionBounds(
                width = 1000,
                height = 2001,
                density = 2f,
                widthDp = 20,
                leftStartPercent = 10,
                leftEndPercent = 90,
                rightStartPercent = 10,
                rightEndPercent = 90,
            )

        assertEquals(
            listOf(
                GestureExclusionBounds(left = 0, top = 200, right = 40, bottom = 1801),
                GestureExclusionBounds(left = 960, top = 200, right = 1000, bottom = 1801),
            ),
            bounds,
        )
    }

    @Test
    fun emptyWindowHasNoBounds() {
        assertTrue(
            calculateGestureExclusionBounds(
                    width = 0,
                    height = 2400,
                    density = 2f,
                    widthDp = 48,
                    leftStartPercent = 0,
                    leftEndPercent = 100,
                    rightStartPercent = 0,
                    rightEndPercent = 100,
                )
                .isEmpty()
        )
        assertTrue(
            calculateGestureExclusionBounds(
                    width = 1080,
                    height = 0,
                    density = 2f,
                    widthDp = 48,
                    leftStartPercent = 0,
                    leftEndPercent = 100,
                    rightStartPercent = 0,
                    rightEndPercent = 100,
                )
                .isEmpty()
        )
    }
}
