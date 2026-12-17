package com.suku616miao.meow.miaowuwu.route

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.fragment.app.FragmentController
import androidx.fragment.app.FragmentHostCallback
import androidx.preference.PreferenceViewHolder
import androidx.preference.PreferenceCategory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.slider.Slider
import com.suku616miao.meow.miaowuwu.FragmentSettings
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.ui.InlineSliderPreference
import com.suku616miao.meow.miaowuwu.ui.UiPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RouteOffsetPreferencesTest {
    @Test
    fun settingsFragmentShowsOneSteppedSliderFirstInTheFourOffsetSettings() {
        withIsolatedPreferences("route_offset_settings_screen_regression") { isolatedContext, preferences ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.runOnMainSync {
                val context = ContextThemeWrapper(isolatedContext, R.style.AppTheme)
                // Exercise the real settings Fragment lifecycle without opening the map or an Activity.
                for (savedStrength in listOf(null, 0f, 17f)) {
                    val editor = preferences.edit().remove("setting_route_random_offset")
                    if (savedStrength == null) editor.remove("setting_route_offset_strength")
                    else editor.putFloat("setting_route_offset_strength", savedStrength)
                    editor.commit()
                    val host = object : FragmentHostCallback<Context>(context, Handler(Looper.getMainLooper()), 0) {
                        override fun onGetHost(): Context = context
                    }
                    val controller = FragmentController.createController(host)
                    controller.attachHost(null)
                    try {
                        val fragment = FragmentSettings()
                        controller.supportFragmentManager.beginTransaction().add(fragment, "settings").commitNow()
                        controller.dispatchCreate()

                        val strength = checkNotNull(fragment.findPreference<InlineSliderPreference>("setting_route_offset_strength"))
                        val category = checkNotNull(fragment.findPreference<PreferenceCategory>("setting_location_offset"))
                        assertSame(fragment.preferenceManager, strength.preferenceManager)
                        assertEquals(4, category.preferenceCount)
                        assertSame(strength, category.getPreference(0))
                        assertTrue(strength.isEnabled)

                        val row = LayoutInflater.from(context).inflate(strength.layoutResource, null)
                        strength.onBindViewHolder(PreferenceViewHolder.createInstanceForTests(row))
                        val slider = row.findViewById<Slider>(R.id.ui_slider)
                        assertEquals(0f, slider.valueFrom, 0f)
                        assertEquals(50f, slider.valueTo, 0f)
                        assertEquals(1f, slider.stepSize, 0f)
                        assertEquals(savedStrength ?: 2f, slider.value, 0f)
                        slider.layoutDirection = View.LAYOUT_DIRECTION_LTR
                        val previousStrength = slider.value
                        dragSlider(row, slider)
                        assertTrue(slider.value > previousStrength)
                        assertEquals(slider.value, preferences.getFloat("setting_route_offset_strength", -1f), 0f)
                        assertEquals(slider.value.toDouble(), RouteOffsetPreferences.maximumMeters(context), 0.0)
                    } finally {
                        controller.dispatchDestroy()
                    }
                }
            }
        }
    }

    @Test
    fun saltDefaultsToTwoMetersAndAnExplicitZeroStillDisablesIt() {
        withIsolatedPreferences("route_offset_regression") { context, preferences ->
            assertEquals(2.0, RouteOffsetPreferences.maximumMeters(context), 0.0)

            preferences.edit().putFloat("setting_route_offset_strength", 17f).commit()
            assertEquals(17.0, RouteOffsetPreferences.maximumMeters(context), 0.0)

            preferences.edit().putFloat("setting_route_offset_strength", 0f).commit()
            assertEquals(0.0, RouteOffsetPreferences.maximumMeters(context), 0.0)
        }
    }

    @Test
    fun upgradingTheFormerSwitchPreservesItsEffectiveValueAndRemovesItsGate() {
        withIsolatedPreferences("route_offset_migration_regression") { context, preferences ->
            for (enabled in listOf(false, true)) {
                preferences.edit().putBoolean("setting_route_random_offset", enabled)
                    .putFloat("setting_route_offset_strength", 17f).commit()
                assertEquals(if (enabled) 17.0 else 0.0, RouteOffsetPreferences.maximumMeters(context), 0.0)
                assertFalse(preferences.contains("setting_route_random_offset"))
                preferences.edit().putFloat("setting_route_offset_strength", 23f).commit()
                assertEquals(23.0, RouteOffsetPreferences.maximumMeters(context), 0.0)
            }
        }
    }

    @Test
    fun routePanelBlackBackgroundIsOptIn() {
        withIsolatedPreferences("route_panel_background_regression") { context, preferences ->
            assertFalse(UiPreferences.routePanelBlackBackground(context))
            preferences.edit().putBoolean(UiPreferences.ROUTE_PANEL_BLACK_BACKGROUND, true).commit()
            assertTrue(UiPreferences.routePanelBlackBackground(context))
            preferences.edit().putBoolean(UiPreferences.ROUTE_PANEL_BLACK_BACKGROUND, false).commit()
            assertFalse(UiPreferences.routePanelBlackBackground(context))
        }
    }

    @Test
    fun draggingStrengthSliderUsesInjectedStorageAcrossRebinds() {
        withIsolatedPreferences("route_offset_slider_context") { isolatedContext, contextPreferences ->
            withIsolatedPreferences("route_offset_slider_storage") { _, sliderPreferences ->
                sliderPreferences.edit().putFloat("setting_route_offset_strength", 13f).commit()
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                instrumentation.runOnMainSync {
                    val context = ContextThemeWrapper(isolatedContext, R.style.AppTheme)
                    val preference = InlineSliderPreference(
                        context, "setting_route_offset_strength", R.string.setting_route_offset_strength,
                        5f, 0f, 50f, 1f, "%.0f 米", null, sliderPreferences
                    )
                    val row = LayoutInflater.from(context).inflate(preference.layoutResource, null)
                    val holder = PreferenceViewHolder.createInstanceForTests(row)
                    val slider = row.findViewById<Slider>(R.id.ui_slider)
                    slider.layoutDirection = View.LAYOUT_DIRECTION_LTR
                    val label = row.findViewById<TextView>(R.id.ui_slider_value)

                    preference.onBindViewHolder(holder)
                    assertEquals(13f, slider.value, 0f)
                    assertEquals("13 米", label.text.toString())

                    dragSlider(row, slider)
                    assertTrue(slider.value > 13f)
                    assertEquals(slider.value, sliderPreferences.getFloat("setting_route_offset_strength", -1f), 0f)
                    assertFalse(contextPreferences.contains("setting_route_offset_strength"))

                    val persistedStrength = slider.value
                    preference.onBindViewHolder(holder)
                    assertEquals(persistedStrength, slider.value, 0f)
                    assertEquals("${persistedStrength.toInt()} 米", label.text.toString())
                }
            }
        }
    }

    private fun dragSlider(row: View, slider: Slider) {
        val width = (360 * row.resources.displayMetrics.density).toInt()
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        row.layout(0, 0, width, row.measuredHeight)
        val startX = slider.left + slider.width * 0.3f
        val endX = slider.left + slider.width * 0.8f
        val y = slider.top + slider.height / 2f
        val downTime = SystemClock.uptimeMillis()
        fun dispatch(action: Int, x: Float, elapsedMillis: Long) {
            val event = MotionEvent.obtain(downTime, downTime + elapsedMillis, action, x, y, 0)
            try {
                assertTrue(row.dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
        }
        dispatch(MotionEvent.ACTION_DOWN, startX, 0)
        for (step in 1..4) {
            dispatch(MotionEvent.ACTION_MOVE, startX + (endX - startX) * step / 4, step * 16L)
        }
        dispatch(MotionEvent.ACTION_UP, endX, 80)
    }

    private fun withIsolatedPreferences(name: String, test: (Context, SharedPreferences) -> Unit) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = base.getSharedPreferences(name, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val context = object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
        }
        try {
            test(context, preferences)
        } finally {
            // Wait for Slider.apply() writes before deleting only this test's preference file.
            preferences.edit().commit()
            base.deleteSharedPreferences(name)
        }
    }
}
