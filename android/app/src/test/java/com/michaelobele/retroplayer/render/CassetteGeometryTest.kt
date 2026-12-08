package com.michaelobele.retroplayer.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CassetteGeometryTest {

    @Test
    fun supplyPackShrinksWhileTakeUpGrows() {
        val min = 10f
        val max = 30f
        assertEquals(30f, CassetteGeometry.tapePackRadius(0f, min, max, takeUp = false), 0.001f)
        assertEquals(10f, CassetteGeometry.tapePackRadius(1f, min, max, takeUp = false), 0.001f)
        assertEquals(10f, CassetteGeometry.tapePackRadius(0f, min, max, takeUp = true), 0.001f)
        assertEquals(30f, CassetteGeometry.tapePackRadius(1f, min, max, takeUp = true), 0.001f)
    }

    @Test
    fun bothPacksAlwaysHoldTheWholeTape() {
        val min = 12f
        val max = 44f
        for (step in 0..20) {
            val p = step / 20f
            val sum = CassetteGeometry.tapePackRadius(p, min, max, takeUp = false) +
                CassetteGeometry.tapePackRadius(p, min, max, takeUp = true)
            assertEquals(min + max, sum, 0.001f)
        }
    }

    @Test
    fun progressIsClamped() {
        assertEquals(10f, CassetteGeometry.tapePackRadius(-5f, 10f, 30f, takeUp = true), 0.001f)
        assertEquals(30f, CassetteGeometry.tapePackRadius(5f, 10f, 30f, takeUp = true), 0.001f)
    }

    @Test
    fun smallerPackTurnsFaster() {
        val atHalf = CassetteGeometry.reelAngleDegrees(10_000, packRadius = 20f, referenceRadius = 20f)
        val atSmall = CassetteGeometry.reelAngleDegrees(10_000, packRadius = 10f, referenceRadius = 20f)
        assertTrue(atSmall > atHalf)
    }

    @Test
    fun pausedAtZeroTurnsNothing() {
        assertEquals(0f, CassetteGeometry.reelAngleDegrees(0, 20f, 20f), 0.001f)
    }
}
