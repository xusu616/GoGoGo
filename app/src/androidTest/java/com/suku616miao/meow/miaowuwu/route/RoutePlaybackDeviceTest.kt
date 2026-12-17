package com.suku616miao.meow.miaowuwu.route

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.preference.PreferenceManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.joystick.JoyStick
import com.suku616miao.meow.miaowuwu.service.ServiceGo
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Shell opt-in only. Restores the two touched settings and deletes only its uniquely named history. */
@RunWith(AndroidJUnit4::class)
class RoutePlaybackDeviceTest {
    @Test
    fun saltedGpsPlaybackPausesFinishesExactlyAndRepeatsAtTheConfiguredSpeed() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("routeServiceSmoke") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        val strengthKey = "setting_route_offset_strength"
        val legacyKey = "setting_route_random_offset"
        val savedStrength = preferences.all[strengthKey] as Float?
        val savedLegacy = preferences.all[legacyKey] as Boolean?
        val historyAlreadyExisted = context.getDatabasePath("RouteHistory.db").exists()
        val historyName = "设备回归-${UUID.randomUUID()}"
        val points = listOf(RoutePoint(36.1, 117.1), RoutePoint(36.1, 117.10005))
        val originalHistory = RouteHistoryDatabase(context).use { history ->
            assertFalse("Test must not replace an existing route", history.entries().any { it.points == points })
            history.entries()
        }
        val locations = CopyOnWriteArrayList<Location>()
        val locationManager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListener { location -> locations.add(Location(location)) }
        val connected = CountDownLatch(1)
        lateinit var binder: ServiceGo.ServiceGoBinder
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                binder = service as ServiceGo.ServiceGoBinder
                connected.countDown()
            }
            override fun onServiceDisconnected(name: ComponentName) {}
        }
        val intent = Intent(context, ServiceGo::class.java)
        var bound = false
        try {
            assertTrue(preferences.edit().remove(legacyKey).putFloat(strengthKey, 5f).commit())
            context.startForegroundService(intent)
            bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            assertTrue(bound)
            assertTrue("Service must connect", connected.await(10, TimeUnit.SECONDS))
            val overlay = joystick(binder)
            val joystick = joystickField(overlay, "mJoystickLayout") as View
            val playbackButton = joystick.findViewById<View>(R.id.joystick_play_pause)
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0f, listener, Looper.getMainLooper())

            binder.startRoute(points, 5.0, 55.0, false, historyName)
            awaitState(binder, ServiceGo.ROUTE_PLAYING)
            SystemClock.sleep(200)
            instrumentation.runOnMainSync { playbackButton.performClick() }
            val paused = awaitState(binder, ServiceGo.ROUTE_PAUSED)
            SystemClock.sleep(350)
            assertEquals(paused, binder.routeSnapshot)
            instrumentation.runOnMainSync {
                assertEquals(context.getString(R.string.joystick_resume), playbackButton.contentDescription)
                playbackButton.performClick()
            }
            val finished = awaitState(binder, ServiceGo.ROUTE_FINISHED)
            assertEquals(points.last().latitude, finished.latitude, 0.0)
            assertEquals(points.last().longitude, finished.longitude, 0.0)
            instrumentation.waitForIdleSync()
            val rocker = joystick.findViewById<View>(R.id.joystick_rocker)
            val eastButton = joystick.findViewById<View>(R.id.btn_east)
            instrumentation.runOnMainSync {
                assertTrue(rocker.isEnabled)
                assertTrue(eastButton.isEnabled)
                if (rocker.visibility == View.VISIBLE) dragRockerEast(rocker)
                else eastButton.performClick()
            }
            val manual = awaitState(binder, ServiceGo.ROUTE_NONE)
            assertTrue("Manual movement must start from the endpoint", manual.longitude > finished.longitude)

            val historyId = RouteHistoryDatabase(context).use { history ->
                history.entries().single { it.name == historyName }.id
            }
            binder.startRoute(points, 20.0, 55.0, true, historyName, historyId)
            awaitState(binder, ServiceGo.ROUTE_PLAYING)
            locations.clear()
            // The short salted closed path takes less than two seconds per lap at this speed.
            SystemClock.sleep(6000)
            assertEquals(ServiceGo.ROUTE_PLAYING, binder.routeState)
            val moving = locations.filter { it.isMock && it.speed == 20f }
            assertTrue("Must receive live mock GPS samples", moving.size >= 20)
            for ((before, after) in moving.zipWithNext()) {
                val seconds = (after.elapsedRealtimeNanos - before.elapsedRealtimeNanos) / 1_000_000_000.0
                assertTrue(seconds > 0)
                assertTrue("GPS step exceeded configured speed: ${before.distanceTo(after)} m / $seconds s",
                    before.distanceTo(after) <= 20.0 * seconds + 0.15)
            }
            RouteHistoryDatabase(context).use { history ->
                val entry = history.entries().single { it.name == historyName }
                assertEquals(points, entry.points)
                assertEquals(20.0, entry.speedMetersPerSecond, 0.0)
                assertTrue(entry.repeat)
            }
            instrumentation.runOnMainSync {
                assertFalse(rocker.isEnabled)
                assertFalse(eastButton.isEnabled)
                assertEquals(context.getString(R.string.joystick_pause), playbackButton.contentDescription)
                assertTrue(playbackButton.performLongClick())
                val dialog = joystickField(overlay, "mStopDialog") as AlertDialog
                assertTrue(dialog.isShowing)
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            assertEquals(ServiceGo.ROUTE_PLAYING, binder.routeState)
            instrumentation.runOnMainSync {
                assertTrue(playbackButton.performLongClick())
                val dialog = joystickField(overlay, "mStopDialog") as AlertDialog
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            }
            awaitState(binder, ServiceGo.ROUTE_STOPPED)
            val stoppedAt = SystemClock.elapsedRealtimeNanos()
            SystemClock.sleep(350)
            assertFalse("The service must not inject GPS positions after confirming stop",
                locations.any { it.isMock && it.elapsedRealtimeNanos > stoppedAt })
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertFalse(joystick.isAttachedToWindow) }
        } finally {
            locationManager.removeUpdates(listener)
            instrumentation.runOnMainSync {
                if (bound) context.unbindService(connection)
                context.stopService(intent)
            }
            instrumentation.waitForIdleSync()
            var historyEmpty: Boolean
            RouteHistoryDatabase(context).use { history ->
                history.entries().filter { it.name == historyName }.forEach { history.delete(it.id) }
                assertEquals("Existing route history must remain intact", originalHistory, history.entries())
                historyEmpty = history.entries().isEmpty()
            }
            if (!historyAlreadyExisted && historyEmpty) context.deleteDatabase("RouteHistory.db")
            val editor = preferences.edit()
            if (savedStrength == null) editor.remove(strengthKey) else editor.putFloat(strengthKey, savedStrength)
            if (savedLegacy == null) editor.remove(legacyKey) else editor.putBoolean(legacyKey, savedLegacy)
            assertTrue(editor.commit())
            assertEquals(savedStrength, preferences.all[strengthKey])
            assertEquals(savedLegacy, preferences.all[legacyKey])
        }
    }

    private fun joystick(binder: ServiceGo.ServiceGoBinder): JoyStick {
        val owner = binder.javaClass.declaredFields.single { it.type == ServiceGo::class.java }
        val service = owner.apply { isAccessible = true }.get(binder)
        return ServiceGo::class.java.getDeclaredField("mJoyStick")
            .apply { isAccessible = true }.get(service) as JoyStick
    }

    private fun joystickField(joystick: JoyStick, name: String): Any? =
        JoyStick::class.java.getDeclaredField(name).apply { isAccessible = true }.get(joystick)

    private fun dragRockerEast(rocker: View) {
        val now = SystemClock.uptimeMillis()
        val center = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN,
            rocker.width * 0.5f, rocker.height * 0.5f, 0)
        val east = MotionEvent.obtain(now, now, MotionEvent.ACTION_MOVE,
            rocker.width * 0.8f, rocker.height * 0.5f, 0)
        try {
            rocker.dispatchTouchEvent(center)
            rocker.dispatchTouchEvent(east)
        } finally {
            center.recycle()
            east.recycle()
        }
    }

    private fun awaitState(binder: ServiceGo.ServiceGoBinder, state: Int): RoutePlaybackSnapshot {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            val snapshot = binder.routeSnapshot
            if (snapshot.state == state) return snapshot
            assertNotEquals("Simulation failed: ${binder.failureReason}", ServiceGo.ROUTE_FAILED, snapshot.state)
            SystemClock.sleep(20)
        }
        throw AssertionError("Expected route state $state, got ${binder.routeState}")
    }
}
