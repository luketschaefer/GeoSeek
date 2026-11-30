package com.example.geoseek.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.Text
import com.example.geoseek.data.BattleRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import com.example.geoseek.data.CardRecord
import com.example.geoseek.data.DailyProgress
import com.example.geoseek.data.Player
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1800dp-xxhdpi")
class VersusDeckUiTest {
    @get:Rule
    val compose = createComposeRule()

    private fun player(vararg cardNames: String) = Player(
        username = "Versus tester",
        joinedAtMillis = 0L,
        xp = 0,
        huntsPlayed = 0,
        bestScore = 0,
        binder = cardNames.associateWith { CardRecord(1, 0L) },
        daily = DailyProgress(),
        questClaimedToday = false,
    )

    private fun text(value: String) = compose.onAllNodesWithText(value).onFirst()

    private fun finishAnimatedTurn() {
        // Advance Compose's virtual clock through the action, pause, and counterattack.
        compose.mainClock.advanceTimeBy(3_000L)
        compose.waitForIdle()
    }

    @Test
    fun rarityToggleControlsOpponentGenerationMode() {
        compose.setContent {
            VersusScreen(player("Chair"), onBack = {}, onFindCards = {})
        }

        val rarityToggle = compose.onNodeWithContentDescription("Match Opponent Rarity")
        rarityToggle.assertIsOn()
        rarityToggle.performClick()
        rarityToggle.assertIsOff()

        text("Chair").performClick()
        text("Choose both cards below").assertIsNotEnabled()
        text("Chair").performClick()
        text("Start Battle").performClick()

        text("Local practice • Random-rarity rival").assertIsDisplayed()
    }

    @Test
    fun duplicateDeckCanSwapAndSwapDisablesAfterBenchKnockout() {
        compose.setContent {
            VersusScreen(player("AirPods"), onBack = {}, onFindCards = {})
        }

        text("Choose both cards below").assertIsNotEnabled()
        text("AirPods").performClick()
        text("AirPods").performClick()
        text("Start Battle").performClick()

        text("Local practice • Rarity-matched rival").assertIsDisplayed()
        text("Tech").assertIsDisplayed()
        text("YOUR BENCH").assertIsDisplayed()
        text("OPPONENT BENCH").assertIsDisplayed()
        text("Swap").performClick()
        finishAnimatedTurn()
        compose.onAllNodesWithText("Swapped to AirPods!", substring = true).onFirst().assertIsDisplayed()

        repeat(3) {
            text("Attack").performClick()
            finishAnimatedTurn()
        }

        text("KO").assertIsDisplayed()
        text("Swap").assertIsNotEnabled()
    }

    @Test
    fun swappingToDifferentCardUpdatesCombatSummary() {
        compose.setContent {
            VersusScreen(player("Chair", "Plant"), onBack = {}, onFindCards = {})
        }

        text("Chair").performClick()
        text("Plant").performClick()
        text("Start Battle").performClick()
        text("Swap").performClick()
        finishAnimatedTurn()

        compose.onAllNodesWithText("Swapped to Plant!", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun completedBattleReportsOnceAndRematchGetsANewId() {
        val results = mutableListOf<BattleRecord>()
        val revision = mutableStateOf(0)
        compose.setContent {
            Text("Revision ${revision.value}")
            VersusScreen(player("Chair"), onBack = {}, onFindCards = {},
                onBattleFinished = { results += it })
        }
        text("Chair").performClick()
        text("Chair").performClick()
        text("Start Battle").performClick()

        fun finishBattle() {
            repeat(40) {
                if (compose.onAllNodesWithText("Rematch").fetchSemanticsNodes().isNotEmpty()) return
                text("Attack").performScrollTo().performClick()
                finishAnimatedTurn()
            }
            throw AssertionError("Battle did not finish within 40 turns")
        }

        finishBattle()
        compose.runOnIdle {
            assertEquals(1, results.size)
            revision.value++
        }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(1, results.size) }
        text("Rematch").performScrollTo().performClick()
        finishBattle()
        compose.runOnIdle {
            assertEquals(2, results.size)
            assertNotEquals(results[0].id, results[1].id)
        }
    }

    @Test
    fun emptyCollectionShowsPromptToFindCards() {
        compose.setContent {
            VersusScreen(player(), onBack = {}, onFindCards = {})
        }

        text("Find an object in Free Look to unlock a card. You can use that card in both deck slots.")
            .assertIsDisplayed()
        text("Find cards").assertIsDisplayed()
    }
}
