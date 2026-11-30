// The app shell: splash, then sign in or the main menu, all over one shared pixel world.
// The main menu is a hub; each mode opens from it, and the world travels to that mode's biome.
// Call GeoSeekRoot() from MainActivity's setContent.
package com.example.geoseek.screens

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.geoseek.data.BattleRecord
import com.example.geoseek.data.AuthStore
import com.example.geoseek.data.Player
import com.example.geoseek.data.PlayerPrefs
import com.example.geoseek.data.ProgressStore
import com.example.geoseek.data.levelInfo
import com.example.geoseek.engine.GameScoreResult
import com.example.geoseek.engine.HuntRound
import com.example.geoseek.models.GameObject
import kotlinx.coroutines.delay

enum class Destination(val scene: Scene) {
    Home(Scenes.Home),
    Hunt(Scenes.Hunt),
    Explore(Scenes.Explore),
    Collection(Scenes.Collection),
    Versus(Scenes.Hunt.copy(accent = DarkGeoColorScheme.danger)),
    Profile(Scenes.Profile),
    HuntHistory(Scenes.Profile),
    BattleHistory(Scenes.Profile),
}

private enum class Stage { Splash, Auth, Main }

@Composable
fun GeoSeekRoot() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val store = remember { AuthStore(context) }
    val progress = remember { ProgressStore(context) }
    val playerPrefs = remember { PlayerPrefs.from(context) }

    var isDarkMode by remember { mutableStateOf(playerPrefs.isDarkMode()) }
    var showSettingsOverlay by remember { mutableStateOf(false) }

    var player by remember { mutableStateOf(store.currentPlayer()) }
    var levelUpToShow by remember { mutableStateOf<Int?>(null) }
    var splashDone by rememberSaveable { mutableStateOf(value = false) }
    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    var immersive by remember { mutableStateOf(value = false) }
    // Keeps the menu drawn while it animates out after signing out.
    var lastPlayer by remember { mutableStateOf(player) }
    if (player != null) lastPlayer = player

    fun updatePlayer(updated: Player) {
        val oldLevel = player?.levelInfo?.level ?: 1
        val newLevel = updated.levelInfo.level
        if (newLevel > oldLevel) {
            levelUpToShow = newLevel
        }
        player = updated
    }

    // Reload the player when coming back to the app or the menu, so daily progress and the quest roll over
    // at midnight instead of carrying yesterday's over until the next sign-in.
    fun refreshPlayer() {
        if (player != null) player = store.currentPlayer() ?: player
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPlayer()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(destination) { if (destination == Destination.Home) refreshPlayer() }

    // Draw behind the system bars with light icons, whatever the window theme says.
    LaunchedEffect(activity) {
        (activity as? ComponentActivity)?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
    }

    val stage = when {
        !splashDone -> Stage.Splash
        player == null -> Stage.Auth
        else -> Stage.Main
    }
    val scene = if (stage == Stage.Main) destination.scene else Scenes.Title

    GeoTheme(isDarkMode = isDarkMode) {
        Box(Modifier.fillMaxSize().background(GeoColors.Night)) {
            WorldBackground(scene, Modifier.fillMaxSize(), dim = if (immersive) 0.5f else 0f)

        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                (fadeIn(tween(600, delayMillis = 200)) + scaleIn(tween(700, delayMillis = 200), initialScale = 0.92f)) togetherWith
                    (fadeOut(tween(300)) + scaleOut(tween(400), targetScale = 1.08f))
            },
            label = "stage",
        ) { s ->
            when (s) {
                Stage.Splash -> Splash(player) { splashDone = true }
                Stage.Auth -> AuthScreen(store, onAuthenticated = {
                    destination = Destination.Home
                    player = it
                })
                Stage.Main -> lastPlayer?.let { current ->
                    MainContent(
                        player = current,
                        destination = destination,
                        onNavigate = { destination = it },
                        onImmersiveChange = { immersive = it },
                        onHuntFinished = { round, res -> updatePlayer(progress.recordHunt(current, round, res)) },
                        onBattleFinished = { record -> updatePlayer(progress.recordBattle(current, record)) },
                        onCollect = { obj, xpEarned -> updatePlayer(progress.collect(current, obj, xpEarned)) },
                        onClaimQuest = { reward -> updatePlayer(progress.claimQuest(current, reward)) },
                        onSignOut = {
                            store.signOut()
                            immersive = false
                            player = null
                        },
                    )
                }
            }
        }
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(600, delayMillis = 200)) + scaleIn(tween(700, delayMillis = 200), initialScale = 0.92f)) togetherWith
                        (fadeOut(tween(300)) + scaleOut(tween(400), targetScale = 1.08f))
                },
                label = "stage",
            ) { s ->
                when (s) {
                    Stage.Splash -> Splash(player) { splashDone = true }
                    Stage.Auth -> AuthScreen(store, onAuthenticated = {
                        destination = Destination.Home
                        player = it
                    })
                    Stage.Main -> lastPlayer?.let { current ->
                        MainContent(
                            player = current,
                            destination = destination,
                            onNavigate = { destination = it },
                            onImmersiveChange = { immersive = it },
                            onOpenSettings = { showSettingsOverlay = true },
                            onHuntFinished = { round, res -> updatePlayer(progress.recordHunt(current, round, res)) },
                            onCollect = { obj, xpEarned -> updatePlayer(progress.collect(current, obj, xpEarned)) },
                            onClaimQuest = { reward -> updatePlayer(progress.claimQuest(current, reward)) },
                            onSignOut = {
                                store.signOut()
                                immersive = false
                                player = null
                            },
                        )
                    }
                }
            }

            levelUpToShow?.let { lvl ->
                lastPlayer?.let { p ->
                    LevelUpOverlay(
                        level = lvl,
                        username = p.username,
                        onDismiss = { levelUpToShow = null },
                    )
                }
            }

            if (showSettingsOverlay) {
                SettingsOverlay(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = { enabled ->
                        isDarkMode = enabled
                        playerPrefs.setDarkMode(enabled)
                    },
                    onDismiss = { showSettingsOverlay = false },
                )
            }
        }
    }
}

