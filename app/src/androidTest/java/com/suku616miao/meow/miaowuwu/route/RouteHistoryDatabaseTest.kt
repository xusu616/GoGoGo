package com.suku616miao.meow.miaowuwu.route

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RouteHistoryDatabaseTest {
    private val points = listOf(RoutePoint(36.0, 117.0), RoutePoint(36.001, 117.002), RoutePoint(36.003, 117.004))

    @Test
    fun playbackHistoryRestoresAllVerticesSpeedAndRepeatWithoutRequiringANamedSave() {
        withDatabase { history ->
            history.record(points, 1000.0 / 306, true, null, 1000L)

            val entry = history.entries().single()
            assertEquals(points, entry.points)
            assertEquals(1000.0 / 306, entry.speedMetersPerSecond, 0.0)
            assertTrue(entry.repeat)
            assertNull(entry.name)
            assertEquals(1000L, entry.playedAtMillis)
        }
    }

    @Test
    fun replayMovesRouteToTheTopUpdatesOptionsAndPreservesARenamedHistoryEntry() {
        withDatabase { history ->
            history.record(points, 1.2, false, null, 1000L)
            val originalId = history.entries().single().id
            history.rename(originalId, "晚间散步")
            history.record(points.reversed(), 2.0, false, "返程", 2000L)
            history.record(points, 3.2, true, null, 3000L)

            val entries = history.entries()
            assertEquals(2, entries.size)
            assertEquals(originalId, entries.first().id)
            assertEquals("晚间散步", entries.first().name)
            assertEquals(3.2, entries.first().speedMetersPerSecond, 0.0)
            assertTrue(entries.first().repeat)
            assertEquals(3000L, entries.first().playedAtMillis)
            assertEquals("返程", entries.last().name)
        }
    }

    @Test
    fun savedHistoryOptionsAreReadOnTheNextLoadWithoutChangingTheRecordedRoute() {
        withDatabase { history ->
            history.record(points, 1.2, true, "散步", 1000L)
            val original = history.entries().single()
            history.record(points.reversed(), 2.0, false, "返程", 2000L)
            val newSpeed = 1000.0 / 306

            assertTrue(history.updatePlaybackOptions(original.id, original.speedMetersPerSecond, false))
            assertFalse(history.entries().last().repeat)
            assertTrue(history.updatePlaybackOptions(original.id, newSpeed, false))
            assertFalse(history.updatePlaybackOptions(original.id, newSpeed, false))
            assertFalse(history.updatePlaybackOptions(-1, 3.0, true))

            val loaded = history.entries()
            assertEquals("返程", loaded.first().name)
            assertEquals(2.0, loaded.first().speedMetersPerSecond, 0.0)
            assertEquals(original.copy(speedMetersPerSecond = newSpeed, repeat = false), loaded.last())
        }
    }

    @Test
    fun updatingNamedRouteOptionsPersistsRepeatAndSupportsOlderRoutes() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val testName = "saved_route_speed_${UUID.randomUUID()}"
        val preferences = base.getSharedPreferences(testName, Context.MODE_PRIVATE)
        val context = object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
        }
        try {
            assertTrue(preferences.edit().putString("route:散步", "[]")
                .putString("route_options:散步", """{"speed":"1.2","repeat":true}""")
                .putString("route:旧路线", "[]").commit())
            val newSpeed = 1000.0 / 306
            assertTrue(SavedRouteOptions.updatePlaybackOptions(context, "散步", newSpeed, true))
            assertTrue(SavedRouteOptions.updatePlaybackOptions(context, "散步", newSpeed, false))
            assertFalse(SavedRouteOptions.updatePlaybackOptions(context, "散步", newSpeed, false))
            val loaded = SavedRouteOptions.read(preferences, "散步")
            assertEquals(newSpeed, loaded.getString("speed").toDouble(), 0.0)
            assertFalse(loaded.getBoolean("repeat"))
            assertTrue(SavedRouteOptions.updatePlaybackOptions(context, "旧路线", 1.2, true))
            assertTrue(SavedRouteOptions.read(preferences, "旧路线").getBoolean("repeat"))
            assertFalse(SavedRouteOptions.updatePlaybackOptions(context, "已删除", 2.0, true))
            assertTrue(preferences.edit().commit())
        } finally {
            base.deleteSharedPreferences(testName)
        }
    }

    @Test
    fun deleteExpirationAndClearAffectOnlyTheSelectedHistoryRecords() {
        withDatabase { history ->
            history.record(points, 1.2, false, "旧路线", 1000L)
            history.record(points.reversed(), 2.0, true, "新路线", 2000L)
            history.deleteBefore(1500L)
            assertEquals("新路线", history.entries().single().name)
            history.delete(history.entries().single().id)
            assertTrue(history.entries().isEmpty())
            history.record(points, 1.2, false, null, 3000L)
            history.clear()
            assertTrue(history.entries().isEmpty())
        }
    }

    private fun withDatabase(test: (RouteHistoryDatabase) -> Unit) {
        // A null name creates an in-memory DB; no user database is opened or cleared.
        RouteHistoryDatabase(InstrumentationRegistry.getInstrumentation().targetContext, null).use(test)
    }
}
