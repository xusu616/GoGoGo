package com.suku616miao.meow.miaowuwu.route

import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.RootMatchers.isDialog
import com.baidu.mapapi.map.MapView
import com.baidu.mapapi.map.MapStatus
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.model.LatLng
import com.suku616miao.meow.miaowuwu.MainActivity
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.utils.MapUtils
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import java.io.File

/** Explicit opt-in: temporarily confirms one point, then undoes it and restores the draft key. */
@RunWith(AndroidJUnit4::class)
class RouteSelectionDeviceTest {
    @Test
    fun loadingWgs84HistoryConvertsVerticesToTheMapsBd09Coordinates() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("routeUiSmoke") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("routes", Context.MODE_PRIVATE)
        val changedKeys = listOf("draft", "draft_name", "draft_speed", "draft_repeat", "draft_history_id")
        val original = preferences.all.filterKeys { it in changedKeys }
        val points = listOf(RoutePoint(28.1, 112.9), RoutePoint(28.1001, 112.9001))
        val entry = RouteHistoryEntry(123, "坐标转换回归", points, 3.268, true, System.currentTimeMillis())
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        try {
            instrumentation.runOnMainSync {
                val field = MainActivity::class.java.getDeclaredField("mRouteEditor").apply { isAccessible = true }
                (field.get(activity) as RouteEditor).loadHistoryRoute(entry)
            }
            instrumentation.waitForIdleSync()
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
            val loaded = JSONArray(preferences.getString("draft", null))
            assertEquals(points.size, loaded.length())
            for ((index, point) in points.withIndex()) {
                val expected = MapUtils.wgs2bd09(point.longitude, point.latitude)
                assertEquals(expected[0], loaded.getJSONObject(index).getDouble("longitude"), 0.0)
                assertEquals(expected[1], loaded.getJSONObject(index).getDouble("latitude"), 0.0)
            }
            assertEquals(entry.speedMetersPerSecond, preferences.getString("draft_speed", null)!!.toDouble(), 0.0)
            assertTrue(preferences.getBoolean("draft_repeat", false))
            assertEquals(entry.id, preferences.getLong("draft_history_id", 0L))
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
            val editor = preferences.edit()
            for (key in changedKeys) {
                when (val value = original[key]) {
                    null -> editor.remove(key)
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Long -> editor.putLong(key, value)
                    else -> error("Unexpected route preference type for $key")
                }
            }
            assertTrue(editor.commit())
        }
    }

    @Test
    fun confirmationUsesTheVisibleCrosshairAndUndoPreservesTheExistingDraft() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("routeUiSmoke") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("routes", Context.MODE_PRIVATE)
        val originalDraft = preferences.getString("draft", null)
        val originalCount = originalDraft?.let { JSONArray(it).length() } ?: 0
        var activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        var added = false
        try {
            instrumentation.runOnMainSync {
                if (!activity.isRouteEditorOpen) activity.toggleRouteEditor()
            }
            instrumentation.waitForIdleSync()
            // Native map rendering follows the UI-thread layout and focus update asynchronously.
            SystemClock.sleep(700)
            if (InstrumentationRegistry.getArguments().getString("recreate") == "true") {
                instrumentation.runOnMainSync { activity.recreate() }
                instrumentation.waitForIdleSync()
                SystemClock.sleep(700)
                instrumentation.runOnMainSync {
                    activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                        .filterIsInstance<MainActivity>().single()
                }
            }
            instrumentation.runOnMainSync {
                val map = activity.findViewById<MapView>(R.id.bdMapView).map
                val target = map.projection.toScreenLocation(map.mapStatus.target)
                val selected = map.projection.fromScreenLocation(Point(target.x - 100, target.y - 100))
                val field = MainActivity::class.java.getDeclaredField("mRouteEditor").apply { isAccessible = true }
                (field.get(activity) as RouteEditor).selectCandidate(selected)
            }
            SystemClock.sleep(700)
            if (originalCount >= 2) {
                instrumentation.runOnMainSync {
                    val field = MainActivity::class.java.getDeclaredField("mRouteEditor").apply { isAccessible = true }
                    val editor = field.get(activity) as RouteEditor
                    RouteEditor::class.java.getDeclaredMethod("showRouteOnMap").apply { isAccessible = true }.invoke(editor)
                }
                SystemClock.sleep(700)
            }
            val dragStart = Point()
            instrumentation.runOnMainSync {
                val crosshair = activity.findViewById<View>(R.id.route_crosshair)
                val origin = IntArray(2)
                crosshair.getLocationOnScreen(origin)
                dragStart.set(origin[0] + crosshair.width / 2, origin[1] + crosshair.height / 2)
            }
            val downTime = SystemClock.uptimeMillis()
            for (step in 0..6) {
                val action = when (step) { 0 -> MotionEvent.ACTION_DOWN; 6 -> MotionEvent.ACTION_UP; else -> MotionEvent.ACTION_MOVE }
                val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                    dragStart.x + step * 20f, dragStart.y + step * 10f, 0)
                instrumentation.sendPointerSync(event)
                event.recycle()
                SystemClock.sleep(30)
            }
            SystemClock.sleep(700)
            // Reproduce a native camera focus that no longer matches the moved reticle.
            instrumentation.runOnMainSync {
                val view = activity.findViewById<MapView>(R.id.bdMapView)
                view.map.setMapStatus(MapStatusUpdateFactory.newMapStatus(MapStatus.Builder(view.map.mapStatus)
                    .targetScreen(Point(view.width / 2, view.height / 2)).build()))
            }
            SystemClock.sleep(350)
            instrumentation.runOnMainSync {
                val mapView = activity.findViewById<MapView>(R.id.bdMapView)
                val crosshair = activity.findViewById<View>(R.id.route_crosshair)
                val mapOrigin = IntArray(2)
                val crosshairOrigin = IntArray(2)
                mapView.getLocationOnScreen(mapOrigin)
                crosshair.getLocationOnScreen(crosshairOrigin)
                val expected = Point(crosshairOrigin[0] - mapOrigin[0] + crosshair.width / 2,
                    crosshairOrigin[1] - mapOrigin[1] + crosshair.height / 2)
                val target = mapView.map.projection.toScreenLocation(mapView.map.mapStatus.target)
                instrumentation.sendStatus(0, Bundle().apply {
                    putString("alignment", "crosshair=$expected, mapTarget=$target, focus=${mapView.map.mapStatus.targetScreen}")
                })
                activity.findViewById<View>(R.id.route_confirm).performClick()
                val points = JSONArray(preferences.getString("draft", null))
                added = points.length() == originalCount + 1
                assertTrue("Confirmation must append exactly one test point", added)
                val point = points.getJSONObject(points.length() - 1)
                val actual = mapView.map.projection.toScreenLocation(
                    LatLng(point.getDouble("latitude"), point.getDouble("longitude")))
                assertTrue("Confirmed $actual must match visible crosshair $expected",
                    abs(actual.x - expected.x) <= 2 && abs(actual.y - expected.y) <= 2)
            }
            SystemClock.sleep(350)
            val screenshot = File(context.getExternalFilesDir("DeviceChecks"), "point-confirm-${SystemClock.uptimeMillis()}.png")
            screenshot.outputStream().use { instrumentation.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) }
            instrumentation.sendStatus(0, Bundle().apply { putString("screenshot", screenshot.absolutePath) })
        } finally {
            instrumentation.runOnMainSync {
                if (added) activity.findViewById<View>(R.id.route_undo).performClick()
                activity.finish()
            }
            instrumentation.waitForIdleSync()
            val editor = preferences.edit()
            if (originalDraft == null) editor.remove("draft") else editor.putString("draft", originalDraft)
            assertTrue(editor.commit())
            assertEquals(originalDraft, preferences.getString("draft", null))
        }
    }
}
