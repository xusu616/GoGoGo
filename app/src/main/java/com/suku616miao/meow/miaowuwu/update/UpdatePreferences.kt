package com.suku616miao.meow.miaowuwu.update

import android.content.Context

object UpdatePreferences {
    private fun preferences(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    @JvmStatic
    fun ignoredVersion(context: Context): String? = preferences(context).getString("ignored_version", null)

    fun ignoreVersion(context: Context, tag: String) {
        requireNotNull(ReleaseVersion.parse(tag)) { "Invalid stable release tag: $tag" }
        preferences(context).edit().putString("ignored_version", tag).apply()
    }
}
