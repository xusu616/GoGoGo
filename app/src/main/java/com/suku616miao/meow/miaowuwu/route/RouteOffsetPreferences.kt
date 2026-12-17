package com.suku616miao.meow.miaowuwu.route

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.ui.InlineSliderPreference

object RouteOffsetPreferences {
    private const val ENABLED_KEY = "setting_route_random_offset"
    private const val STRENGTH_KEY = "setting_route_offset_strength"
    private const val DEFAULT_STRENGTH_METERS = 2f

    @JvmStatic
    fun addStrengthSlider(fragment: PreferenceFragmentCompat) {
        val context = fragment.requireContext()
        val category = checkNotNull(fragment.findPreference<PreferenceCategory>("setting_location_offset"))
        val slider = InlineSliderPreference(
            context, STRENGTH_KEY, R.string.setting_route_offset_strength,
            DEFAULT_STRENGTH_METERS, 0f, 50f, 1f, "%.0f 米",
            R.string.setting_route_offset_strength_summary,
            preferences(context)
        )
        slider.order = 0
        category.addPreference(slider)
    }

    @JvmStatic
    fun maximumMeters(context: Context): Double {
        return preferences(context).getFloat(STRENGTH_KEY, DEFAULT_STRENGTH_METERS).toDouble()
    }

    private fun preferences(context: Context): SharedPreferences {
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        // Preserve the effective value of the former switch + slider when upgrading.
        if (preferences.contains(ENABLED_KEY)) {
            val strength = if (preferences.getBoolean(ENABLED_KEY, false)) {
                preferences.getFloat(STRENGTH_KEY, 5f)
            } else 0f
            preferences.edit().putFloat(STRENGTH_KEY, strength).remove(ENABLED_KEY).apply()
        }
        return preferences
    }
}
