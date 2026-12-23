package com.suku616miao.meow.miaowuwu.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.graphics.ColorUtils
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.android.material.shape.MaterialShapeDrawable
import com.suku616miao.meow.miaowuwu.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class UiColorAppearanceTest {
    @Test
    fun searchAndDrawerShareReadableDayAndNightSurfacesWithDefaultAndCustomColors() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val base = instrumentation.targetContext
        val preferencesName = "ui_color_test_${UUID.randomUUID()}"
        val preferences = base.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        try {
            instrumentation.runOnMainSync {
                for (night in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
                    val configuration = Configuration(base.resources.configuration).apply {
                        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                    }
                    val isolated = object : ContextWrapper(base.createConfigurationContext(configuration)) {
                        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
                    }
                    for (seed in listOf(UiPreferences.ORIGINAL_COLOR, Color.BLUE)) {
                        assertTrue(preferences.edit().putInt("theme_color", seed).commit())
                        val context = ContextThemeWrapper(isolated, R.style.AppTheme)
                        val root = LinearLayout(context)
                        val toolbar = Toolbar(context).apply { title = "影梭" }
                        val search = SearchView(context)
                        toolbar.addView(search)
                        val sidebar = NavigationView(context)
                        val header = sidebar.inflateHeaderView(R.layout.nav_header)
                        val results = LinearLayout(context).apply { id = R.id.search_linear }
                        val history = LinearLayout(context).apply { id = R.id.search_history_linear }
                        val button = FloatingActionButton(context)
                        for (view in listOf(toolbar, sidebar, results, history, button)) root.addView(view)
                        UiPreferences.applyViewColors(root)

                        val palette = UiColors(context)
                        assertEquals(palette.primaryContainer, (toolbar.background as ColorDrawable).color)
                        assertEquals((toolbar.background as ColorDrawable).color, (header.background as ColorDrawable).color)
                        assertEquals(palette.onPrimaryContainer, header.findViewById<TextView>(R.id.app_name).currentTextColor)
                        assertEquals(palette.onPrimaryContainer,
                            search.findViewById<TextView>(androidx.appcompat.R.id.search_src_text).currentTextColor)
                        assertEquals(palette.primaryContainer, button.backgroundTintList!!.defaultColor)
                        val body = (sidebar.background as MaterialShapeDrawable).fillColor!!.defaultColor
                        assertEquals(body, (results.background as ColorDrawable).color)
                        assertEquals(body, (history.background as ColorDrawable).color)
                        assertEquals(255, Color.alpha(body))
                        assertTrue(ColorUtils.calculateContrast(palette.onPrimaryContainer, palette.primaryContainer) >= 4.5)

                        val inflater = LayoutInflater.from(context)
                        for ((layout, title, detail) in listOf(
                            Triple(R.layout.search_poi_item, R.id.poi_name, R.id.poi_address),
                            Triple(R.layout.search_item, R.id.search_key, R.id.search_description)
                        )) {
                            val row = inflater.inflate(layout, results, false)
                            assertTrue(ColorUtils.calculateContrast(row.findViewById<TextView>(title).currentTextColor, body) >= 4.5)
                            assertTrue(ColorUtils.calculateContrast(row.findViewById<TextView>(detail).currentTextColor, body) >= 4.5)
                        }

                        // The options menu creates the SearchView after the initial page color pass.
                        val recreatedSearch = SearchView(context)
                        UiPreferences.applyViewColors(recreatedSearch)
                        assertEquals(palette.onPrimaryContainer,
                            recreatedSearch.findViewById<TextView>(androidx.appcompat.R.id.search_src_text).currentTextColor)
                    }
                }
            }
        } finally {
            base.deleteSharedPreferences(preferencesName)
        }
    }
}
