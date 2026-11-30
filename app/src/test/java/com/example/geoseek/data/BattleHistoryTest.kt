package com.example.geoseek.data

import android.content.Context
import com.example.geoseek.engine.DuelCard
import com.example.geoseek.engine.DuelOutcome
import com.example.geoseek.engine.DuelState
import com.example.geoseek.models.CardType
import com.example.geoseek.models.GameObject
import com.example.geoseek.models.Rarity
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class BattleHistoryTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("geoseek_auth", Context.MODE_PRIVATE)
    private lateinit var player: Player
    private lateinit var progress: ProgressStore

    @Before fun setUp() {
        prefs.edit().clear().commit()
        player = (AuthStore(context).signUp("Battler", "secret", "secret") as AuthResult.Success).player
        progress = ProgressStore(context)
    }

    @After fun cleanUp() { prefs.edit().clear().commit() }

    private fun record(id: String = "battle-1", win: Boolean = true) = BattleRecord(
        id = id, finishedAtMillis = 1000L,
        playerCards = listOf("Chair", "Chair"), opponentCards = listOf("Plant", "Laptop"),
        outcome = if (win) DuelOutcome.VICTORY else DuelOutcome.DEFEAT,
        turns = 4, rarityMatched = true,
    )

    @Test fun existingPlayersStartWithEmptyBattleStats() {
        assertEquals(BattleStats(), player.battleStats)
        assertTrue(BattleHistoryStore(context).load(player.username).records.isEmpty())
        assertEquals(0, player.battleStats.winPercent)
    }

    @Test fun victorySavesResultAndAwardsXpWithoutChangingCollectionOrHunts() {
        val updated = progress.recordBattle(player, record())
        assertEquals(20, updated.xp)
        assertEquals(1, updated.battleStats.wins)
        assertEquals(0, updated.battleStats.losses)
        assertEquals(player.binder, updated.binder)
        assertEquals(player.daily, updated.daily)
        assertEquals(player.huntsPlayed, updated.huntsPlayed)
        assertEquals(record(), BattleHistoryStore(context).load(player.username).records.single())
    }

    @Test fun defeatIsRecordedAndReloadedAfterStoreRecreation() {
        progress.recordBattle(player, record(win = false))
        val loaded = AuthStore(context).currentPlayer()!!
        assertEquals(5, loaded.xp)
        assertEquals(1, loaded.battleStats.losses)
        assertEquals(0, loaded.battleStats.wins)
        assertEquals(4L, loaded.battleStats.totalTurns)
        assertEquals(5L, loaded.battleStats.totalXp)
    }

    @Test fun duplicateResultNeverAwardsXpOrUpdatesStatsTwice() {
        progress.recordBattle(player, record())
        val again = ProgressStore(context).recordBattle(player, record())
        assertEquals(20, again.xp)
        assertEquals(1, again.battleStats.played)
        assertEquals(1, BattleHistoryStore(context).load(player.username).records.size)
    }

    @Test fun newBattleUsesFreshXpInsteadOfStaleScreenSnapshot() {
        progress.collect(player, GameObject("Chair", Rarity.COMMON, 10), xpEarned = 100)
        progress.recordBattle(player, record("one"))
        val updated = progress.recordBattle(player, record("two", win = false))
        assertEquals(125, updated.xp)
        assertEquals(setOf("Chair"), updated.cards)
        assertEquals(50, updated.battleStats.winPercent)
    }

    @Test fun historyPruningKeepsLifetimeStatsAndOldDuplicateProtection() {
        repeat(BattleHistory.LIMIT + 2) { progress.recordBattle(player, record("battle-$it")) }
        val history = BattleHistoryStore(context).load(player.username)
        assertEquals(50, history.records.size)
        assertEquals("battle-51", history.records.first().id)
        assertEquals(52, history.stats.wins)
        assertTrue(history.recordedIds.contains("battle-0"))
        val replay = progress.recordBattle(player, record("battle-0"))
        assertEquals(1040, replay.xp)
        assertEquals(52, replay.battleStats.played)
    }

    @Test fun battlesAreIsolatedBetweenAccounts() {
        progress.recordBattle(player, record())
        val other = (AuthStore(context).signUp("Other", "secret", "secret") as AuthResult.Success).player
        assertEquals(BattleStats(), other.battleStats)
        assertTrue(BattleHistoryStore(context).load(other.username).records.isEmpty())
        val updated = progress.recordBattle(other, record())
        assertEquals(20, updated.xp)
        assertEquals(1, updated.battleStats.wins)
    }

    @Test fun rematchWithNewIdCountsAsAnotherBattle() {
        progress.recordBattle(player, record("first"))
        val updated = progress.recordBattle(player, record("rematch"))
        assertEquals(2, updated.battleStats.wins)
        assertEquals(40, updated.xp)
    }

    @Test fun corruptHistoryDoesNotCrashAccountLoading() {
        prefs.edit().putString("user.battler.battle_history", "invalid JSON").commit()
        assertEquals(BattleStats(), AuthStore(context).currentPlayer()!!.battleStats)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unfinishedBattleCannotBecomeAResult() {
        val card = DuelCard("Chair", 60, 15, CardType.HOUSEHOLD)
        BattleRecord.from("unfinished", DuelState(listOf(card), listOf(card)), true)
    }

    @Test fun completedStateRecordsActualCardsAndTurnCount() {
        val playerCard = DuelCard("Chair", 60, 60, CardType.MISC)
        val rivalCard = DuelCard("Lamp", 60, 15, CardType.MISC)
        val completed = DuelState(listOf(playerCard), listOf(rivalCard)).play()
        val saved = BattleRecord.from("complete", completed, false, now = 5000L)
        assertEquals(1, saved.turns)
        assertEquals(listOf("Chair"), saved.playerCards)
        assertEquals(listOf("Lamp"), saved.opponentCards)
        assertFalse(saved.rarityMatched)
        assertEquals(5000L, saved.finishedAtMillis)
    }
}
