package com.suku616miao.meow.miaowuwu.route

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/** History vertices are WGS-84, matching the playback service rather than the BD-09 map. */
data class RouteHistoryEntry(
    val id: Long,
    val name: String?,
    val points: List<RoutePoint>,
    val speedMetersPerSecond: Double,
    val repeat: Boolean,
    val playedAtMillis: Long
)

/** Route history has its own database; existing location history and saved routes stay intact. */
class RouteHistoryDatabase @JvmOverloads constructor(
    context: Context,
    databaseName: String? = "RouteHistory.db"
) : SQLiteOpenHelper(context, databaseName, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE route_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT,
                points_json TEXT NOT NULL UNIQUE,
                speed REAL NOT NULL,
                repeat INTEGER NOT NULL,
                played_at INTEGER NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No route history migration from $oldVersion to $newVersion")
    }

    @JvmOverloads
    fun record(points: List<RoutePoint>, speed: Double, repeat: Boolean, name: String?,
               playedAtMillis: Long = System.currentTimeMillis()) {
        RoutePath(points)
        require(speed.isFinite() && speed > 0.0)
        val encoded = JSONArray()
        for (point in points) {
            encoded.put(JSONObject().put("latitude", point.latitude).put("longitude", point.longitude))
        }
        val values = ContentValues().apply {
            put("points_json", encoded.toString())
            put("speed", speed)
            put("repeat", if (repeat) 1 else 0)
            put("played_at", playedAtMillis)
            // A replay of an unnamed draft must not erase a name assigned in history.
            if (name != null) put("name", name)
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val updated = db.update("route_history", values, "points_json = ?", arrayOf(encoded.toString()))
            if (updated == 0) db.insertOrThrow("route_history", null, values)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun entries(): List<RouteHistoryEntry> {
        val entries = ArrayList<RouteHistoryEntry>()
        readableDatabase.query("route_history", null, null, null, null, null, "played_at DESC, id DESC").use { cursor ->
            while (cursor.moveToNext()) {
                val encoded = JSONArray(cursor.getString(cursor.getColumnIndexOrThrow("points_json")))
                val points = ArrayList<RoutePoint>(encoded.length())
                for (index in 0 until encoded.length()) {
                    val point = encoded.getJSONObject(index)
                    points.add(RoutePoint(point.getDouble("latitude"), point.getDouble("longitude")))
                }
                entries.add(RouteHistoryEntry(cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("name")), points,
                    cursor.getDouble(cursor.getColumnIndexOrThrow("speed")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("repeat")) != 0,
                    cursor.getLong(cursor.getColumnIndexOrThrow("played_at"))))
            }
        }
        return entries
    }

    fun rename(id: Long, name: String) {
        require(name.isNotBlank())
        writableDatabase.update("route_history", ContentValues().apply { put("name", name) }, "id = ?", arrayOf(id.toString()))
    }

    fun updatePlaybackOptions(id: Long, speedMetersPerSecond: Double, repeat: Boolean): Boolean {
        require(speedMetersPerSecond.isFinite() && speedMetersPerSecond > 0.0)
        val repeatValue = if (repeat) 1 else 0
        val values = ContentValues().apply {
            put("speed", speedMetersPerSecond)
            put("repeat", repeatValue)
        }
        return writableDatabase.update("route_history", values, "id = ? AND (speed != ? OR repeat != ?)",
            arrayOf(id.toString(), speedMetersPerSecond.toString(), repeatValue.toString())) == 1
    }

    fun delete(id: Long) {
        writableDatabase.delete("route_history", "id = ?", arrayOf(id.toString()))
    }

    fun deleteBefore(timestampMillis: Long) {
        writableDatabase.delete("route_history", "played_at < ?", arrayOf(timestampMillis.toString()))
    }

    fun clear() {
        writableDatabase.delete("route_history", null, null)
    }
}
