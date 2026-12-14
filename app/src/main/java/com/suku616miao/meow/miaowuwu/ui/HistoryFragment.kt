package com.suku616miao.meow.miaowuwu.ui

import android.content.ContentValues
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SimpleAdapter
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.suku616miao.meow.miaowuwu.MainActivity
import com.suku616miao.meow.miaowuwu.R
import com.suku616miao.meow.miaowuwu.database.DataBaseHistoryLocation
import com.suku616miao.meow.miaowuwu.route.RouteHistoryDatabase
import com.suku616miao.meow.miaowuwu.route.RouteHistoryEntry
import com.suku616miao.meow.miaowuwu.route.RoutePath
import com.suku616miao.meow.miaowuwu.utils.GoUtils

object HistoryColumns {
    const val KEY_ID = "KEY_ID"
    const val KEY_LOCATION = "KEY_LOCATION"
    const val KEY_TIME = "KEY_TIME"
    const val KEY_LNG_LAT_WGS = "KEY_LNG_LAT_WGS"
    const val KEY_LNG_LAT_CUSTOM = "KEY_LNG_LAT_CUSTOM"
}

class HistoryFragment : Fragment() {
    private sealed class Record(val timestampMillis: Long) {
        class Location(val id: String, val name: String, timestampMillis: Long,
            val bdLng: String, val bdLat: String) : Record(timestampMillis)
        class Route(val entry: RouteHistoryEntry) : Record(entry.playedAtMillis)
    }
    private var database: DataBaseHistoryLocation? = null
    private var routeDatabase: RouteHistoryDatabase? = null
    private var records = emptyList<Record>()
    private var visibleRecords = emptyList<Record>()
    private var recordList: ListView? = null
    private var emptyLabel: TextView? = null
    private var query = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val context = requireContext()
        val layout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(16.dp, 12.dp, 16.dp, 0) }
        val searchBox = TextInputLayout(context).apply { hint = getString(R.string.history_search_hint) }
        val search = TextInputEditText(context).apply { isSingleLine = true }
        searchBox.addView(search)
        layout.addView(searchBox)
        val clear = MaterialButton(context).apply {
            setText(R.string.history_clear)
            setOnClickListener {
                MaterialAlertDialogBuilder(context).setTitle(R.string.history_clear).setMessage(R.string.history_clear_all_message)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        database!!.writableDatabase.delete(DataBaseHistoryLocation.TABLE_NAME, null, null)
                        routeDatabase!!.clear()
                        refresh()
                    }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }
        layout.addView(clear)
        val empty = TextView(context).apply { setText(R.string.history_idle); gravity = android.view.Gravity.CENTER; setPadding(0, 32.dp, 0, 0) }
        emptyLabel = empty
        layout.addView(empty)
        val list = ListView(context).apply { divider = null; dividerHeight = 8.dp }
        recordList = list
        layout.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        database = DataBaseHistoryLocation(context)
        routeDatabase = RouteHistoryDatabase(context)
        // The existing DB is retained; expiration uses the actual preference key.
        val days = PreferenceManager.getDefaultSharedPreferences(context).getString("setting_history_expiration", "7")!!.toDouble()
        val expiresBefore = System.currentTimeMillis() - (days * 86_400_000).toLong()
        database!!.writableDatabase.delete(DataBaseHistoryLocation.TABLE_NAME,
            DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP + " < ?", arrayOf((expiresBefore / 1000).toString()))
        routeDatabase!!.deleteBefore(expiresBefore)
        search.doAfterTextChanged { query = it.toString(); showRecords() }
        list.setOnItemClickListener { _, _, position, _ ->
            val record = visibleRecords[position]
            val activity = requireActivity() as MainActivity
            when (record) {
                is Record.Location -> activity.selectHistoryLocation(record.name, record.bdLng, record.bdLat)
                is Record.Route -> activity.selectHistoryRoute(record.entry)
            }
        }
        list.setOnItemLongClickListener { _, _, position, _ ->
            val record = visibleRecords[position]
            MaterialAlertDialogBuilder(context).setTitle(recordName(record))
                .setItems(arrayOf(getString(R.string.history_edit), getString(R.string.history_remove))) { _, item ->
                    if (item == 0) rename(record) else MaterialAlertDialogBuilder(context).setTitle(R.string.history_remove)
                        .setPositiveButton(android.R.string.ok) { _, _ ->
                            when (record) {
                                is Record.Location -> database!!.writableDatabase.delete(DataBaseHistoryLocation.TABLE_NAME,
                                    DataBaseHistoryLocation.DB_COLUMN_ID + " = ?", arrayOf(record.id))
                                is Record.Route -> routeDatabase!!.delete(record.entry.id)
                            }
                            refresh()
                        }
                        .setNegativeButton(android.R.string.cancel, null).show()
                }.show()
            true
        }
        refresh()
        return layout
    }

    private fun refresh() {
        val loaded = ArrayList<Record>()
        database!!.readableDatabase.query(DataBaseHistoryLocation.TABLE_NAME, null, null, null, null, null,
            DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP + " DESC").use { cursor ->
            while (cursor.moveToNext()) loaded.add(Record.Location(cursor.getString(0), cursor.getString(1) ?: "位置",
                cursor.getLong(4) * 1000, cursor.getString(5), cursor.getString(6)))
        }
        loaded.addAll(routeDatabase!!.entries().map { Record.Route(it) })
        records = loaded.sortedByDescending { it.timestampMillis }
        showRecords()
    }

    private fun recordName(record: Record): String = when (record) {
        is Record.Location -> record.name
        is Record.Route -> record.entry.name ?: getString(R.string.history_route_default_name)
    }

    private fun recordDetails(record: Record): String {
        val time = GoUtils.timeStamp2Date((record.timestampMillis / 1000).toString())
        val details = when (record) {
            is Record.Location -> "${record.bdLng}, ${record.bdLat}"
            is Record.Route -> {
                val entry = record.entry
                val path = RoutePath(entry.points)
                val distance = if (entry.repeat) path.closed().totalDistanceMeters else path.totalDistanceMeters
                getString(R.string.history_route_details, entry.points.size, distance / 1000,
                    entry.speedMetersPerSecond, getString(if (entry.repeat) R.string.history_route_repeat else R.string.history_route_once))
            }
        }
        return "$time\n$details"
    }

    private fun showRecords() {
        val rows = records.map { record ->
            val name = if (record is Record.Route) getString(R.string.history_route_title, recordName(record)) else recordName(record)
            mapOf("name" to name, "details" to recordDetails(record))
        }
        val matches = rows.indices.filter { query.isEmpty() || rows[it].values.any { text -> text.contains(query, true) } }
        visibleRecords = matches.map { records[it] }
        val data = matches.map { rows[it] }
        checkNotNull(recordList).adapter = SimpleAdapter(requireContext(), data, android.R.layout.simple_list_item_2,
            arrayOf("name", "details"), intArrayOf(android.R.id.text1, android.R.id.text2))
        checkNotNull(emptyLabel).visibility = if (data.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun rename(record: Record) {
        val input = TextInputEditText(requireContext()).apply { setText(recordName(record)); isSingleLine = true }
        val dialog = MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.history_edit).setView(input)
            .setPositiveButton(android.R.string.ok, null).setNegativeButton(android.R.string.cancel, null).create()
        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isEmpty()) input.error = getString(R.string.route_empty_name)
                else {
                    when (record) {
                        is Record.Location -> database!!.writableDatabase.update(DataBaseHistoryLocation.TABLE_NAME,
                            ContentValues().apply { put(DataBaseHistoryLocation.DB_COLUMN_LOCATION, name) },
                            DataBaseHistoryLocation.DB_COLUMN_ID + " = ?", arrayOf(record.id))
                        is Record.Route -> routeDatabase!!.rename(record.entry.id, name)
                    }
                    dialog.dismiss(); refresh()
                }
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        recordList?.setOnItemClickListener(null)
        recordList?.setOnItemLongClickListener(null)
        recordList?.adapter = null
        recordList = null
        emptyLabel = null
        database?.close(); database = null
        routeDatabase?.close(); routeDatabase = null
        super.onDestroyView()
    }
    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()
}
