package com.michaelobele.retroplayer.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaRulesTest {

    @Test
    fun pickPrefersThePlayingSession() {
        val spotify = SessionCandidate("com.spotify.music", isActive = true, lastActiveAt = 1)
        val youtube = SessionCandidate("com.google.android.youtube", isActive = false, lastActiveAt = 9)
        assertEquals(0, pickSessionIndex(listOf(spotify, youtube), emptySet()))
    }

    @Test
    fun pickFallsBackToMostRecentlyActive() {
        val first = SessionCandidate("a.player", isActive = false, lastActiveAt = 2)
        val second = SessionCandidate("b.player", isActive = false, lastActiveAt = 7)
        assertEquals(1, pickSessionIndex(listOf(first, second), emptySet()))
    }

    @Test
    fun pickSkipsIgnoredPackages() {
        val ignored = SessionCandidate("a.player", isActive = true, lastActiveAt = 9)
        val other = SessionCandidate("b.player", isActive = false, lastActiveAt = 1)
        assertEquals(1, pickSessionIndex(listOf(ignored, other), setOf("a.player")))
    }

    @Test
    fun pickReturnsNullWhenEverythingIsIgnored() {
        val only = SessionCandidate("a.player", isActive = true, lastActiveAt = 9)
        assertNull(pickSessionIndex(listOf(only), setOf("a.player")))
    }

    @Test
    fun pickKeepsListOrderOnATie() {
        val first = SessionCandidate("a.player", isActive = true, lastActiveAt = 5)
        val second = SessionCandidate("b.player", isActive = true, lastActiveAt = 5)
        assertEquals(0, pickSessionIndex(listOf(first, second), emptySet()))
    }

    @Test
    fun positionDriftsForwardWhilePlaying() {
        val anchor = PositionAnchor(positionMs = 10_000, updatedAtElapsedMs = 1_000, speed = 1f, isPlaying = true, durationMs = 60_000)
        assertEquals(12_500, extrapolatePosition(anchor, nowElapsedMs = 3_500))
    }

    @Test
    fun positionIsFrozenWhilePaused() {
        val anchor = PositionAnchor(positionMs = 10_000, updatedAtElapsedMs = 1_000, speed = 1f, isPlaying = false, durationMs = 60_000)
        assertEquals(10_000, extrapolatePosition(anchor, nowElapsedMs = 99_000))
    }

    @Test
    fun positionClampsToDurationAndZero() {
        val anchor = PositionAnchor(positionMs = 59_000, updatedAtElapsedMs = 0, speed = 1f, isPlaying = true, durationMs = 60_000)
        assertEquals(60_000, extrapolatePosition(anchor, nowElapsedMs = 90_000))
        assertEquals(0, extrapolatePosition(anchor.copy(positionMs = -5), nowElapsedMs = 0))
    }

    @Test
    fun positionHandlesAClockJumpBackwards() {
        val anchor = PositionAnchor(positionMs = 5_000, updatedAtElapsedMs = 10_000, speed = 1f, isPlaying = true, durationMs = 60_000)
        assertEquals(5_000, extrapolatePosition(anchor, nowElapsedMs = 9_000))
    }
}
