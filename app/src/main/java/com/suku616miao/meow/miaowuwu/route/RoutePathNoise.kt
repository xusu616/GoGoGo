package com.suku616miao.meow.miaowuwu.route

import kotlin.math.ceil
import kotlin.random.Random

/** Build spatial noise once, so RoutePlayer measures speed along the actual injected path. */
class RoutePathNoise @JvmOverloads constructor(random: Random = Random.Default) {
    private val noise = RoutePositionNoise(random)

    fun apply(path: RoutePath, maximumMeters: Double): RoutePath {
        require(maximumMeters.isFinite() && maximumMeters >= 0.0) {
            "Maximum route offset must be finite and nonnegative"
        }
        if (maximumMeters == 0.0) return path

        // Space samples by at least four radii to avoid frame-by-frame zigzagging.
        val spacingMeters = maxOf(20.0, maximumMeters * 4.0)
        val points = ArrayList<RoutePoint>()
        points.add(path.points.first())
        for ((segmentIndex, segment) in path.segments.withIndex()) {
            // Even a short two-point route needs an interior point to show any noise.
            val steps = maxOf(2, ceil(segment.lengthMeters / spacingMeters).toInt())
            for (step in 1..steps) {
                val position = if (step == steps) path.points[segmentIndex + 1]
                    else segment.positionAt(segment.lengthMeters * step / steps)
                val isEndpoint = segmentIndex == path.segments.lastIndex && step == steps
                points.add(if (isEndpoint) path.points.last() else noise.offset(position, maximumMeters))
            }
        }
        // Both endpoints are fixed, including the shared start/end of a closed repeating route.
        return RoutePath(points)
    }
}
