package io.github.gccammelli.meowstache

import io.github.gccammelli.meowstache.ui.axis
import kotlin.test.Test
import kotlin.test.assertTrue

class ChartAxisTest {
    // Chart feeds the band's bounds into axis(); a band outside the readings must widen the axis to contain both.
    @Test fun axisSpansBandBoundsOutsideTheReadings() {
        val readings = listOf(9.0, 9.2, 9.4)
        val (lo, hi, _) = axis(readings + listOf(4.0, 14.0), fromZero = false, tight = true)
        assertTrue(lo <= 4.0 && hi >= 14.0, "axis $lo..$hi must contain the band 4..14")
        val (loNoBand, hiNoBand, _) = axis(readings, fromZero = false, tight = true)
        assertTrue(lo < loNoBand && hi > hiNoBand, "band must widen the axis")
    }
}
