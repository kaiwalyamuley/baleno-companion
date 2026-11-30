package com.baleno.companion.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import com.baleno.companion.ui.theme.LocalPalette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baleno.companion.BalenoApp
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.TrackingService
import com.baleno.companion.ui.theme.Accent
import com.baleno.companion.ui.theme.AccentBrush
import com.baleno.companion.ui.theme.BalenoTheme
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.Muted
import com.baleno.companion.util.Perms
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startTrackingIfAllowed() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { AppRoot() }

        val needed = buildList {
            if (!Perms.hasLocation(this@MainActivity)) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= 33 && !Perms.hasNotifications(this@MainActivity)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    /** Home key while this app is the home screen (singleTask): jump back to the Home dashboard. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(android.content.Intent.CATEGORY_HOME) || intent.action == android.content.Intent.ACTION_MAIN) {
            HomeNav.requests.value++
        }
    }

    override fun onResume() {
        super.onResume()
        // Starting from the foreground is the most reliable path on every Android version.
        startTrackingIfAllowed()
    }

    private fun startTrackingIfAllowed() {
        if (BalenoApp.repo.prefs.current.autoStart) TrackingService.start(this)
    }
}

/** Lets Settings replay the welcome animation; also remembers it already ran this boot. */
object Welcome {
    var shownThisProcess = false
    val replay = MutableStateFlow(0)
}

/** Each Home-key press bumps this; the UI switches to the Home tab. */
object HomeNav {
    val requests = MutableStateFlow(0)
}

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Map("Map", Icons.Filled.Map),
    Music("Music", Icons.Filled.MusicNote),
    Trips("Trips", Icons.Filled.DirectionsCar),
    Service("Service", Icons.Filled.Build),
    Fuel("Fuel", Icons.Filled.LocalGasStation),
    Apps("Apps", Icons.Filled.Apps),
    Settings("Settings", Icons.Filled.Settings),
}

@Composable
fun AppRoot() {
    val settings by BalenoApp.repo.settings.collectAsState()
    val now by rememberNow(30_000)
    val gps by com.baleno.companion.tracking.Gps.health.collectAsState()
    // Re-evaluated every 30 s and when the location becomes known (for real sunrise/sunset).
    val dark = when (settings.themeMode) {
        "day" -> false
        "night" -> true
        else -> remember(now, gps.lat != null) { !com.baleno.companion.util.DayNight.isDay(now) }
    }
    BalenoTheme(dark = dark) { AppContent(settings) }
}

@Composable
private fun AppContent(settings: com.baleno.companion.data.Settings) {
    val live by Live.status.collectAsState()
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var showWelcome by remember {
        val show = !Welcome.shownThisProcess && settings.welcomeAnimation
        Welcome.shownThisProcess = true
        mutableStateOf(show)
    }
    val replay by Welcome.replay.collectAsState()
    LaunchedEffect(replay) { if (replay > 0) showWelcome = true }
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    val driving = rememberDrivingMode(live, settings.drivingMode)

    // Goodbye card: a minute parked at the end of a real drive (> 1 km); hides when you move off.
    var showGoodbye by remember { mutableStateOf(false) }
    var dismissedTrip by remember { mutableStateOf<Long?>(null) }
    val parked = live.tripId != null && live.gpsFix && live.speedKmh < 2 && live.tripDistanceM > 1_000 &&
        settings.goodbyeCard && dismissedTrip != live.tripId
    LaunchedEffect(parked) {
        showGoodbye = false
        if (parked) { kotlinx.coroutines.delay(60_000); showGoodbye = true }
    }
    val homeRequests by HomeNav.requests.collectAsState()
    LaunchedEffect(homeRequests) { if (homeRequests > 0) tab = Tab.Home }

    Box(Modifier.fillMaxSize()) {
        // Ambient light turns red while over the speed limit.
        // Ambient lighting sync: red when speeding; in "drive" mode amber when driving sportily,
        // calm blue when cruising; in "music" mode it breathes while music plays.
        var sporty by remember { mutableStateOf(false) }
        val sportyNow = kotlin.math.abs(live.accelMs2) > 1.6 || live.speedKmh > 95
        LaunchedEffect(sportyNow) {
            if (sportyNow) sporty = true else { kotlinx.coroutines.delay(8_000); sporty = false }
        }
        val target = when {
            live.overspeed -> Bad
            settings.ambientMode != "drive" -> Accent
            sporty -> Color(0xFFFFA43A)
            live.gpsFix && live.speedKmh > 15 -> Color(0xFF3B82F6)
            else -> Accent
        }
        val ambient by animateColorAsState(target, tween(1200), label = "ambient")
        val musicActive = settings.ambientMode == "music" && rememberMusicActive()
        AmbientBackground(ambient, pulse = musicActive)

        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxHeight().width(92.dp).background(LocalPalette.current.rail).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Tab.entries.forEach { t -> RailItem(t, selected = tab == t) { tab = t } }
            }
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 14 }) togetherWith fadeOut(tween(140))
                },
                label = "tab",
                modifier = Modifier.weight(1f).fillMaxHeight().padding(16.dp),
            ) { t ->
                when (t) {
                    Tab.Home -> if (settings.dashboardStyle == "cockpit") {
                        CockpitHome()
                    } else if (driving) {
                        if (settings.drivingView == "cockpit") CockpitHome() else DrivingHome()
                    } else if (settings.dashboardStyle == "detailed") {
                        HomeScreen(onOpenMap = { tab = Tab.Map })
                    } else {
                        MinimalHome(onOpenMap = { tab = Tab.Map }, onOpenMusic = { tab = Tab.Music })
                    }
                    Tab.Map -> MapScreen()
                    Tab.Music -> MusicScreen()
                    Tab.Trips -> TripsScreen()
                    Tab.Service -> MaintenanceScreen()
                    Tab.Fuel -> FuelScreen()
                    Tab.Apps -> AppsScreen()
                    Tab.Settings -> SettingsScreen()
                }
            }
        }

        if (showGoodbye && !showWelcome) GoodbyeOverlay { dismissedTrip = live.tripId; showGoodbye = false }

        if (showWelcome) {
            WelcomeOverlay(Color(settings.carColor), greeting(System.currentTimeMillis(), settings.driverName)) {
                showWelcome = false
            }
        }
    }
}

@Composable
private fun RailItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val tint by animateColorAsState(if (selected) p.text else p.muted, tween(250), label = "railTint")
    val bar by animateFloatAsState(if (selected) 1f else 0f, tween(300), label = "railBar")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(4.dp).height((34 * bar).dp).clip(RoundedCornerShape(2.dp)).background(AccentBrush).alpha(bar)
        )
        Column(
            Modifier
                .padding(start = 6.dp)
                .width(74.dp)
                .pressable(onClick)
                .clip(RoundedCornerShape(16.dp))
                .background(p.chip.copy(alpha = p.chip.alpha * 1.5f * bar))
                .padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(1.dp))
            Text(tab.label, fontSize = 13.sp, color = tint, fontFamily = com.baleno.companion.ui.theme.Rajdhani, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
    }
}
