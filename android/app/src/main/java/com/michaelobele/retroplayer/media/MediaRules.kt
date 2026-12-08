package com.michaelobele.retroplayer.media

/**
 * Pure rules of the media layer. No Android types here, so they are unit tested on the JVM.
 */

/** One active session reduced to what the pick rule needs. */
data class SessionCandidate(
    val packageName: String,
    val isActive: Boolean,
    val lastActiveAt: Long,
)

/**
 * Playing or buffering wins, then the most recently active session, then the first listed.
 * Returns the index into [candidates] so the caller keeps its own controller objects.
 */
fun pickSessionIndex(candidates: List<SessionCandidate>, ignored: Set<String>): Int? {
    var best: Int? = null
    candidates.forEachIndexed { index, candidate ->
        if (candidate.packageName in ignored) return@forEachIndexed
        val current = best
        if (current == null) {
            best = index
            return@forEachIndexed
        }
        val a = candidates[current]
        val better = candidate.isActive && !a.isActive ||
            (candidate.isActive == a.isActive && candidate.lastActiveAt > a.lastActiveAt)
        if (better) best = index
    }
    return best
}

/** The bits of a playback state needed to extrapolate a position. */
data class PositionAnchor(
    val positionMs: Long,
    val updatedAtElapsedMs: Long,
    val speed: Float,
    val isPlaying: Boolean,
    val durationMs: Long,
)

/** Clamp a stale position forward by elapsed time while playing. */
fun extrapolatePosition(anchor: PositionAnchor?, nowElapsedMs: Long): Long {
    if (anchor == null) return 0L
    val drift = if (anchor.isPlaying) {
        ((nowElapsedMs - anchor.updatedAtElapsedMs).coerceAtLeast(0L) * anchor.speed).toLong()
    } else {
        0L
    }
    val ceiling = if (anchor.durationMs > 0) anchor.durationMs else Long.MAX_VALUE
    return (anchor.positionMs + drift).coerceIn(0L, ceiling)
}
