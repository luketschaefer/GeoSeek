package com.example.geoseek.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.geoseek.data.BattleHistoryStore
import com.example.geoseek.data.Player
import com.example.geoseek.engine.DuelOutcome
import java.text.DateFormat
import java.util.Date

/** Read-only results: expanding a record never triggers rewards or changes progress. */
@Composable
fun BattleHistoryScreen(player: Player, onBack: () -> Unit) {
    val context = LocalContext.current
    val history = remember(context, player.username, player.battleStats) {
        BattleHistoryStore(context).load(player.username)
    }
    var expandedId by rememberSaveable(player.username) { mutableStateOf<String?>(null) }
    val accent = GeoColors.Danger

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader("Battle History", "Your completed card duels.", accent, onBack, Icons.Versus)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatSlot("Wins", history.stats.wins.toString(), Icons.Trophy, GeoColors.Gold, Modifier.weight(1f))
                StatSlot("Losses", history.stats.losses.toString(), Icons.Versus, accent, Modifier.weight(1f))
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedText("${history.stats.winPercent}% win rate", GeoType.Heading)
                    Text("${history.stats.played} battles • ${history.stats.totalTurns} turns",
                        style = GeoType.Body, color = GeoColors.TextSoft)
                    Text("${history.stats.totalXp} battle XP earned",
                        style = GeoType.Label, color = GeoColors.Gold)
                    Text("Latest 50 results shown. Lifetime totals include all completed battles.",
                        style = GeoType.Caption, color = GeoColors.TextMuted)
                }
            }
        }
        if (history.records.isEmpty()) {
            item {
                Panel(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedText("No battles recorded yet", GeoType.Heading)
                        Text("Finish a Versus battle to save your first result. Earlier battles cannot be recovered.",
                            style = GeoType.Body, color = GeoColors.TextSoft)
                    }
                }
            }
        }
        items(history.records, key = { it.id }) { record ->
            val expanded = expandedId == record.id
            val won = record.outcome == DuelOutcome.VICTORY
            Panel(Modifier.fillMaxWidth().testTag("battle-${record.id}")) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedText(if (won) "Victory" else "Defeat", GeoType.Heading,
                        color = if (won) GeoColors.Gold else accent)
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(record.finishedAtMillis)),
                        style = GeoType.Caption, color = GeoColors.TextSoft,
                    )
                    Text("${record.turns} turns • +${record.xpEarned} XP", style = GeoType.Label, color = GeoColors.Success)
                    PixelButton(
                        if (expanded) "Hide details" else "View details",
                        { expandedId = if (expanded) null else record.id },
                        Modifier.fillMaxWidth(), color = accent,
                    )
                    if (expanded) {
                        OutlinedText("Your deck", GeoType.Heading)
                        record.playerCards.forEachIndexed { index, name ->
                            Text("${index + 1}. $name", style = GeoType.Body, color = GeoColors.TextSoft)
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedText("Opponent deck", GeoType.Heading)
                        record.opponentCards.forEachIndexed { index, name ->
                            Text("${index + 1}. $name", style = GeoType.Body, color = GeoColors.TextSoft)
                        }
                        Text(if (record.rarityMatched) "Rarity-matched opponent" else "Random-rarity opponent",
                            style = GeoType.Caption, color = GeoColors.TextMuted)
                    }
                }
            }
        }
    }
}
