package com.suku616miao.meow.miaowuwu.ui

import android.content.Context
import android.widget.RadioGroup
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.suku616miao.meow.miaowuwu.R

class InlineThemeModePreference(context: Context, private val onSelect: (Boolean) -> Unit) : Preference(context) {
    init {
        key = "theme_mode_options"
        layoutResource = R.layout.preference_inline_theme_mode
        isSelectable = false
        isPersistent = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        val options = holder.findViewById(R.id.ui_theme_mode_options) as RadioGroup
        options.setOnCheckedChangeListener(null)
        options.check(if (UiPreferences.darkTheme(context)) R.id.ui_theme_night else R.id.ui_theme_day)
        options.setOnCheckedChangeListener { _, checkedId -> onSelect(checkedId == R.id.ui_theme_night) }
        UiPreferences.applyViewColors(holder.itemView)
    }
}
