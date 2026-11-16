package com.arcade.tictactoe

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class MatchHistoryEntry(
    val timestamp: Long,
    val mode: String,
    val difficulty: String,
    val xWins: Int,
    val oWins: Int,
    val draws: Int,
    val winner: String
)

class HistoryModel(private val prefs: SharedPreferences) {

    fun getAll(): List<MatchHistoryEntry> {
        val stored = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(stored)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                MatchHistoryEntry(
                    timestamp = item.optLong("timestamp"),
                    mode = item.optString("mode"),
                    difficulty = item.optString("difficulty"),
                    xWins = item.optInt("xWins"),
                    oWins = item.optInt("oWins"),
                    draws = item.optInt("draws"),
                    winner = item.optString("winner")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(entry: MatchHistoryEntry) {
        val array = JSONArray()
        (listOf(entry) + getAll()).forEach { item ->
            array.put(
                JSONObject()
                    .put("timestamp", item.timestamp)
                    .put("mode", item.mode)
                    .put("difficulty", item.difficulty)
                    .put("xWins", item.xWins)
                    .put("oWins", item.oWins)
                    .put("draws", item.draws)
                    .put("winner", item.winner)
            )
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    companion object {
        private const val KEY_HISTORY = "completed_match_history"
    }
}
