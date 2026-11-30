package com.example.geoseek.data

import com.example.geoseek.engine.DuelOutcome
import com.example.geoseek.engine.DuelState

/** A snapshot of a completed duel. Duplicate card names represent separate deck slots. */
data class BattleRecord(
    val id: String,
    val finishedAtMillis: Long,
    val playerCards: List<String>,
    val opponentCards: List<String>,
    val outcome: DuelOutcome,
    val turns: Int,
    val rarityMatched: Boolean,
) {
    init {
        require(id.isNotBlank())
        require(finishedAtMillis >= 0)
        require(playerCards.isNotEmpty() && playerCards.all { it.isNotBlank() })
        require(opponentCards.isNotEmpty() && opponentCards.all { it.isNotBlank() })
        require(outcome != DuelOutcome.IN_PROGRESS)
        require(turns > 0)
    }

    val xpEarned: Int get() = if (outcome == DuelOutcome.VICTORY) 20 else 5

    companion object {
        fun from(id: String, state: DuelState, rarityMatched: Boolean, now: Long = System.currentTimeMillis()): BattleRecord {
            require(state.finished && !state.awaitingOpponent) { "Only completed turns can be recorded." }
            return BattleRecord(
                id, now, state.playerDeck.map { it.name }, state.rivalDeck.map { it.name },
                state.outcome, state.turn - 1, rarityMatched,
            )
        }
    }
}

data class BattleStats(
    val wins: Int = 0,
    val losses: Int = 0,
    val totalTurns: Long = 0L,
    val totalXp: Long = 0L,
) {
    val played: Int get() = wins + losses
    val winPercent: Int get() = if (played == 0) 0 else (wins * 100L / played).toInt()
}

data class BattleHistory(
    val records: List<BattleRecord> = emptyList(),
    val stats: BattleStats = BattleStats(),
    val recordedIds: Set<String> = emptySet(),
) {
    fun adding(record: BattleRecord): BattleHistory {
        if (record.id in recordedIds) return this
        return BattleHistory(
            records = (listOf(record) + records).take(LIMIT),
            stats = BattleStats(
                wins = stats.wins + if (record.outcome == DuelOutcome.VICTORY) 1 else 0,
                losses = stats.losses + if (record.outcome == DuelOutcome.DEFEAT) 1 else 0,
                totalTurns = stats.totalTurns + record.turns,
                totalXp = stats.totalXp + record.xpEarned,
            ),
            // Keep identifiers even when details age out, preventing old result replay.
            recordedIds = recordedIds + record.id,
        )
    }

    companion object {
        const val LIMIT = 50
    }
}
