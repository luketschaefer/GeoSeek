package com.example.geoseek.screens

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.geoseek.data.AuthResult
import com.example.geoseek.data.AuthStore
import com.example.geoseek.data.BattleRecord
import com.example.geoseek.data.ProgressStore
import com.example.geoseek.engine.DuelOutcome
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1800dp-xxhdpi")
class BattleHistoryUiTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("geoseek_auth", Context.MODE_PRIVATE)

    @Before fun setUp() { prefs.edit().clear().commit() }
    @After fun cleanUp() { prefs.edit().clear().commit() }

    private fun player() = (AuthStore(context).signUp("History", "secret", "secret") as AuthResult.Success).player
    private fun text(value: String) = compose.onAllNodesWithText(value).onFirst()

    @Test fun oldAccountShowsEmptyHistoryWithoutLosingProgress() {
        val player = player()
        compose.setContent { BattleHistoryScreen(player, onBack = {}) }
        text("No battles recorded yet").assertIsDisplayed()
        text("0% win rate").assertIsDisplayed()
    }

    @Test fun savedBattleExpandsToShowBothDecks() {
        val record = BattleRecord("result", 1000L, listOf("Chair", "Chair"),
            listOf("Plant", "Laptop"), DuelOutcome.VICTORY, 5, true)
        val updated = ProgressStore(context).recordBattle(player(), record)
        compose.setContent { BattleHistoryScreen(updated, onBack = {}) }
        text("Victory").assertIsDisplayed()
        text("View details").performScrollTo().performClick()
        text("Your deck").performScrollTo().assertIsDisplayed()
        text("1. Chair").performScrollTo().assertIsDisplayed()
        text("2. Chair").performScrollTo().assertIsDisplayed()
        text("1. Plant").performScrollTo().assertIsDisplayed()
        text("2. Laptop").performScrollTo().assertIsDisplayed()
    }

    @Test fun profileShowsSavedRecordAndOpensHistory() {
        val record = BattleRecord("result", 1000L, listOf("Chair"),
            listOf("Plant"), DuelOutcome.DEFEAT, 3, false)
        val updated = ProgressStore(context).recordBattle(player(), record)
        var opened = false
        compose.setContent {
            ProfileScreen(updated, onBack = {}, onSignOut = {}, onHuntHistory = {},
                onBattleHistory = { opened = true })
        }
        text("BATTLE LOSSES").performScrollTo().assertIsDisplayed()
        text("Battle History").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
