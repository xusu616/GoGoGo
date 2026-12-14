package com.suku616miao.meow.miaowuwu.route

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePositionNoiseTest {
    @Test
    fun zeroStrengthKeepsTheExactPosition() {
        val position = RoutePoint(36.667662, 117.027707)
        val noise = RoutePositionNoise(Random(42))

        assertSame(position, noise.offset(position, 0.0))
    }

    @Test
    fun offsetsStayWithinTheSelectedRadiusIncludingPolesAndDateLine() {
        val centers = listOf(
            RoutePoint(0.0, 0.0),
            RoutePoint(36.667662, 117.027707),
            RoutePoint(89.999999, 179.999999),
            RoutePoint(-89.999999, -179.999999),
            RoutePoint(90.0, 180.0),
            RoutePoint(-90.0, -180.0),
            RoutePoint(0.0, 180.0),
            RoutePoint(0.0, -180.0)
        )
        val noise = RoutePositionNoise(Random(42))

        for (center in centers) {
            repeat(100) {
                val offset = noise.offset(center, 50.0)
                assertTrue(offset.latitude.isFinite() && offset.latitude in -90.0..90.0)
                assertTrue(offset.longitude.isFinite() && offset.longitude in -180.0..180.0)
                assertTrue("Offset exceeded the selected radius at $center", distance(center, offset) <= 50.000001)
            }
        }
    }

    @Test
    fun selectedStrengthScalesDistanceForTheSameRandomSamples() {
        val center = RoutePoint(60.0, 179.999999)
        val weakNoise = RoutePositionNoise(Random(123))
        val strongNoise = RoutePositionNoise(Random(123))

        repeat(20) {
            val weak = weakNoise.offset(center, 5.0)
            val strong = strongNoise.offset(center, 25.0)
            assertEquals(distance(center, weak) * 5.0, distance(center, strong), 0.000001)
        }
    }

    @Test
    fun repeatedSamplesStayCenteredOnTheRouteAndVary() {
        val center = RoutePoint(36.667662, 117.027707)
        val noise = RoutePositionNoise(Random(42))
        val samples = List(1_000) { noise.offset(center, 5.0) }

        assertTrue(samples.distinct().size > 1)
        assertTrue(samples.all { distance(center, it) <= 5.000001 })
    }

    @Test
    fun rejectsInvalidStrength() {
        val noise = RoutePositionNoise(Random(42))
        val position = RoutePoint(0.0, 0.0)

        for (strength in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { noise.offset(position, strength) }
        }
    }

    private fun distance(start: RoutePoint, end: RoutePoint): Double {
        val latitudeDifference = Math.toRadians(end.latitude - start.latitude)
        val longitudeDifference = Math.toRadians(end.longitude - start.longitude)
        val latitudeSine = sin(latitudeDifference / 2.0)
        val longitudeSine = sin(longitudeDifference / 2.0)
        val haversine = latitudeSine * latitudeSine +
            cos(Math.toRadians(start.latitude)) * cos(Math.toRadians(end.latitude)) *
            longitudeSine * longitudeSine
        return 2.0 * 6_371_000.0 * atan2(sqrt(haversine), sqrt(1.0 - haversine))
    }
}
