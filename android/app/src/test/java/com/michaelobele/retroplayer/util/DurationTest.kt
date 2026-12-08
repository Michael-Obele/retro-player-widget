package com.michaelobele.retroplayer.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {

    @Test
    fun formatsUnderAnHour() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:07", formatDuration(7_000))
        assertEquals("3:42", formatDuration(222_000))
    }

    @Test
    fun formatsPastAnHour() {
        assertEquals("1:01:01", formatDuration(3_661_000))
    }

    @Test
    fun clampsNegativePositions() {
        assertEquals("0:00", formatDuration(-500))
    }
}
