package com.example.geoseek.data

import android.content.Context
import android.content.SharedPreferences
import com.example.geoseek.engine.DuelOutcome
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Account-scoped storage, written together with XP by ProgressStore. */
class BattleHistoryStore internal constructor(private val store: PlayerPrefs) {
    constructor(context: Context) : this(PlayerPrefs.from(context))

    fun load(username: String): BattleHistory {
        val saved = store.prefs.getString(store.key(username, "battle_history"), null) ?: return BattleHistory()
        return try {
            val json = JSONObject(saved)
            if (json.getInt("version") != 1) return BattleHistory()
            val entries = json.getJSONArray("records")
            val records = (0 until minOf(entries.length(), BattleHistory.LIMIT)).mapNotNull { index ->
                try {
                    val entry = entries.getJSONObject(index)
                    BattleRecord(
                        id = entry.getString("id"),
                        finishedAtMillis = entry.getLong("finishedAt"),
                        playerCards = entry.getJSONArray("playerCards").strings(),
                        opponentCards = entry.getJSONArray("opponentCards").strings(),
                        outcome = DuelOutcome.valueOf(entry.getString("outcome")),
                        turns = entry.getInt("turns"),
                        rarityMatched = entry.getBoolean("rarityMatched"),
                    )
                } catch (_: JSONException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            val stats = json.getJSONObject("stats")
            BattleHistory(
                records,
                BattleStats(
                    wins = stats.getInt("wins"),
                    losses = stats.getInt("losses"),
                    totalTurns = stats.getLong("turns"),
                    totalXp = stats.getLong("xp"),
                ),
                json.getJSONArray("ids").strings().toSet(),
            )
        } catch (_: JSONException) {
            BattleHistory()
        }
    }

    internal fun write(editor: SharedPreferences.Editor, username: String, history: BattleHistory) {
        val records = JSONArray()
        history.records.forEach { record ->
            records.put(JSONObject()
                .put("id", record.id)
                .put("finishedAt", record.finishedAtMillis)
                .put("playerCards", JSONArray(record.playerCards))
                .put("opponentCards", JSONArray(record.opponentCards))
                .put("outcome", record.outcome.name)
                .put("turns", record.turns)
                .put("rarityMatched", record.rarityMatched))
        }
        val stats = history.stats
        val json = JSONObject()
            .put("version", 1)
            .put("records", records)
            .put("ids", JSONArray(history.recordedIds.toList()))
            .put("stats", JSONObject()
                .put("wins", stats.wins)
                .put("losses", stats.losses)
                .put("turns", stats.totalTurns)
                .put("xp", stats.totalXp))
        editor.putString(store.key(username, "battle_history"), json.toString())
    }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}