@Composable
private fun Splash(player: Player?, onFinished: () -> Unit) {
    var started by remember { mutableStateOf(value = false) }
    var dots by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        started = true
        repeat(6) {
            delay(280L)
            dots = (dots + 1) % 4
        }
        onFinished()
    }
    val drop by animateFloatAsState(if (started) 1f else 0f, spring(0.45f, Spring.StiffnessLow), label = "drop")
    val sub by animateFloatAsState(if (started) 1f else 0f, tween(500, delayMillis = 500), label = "sub")

    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GeoLogo(Modifier.graphicsLayer {
            translationY = (1f - drop) * -260.dp.toPx()
            alpha = drop.coerceIn(0f, 1f)
        })
        Spacer(Modifier.height(18.dp))
        OutlinedText(
            if (player != null) "Welcome back, ${player.username}" + ".".repeat(dots) else "Generating world" + ".".repeat(dots),
            GeoType.Heading,
            Modifier.graphicsLayer { alpha = sub },
            color = GeoColors.TextSoft,
        )
    }
}

@Composable
private fun MainContent(
    player: Player,
    destination: Destination,
    onNavigate: (Destination) -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onHuntFinished: (round: HuntRound, result: GameScoreResult) -> Unit,
    onBattleFinished: (BattleRecord) -> Unit,
    onCollect: (GameObject, Int?) -> Unit,
    onClaimQuest: (Int) -> Unit,
    onSignOut: () -> Unit,
) {
    val goHome = { onNavigate(Destination.Home) }
    BackHandler(enabled = destination != Destination.Home) {
        onImmersiveChange(false)
        if (destination == Destination.HuntHistory || destination == Destination.BattleHistory) onNavigate(Destination.Profile) else goHome()
    }

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            // Into a mode, the menu slides off to the left as the world travels right; back out, the reverse.
            val dir = if (targetState == Destination.Home) -1 else 1
            (fadeIn(tween(420, delayMillis = 160)) + slideInHorizontally(tween(560, delayMillis = 80)) { (it / 3) * dir }) togetherWith
                (fadeOut(tween(420)) + slideOutHorizontally(tween(420)) { (-it / 3) * dir })
        },
        label = "destination",
    ) { d ->
        when (d) {
            Destination.Home -> HomeScreen(
                player = player,
                onOpen = onNavigate,
                onClaimQuest = onClaimQuest,
                onOpenSettings = onOpenSettings,
            )
            Destination.Hunt -> HuntScreen(
                player = player,
                onBack = goHome,
                onImmersiveChange = onImmersiveChange,
                onHuntFinished = onHuntFinished,
            )
            Destination.Explore -> ExploreScreen(player, onBack = goHome, onCollect = onCollect)
            Destination.Collection -> CollectionScreen(player, onBack = goHome)
            Destination.Versus -> VersusScreen(player, onBack = goHome, onFindCards = { onNavigate(Destination.Explore) }, onBattleFinished = onBattleFinished)
            Destination.Profile -> ProfileScreen(player, onBack = goHome, onSignOut = onSignOut,
                onHuntHistory = { onNavigate(Destination.HuntHistory) },
                onBattleHistory = { onNavigate(Destination.BattleHistory) })
            Destination.BattleHistory -> BattleHistoryScreen(player, onBack = { onNavigate(Destination.Profile) })
            Destination.HuntHistory -> HuntHistoryScreen(player, onBack = { onNavigate(Destination.Profile) })
        }
    }
}
