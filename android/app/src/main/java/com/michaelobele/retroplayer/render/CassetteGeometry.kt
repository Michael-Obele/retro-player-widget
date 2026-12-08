package com.michaelobele.retroplayer.render

/** Pure reel math, kept out of the renderer so it runs in JVM tests. */
object CassetteGeometry {

    /** Tape wound on one hub: the supply pack shrinks while the take-up pack grows. */
    fun tapePackRadius(progress: Float, minRadius: Float, maxRadius: Float, takeUp: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        val low = minOf(minRadius, maxRadius)
        val high = maxOf(minRadius, maxRadius)
        return if (takeUp) low + (high - low) * p else high - (high - low) * p
    }

    /**
     * Degrees turned after [positionMs] of tape travel. Angular speed rises as the pack
     * shrinks because the tape's linear speed is constant, hence the radius ratio.
     */
    fun reelAngleDegrees(positionMs: Long, packRadius: Float, referenceRadius: Float): Float {
        if (packRadius <= 0f) return 0f
        val seconds = positionMs.coerceAtLeast(0L) / 1000f
        return seconds * DEGREES_PER_SECOND * (referenceRadius / packRadius)
    }

    const val DEGREES_PER_SECOND = 90f
}
