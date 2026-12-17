package com.suku616miao.meow.miaowuwu.route

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONException
import org.json.JSONObject

internal object SavedRouteOptions {
    fun read(preferences: SharedPreferences, name: String): JSONObject =
        preferences.getString("route_options:$name", null)?.let(::JSONObject)
            ?: JSONObject().put("speed", "1.2").put("repeat", false)

    @JvmStatic
    @Throws(JSONException::class)
    fun updatePlaybackOptions(context: Context, name: String, speed: Double, repeat: Boolean): Boolean {
        val preferences = context.getSharedPreferences("routes", Context.MODE_PRIVATE)
        if (!preferences.contains("route:$name")) return false
        val options = read(preferences, name)
        if (options.getString("speed").toDoubleOrNull() == speed && options.getBoolean("repeat") == repeat) return false
        options.put("speed", speed.toString()).put("repeat", repeat)
        preferences.edit().putString("route_options:$name", options.toString()).apply()
        return true
    }
}
