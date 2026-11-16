package com.teba.tapaline

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class WinRecord(
    val moves: Int,
    val winner: String,
    val mode: String,
    val timestamp: Long
) {
    fun dateString(): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}

class RecordsStore(private val prefs: SharedPreferences) {

    companion object {
        const val PREFS_NAME = "tapaline_prefs"
        const val KEY_RECORDS = "win_records"

        fun getInstance(context: Context): RecordsStore {
            return RecordsStore(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
        }
    }

    fun getAll(): List<WinRecord> {
        val json = prefs.getString(KEY_RECORDS, null)
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                WinRecord(
                    moves = item.optInt("moves"),
                    winner = item.optString("winner"),
                    mode = item.optString("mode"),
                    timestamp = item.optLong("timestamp")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLongestWin(): WinRecord? {
        return getAll().maxByOrNull { it.moves }
    }

    fun getFastestWin(): WinRecord? {
        return getAll().minByOrNull { it.moves }
    }

    fun addRecord(record: WinRecord) {
        val records = getAll().toMutableList()
        records.add(record)
        save(records)
    }

    fun reset() {
        prefs.edit().remove(KEY_RECORDS).apply()
    }

    private fun save(records: List<WinRecord>) {
        val array = JSONArray()
        records.forEach { record ->
            array.put(
                JSONObject()
                    .put("moves", record.moves)
                    .put("winner", record.winner)
                    .put("mode", record.mode)
                    .put("timestamp", record.timestamp)
            )
        }
        prefs.edit().putString(KEY_RECORDS, array.toString()).apply()
    }
}
