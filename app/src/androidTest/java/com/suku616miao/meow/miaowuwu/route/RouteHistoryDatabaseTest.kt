package com.suku616miao.meow.miaowuwu.route

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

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
