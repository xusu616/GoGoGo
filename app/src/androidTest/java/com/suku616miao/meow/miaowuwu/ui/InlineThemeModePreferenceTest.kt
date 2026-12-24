package com.suku616miao.meow.miaowuwu.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.RadioGroup
import androidx.preference.PreferenceViewHolder
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.suku616miao.meow.miaowuwu.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class InlineThemeModePreferenceTest {
    @Test
    fun stoppingSystemFollowFreezesTheDisplayedThemeEvenIfTheSavedManualChoiceDiffers() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "theme_follow_test_${UUID.randomUUID()}"
        val preferences = base.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            for (night in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
                val configuration = Configuration(base.resources.configuration).apply {
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                }
                val context = object : ContextWrapper(base.createConfigurationContext(configuration)) {
                    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
                }
                val dark = night == Configuration.UI_MODE_NIGHT_YES
                preferences.edit().putBoolean(UiPreferences.FOLLOW_SYSTEM_THEME, true)
                    .putBoolean(UiPreferences.DARK_THEME, !dark).commit()

                UiPreferences.setFollowSystemTheme(context, false)
                assertEquals(false, UiPreferences.followSystemTheme(context))
                assertEquals(dark, UiPreferences.darkTheme(context))
                assertEquals(if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO,
                    UiPreferences.nightMode(context))

                UiPreferences.setFollowSystemTheme(context, true)
                assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, UiPreferences.nightMode(context))
            }
        } finally {
            base.deleteSharedPreferences(name)
        }
    }

    @Test
    fun bindingAfterPreferenceResetsTheRootIdRestoresAndChangesTheThemeChoice() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val base = instrumentation.targetContext
        val name = "theme_choice_test_${UUID.randomUUID()}"
        val preferences = base.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            instrumentation.runOnMainSync {
                val isolated = object : ContextWrapper(base) {
                    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
                }
                val context = ContextThemeWrapper(isolated, R.style.AppTheme)
                preferences.edit().putBoolean(UiPreferences.DARK_THEME, true).commit()
                var selected: Boolean? = null
                val preference = InlineThemeModePreference(context) { selected = it }
                val row = LayoutInflater.from(context).inflate(preference.layoutResource, null) as RadioGroup
                val holder = PreferenceViewHolder.createInstanceForTests(row)
                preference.onBindViewHolder(holder)
                assertEquals(R.id.ui_theme_night, row.checkedRadioButtonId)
                assertNull(selected)

                row.check(R.id.ui_theme_day)
                assertEquals(false, selected)
                preferences.edit().putBoolean(UiPreferences.DARK_THEME, false).commit()
                selected = null
                preference.onBindViewHolder(holder)
                assertEquals(R.id.ui_theme_day, row.checkedRadioButtonId)
                assertNull(selected)

                row.check(R.id.ui_theme_night)
                assertEquals(true, selected)
            }
        } finally {
            base.deleteSharedPreferences(name)
        }
    }
}
