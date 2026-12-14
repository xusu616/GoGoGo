package com.suku616miao.meow.miaowuwu.route

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Samples around the nominal route position; previously offset coordinates are never retained. */
class RoutePositionNoise @JvmOverloads constructor(private val random: Random = Random.Default) {
    fun offset(position: RoutePoint, maximumMeters: Double): RoutePoint {
        require(maximumMeters.isFinite() && maximumMeters >= 0.0) {
            "Maximum route offset must be finite and nonnegative"
        }
        if (maximumMeters == 0.0) return position

        // sqrt gives an even distribution over the disk rather than concentrating at its center.
        val distanceRadians = sqrt(random.nextDouble()) * maximumMeters / EARTH_RADIUS_METERS
        val directionRadians = random.nextDouble() * 2.0 * Math.PI
        val latitude = Math.toRadians(position.latitude)
        val longitude = Math.toRadians(position.longitude)
        val sinLatitude = sin(latitude)
        val cosLatitude = cos(latitude)
        val sinLongitude = sin(longitude)
        val cosLongitude = cos(longitude)
        val east = cos(directionRadians)
        val north = sin(directionRadians)
        val along = cos(distanceRadians)
        val away = sin(distanceRadians)

        // Rotate the unit position vector toward its local east/north tangent. This also works
        // at either pole and across the date line without dividing by cos(latitude).
        val x = cosLatitude * cosLongitude * along +
            (-sinLongitude * east - sinLatitude * cosLongitude * north) * away
        val y = cosLatitude * sinLongitude * along +
            (cosLongitude * east - sinLatitude * sinLongitude * north) * away
        val z = sinLatitude * along + cosLatitude * north * away
        return RoutePoint(
            Math.toDegrees(atan2(z, sqrt(x * x + y * y))),
            Math.toDegrees(atan2(y, x))
        )
    }

    private companion object {
        const val EARTH_RADIUS_METERS = 6_371_000.0
    }
}
