package com.suku616miao.meow.miaowuwu.route

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RoutePathNoiseTest {
    private val path = RoutePath(listOf(RoutePoint(36.0, 117.0), RoutePoint(36.0, 117.002)))

    @Test
    fun zeroStrengthKeepsTheOriginalPath() {
        assertSame(path, RoutePathNoise(Random(42)).apply(path, 0.0))
    }

    @Test
    fun shortTwoPointRouteIsSaltedWithoutMovingEitherEndpointOrTheSavedNodes() {
        val original = RoutePath(listOf(RoutePoint(0.0, 0.0), RoutePoint(0.0, 0.00001)))
        val salted = RoutePathNoise(Random(42)).apply(original, 5.0)

        assertEquals(3, salted.points.size)
        assertEquals(original.points.first(), salted.points.first())
        assertEquals(original.points.last(), salted.points.last())
        assertNotEquals(0.0, salted.points[1].latitude, 0.0)
        assertEquals(2, original.points.size)
    }

    @Test
    fun samplesAreWithinTheSelectedRadiusAndNewPlaybackGetsNewNoise() {
        val noise = RoutePathNoise(Random(42))
        val salted = noise.apply(path, 5.0)
        val segment = path.segments.single()
        val steps = salted.points.lastIndex
        for (step in 1 until steps) {
            val nominal = segment.positionAt(segment.lengthMeters * step / steps)
            val distance = RoutePath(listOf(nominal, salted.points[step])).totalDistanceMeters
            assertTrue(distance <= 5.000001)
        }
        assertNotEquals(salted.points, noise.apply(path, 5.0).points)
    }

    @Test
    fun everySaltedSegmentIsTraversedAtTheRequestedSpeed() {
        val salted = RoutePathNoise(Random(42)).apply(path, 50.0)
        val speed = 3.268
        val player = RoutePlayer(salted, speed)
        for (segment in salted.segments) {
            player.advance(segment.lengthMeters / speed / 2)
            assertPointEquals(segment.positionAt(segment.lengthMeters / 2), player.position)
            player.advance(segment.lengthMeters / speed / 2)
            assertPointEquals(segment.positionAt(segment.lengthMeters), player.position)
        }
        // Cover floating-point rounding of a sum of segment durations.
        player.advance(0.000001)
        assertTrue(player.isComplete)
        assertEquals(path.points.last(), player.position)
        player.advance(100.0)
        assertEquals(path.points.last(), player.position)
    }

    @Test
    fun repeatingSaltedRouteHasNoSeamJumpAndKeepsExcessDistanceAcrossMultipleLaps() {
        val salted = RoutePathNoise(Random(123)).apply(path.closed(), 50.0)
        assertEquals(salted.points.first(), salted.points.last())
        val speed = 4.0
        val lapSeconds = salted.totalDistanceMeters / speed
        val repeating = RoutePlayer(salted, speed, true)
        val reference = RoutePlayer(salted, speed)
        reference.advance(0.1)
        repeating.advance(lapSeconds - 0.1)
        val beforeSeam = repeating.position
        repeating.advance(0.2)
        assertPointEquals(reference.position, repeating.position)
        assertTrue(RoutePath(listOf(beforeSeam, repeating.position)).totalDistanceMeters <= 0.800001)
        repeating.advance(lapSeconds * 5)
        assertPointEquals(reference.position, repeating.position)
        assertFalse(repeating.isComplete)
    }

    @Test
    fun zeroElapsedTimeKeepsTheSameSaltedPositionForPauseAndResume() {
        val salted = RoutePathNoise(Random(42)).apply(path, 5.0)
        val player = RoutePlayer(salted, 3.0)
        val uninterrupted = RoutePlayer(salted, 3.0)
        player.advance(1.0)
        val paused = player.position
        repeat(20) { player.advance(0.0) }
        assertEquals(paused, player.position)
        player.advance(1.0)
        uninterrupted.advance(2.0)
        assertPointEquals(uninterrupted.position, player.position)
    }

    @Test
    fun saltedPathsAcrossDateLineAndPolesKeepValidCoordinates() {
        for (points in listOf(
            listOf(RoutePoint(89.9999, -90.0), RoutePoint(89.9999, 90.0)),
            listOf(RoutePoint(-89.9999, -90.0), RoutePoint(-89.9999, 90.0)),
            listOf(RoutePoint(0.0, 179.9999), RoutePoint(0.0, -179.9999))
        )) {
            val salted = RoutePathNoise(Random(42)).apply(RoutePath(points).closed(), 50.0)
            val player = RoutePlayer(salted, 5.0, true)
            repeat(100) { player.advance(0.1) }
            assertTrue(player.position.latitude in -90.0..90.0)
            assertTrue(player.position.longitude in -180.0..180.0)
        }
    }

    @Test
    fun rejectsInvalidStrength() {
        for (strength in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { RoutePathNoise().apply(path, strength) }
        }
    }

    private fun assertPointEquals(expected: RoutePoint, actual: RoutePoint) {
        assertEquals(expected.latitude, actual.latitude, 0.000000001)
        assertEquals(expected.longitude, actual.longitude, 0.000000001)
    }
}
