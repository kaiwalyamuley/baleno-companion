package com.baleno.companion.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.DueLevel
import com.baleno.companion.data.Repository
import com.baleno.companion.data.distanceKm
import com.baleno.companion.data.due
import com.baleno.companion.media.NowPlaying
import com.baleno.companion.tracking.Gps
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.driveScore
import com.baleno.companion.ui.theme.AccentBrush
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.LocalPalette
import com.baleno.companion.ui.theme.Muted
import com.baleno.companion.ui.theme.Rajdhani
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.Fmt
import java.util.Calendar

/** Calm, glanceable Home: speed on the left; time, music and four shortcuts on the right. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinimalHome(onOpenMap: () -> Unit, onOpenMusic: () -> Unit) {
    val context = LocalContext.current
    val repo = BalenoApp.repo
    val live by Live.status.collectAsState()
    val gps by Gps.health.collectAsState()
    val settings by repo.settings.collectAsState()
    val items by repo.maintenance.collectAsState(initial = emptyList())
    val trips by repo.trips.collectAsState(initial = emptyList())
    val now by rememberNow()
    val hasPermission = rememberLocationPermission()
    var showGpsHelp by remember { mutableStateOf(false) }
    val gpsUi = gpsStatus(gps, live, hasPermission)
    val music = rememberMusicUi()
    val odo = Repository.odometerKm(settings)

    LaunchedEffect(Unit) { NowPlaying.start(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { NowPlaying.start(context) }

    val dayStart = remember(now / 60_000) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    // True after ~60 s standing still with a fix during a trip (likely parking, not a signal).
    var stoppedLong by remember { mutableStateOf(false) }
    val stopped = live.tripId != null && live.gpsFix && live.speedKmh < 2
    LaunchedEffect(stopped) {
        stoppedLong = false
        if (stopped) { kotlinx.coroutines.delay(60_000); stoppedLong = true }
    }
    val todayKm = trips.filter { it.startTime >= dayStart }.sumOf { it.distanceKm }

    Row(Modifier.fillMaxSize()) {
        // ── Speed ──
        Column(
            Modifier.weight(1f).fillMaxHeight().entrance(0),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Speedometer(
                speedKmh = live.speedKmh,
                hasFix = live.gpsFix,
                limitKmh = settings.speedLimitKmh,
                overspeed = live.overspeed,
                minimal = true,
                modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp),
            )
            Row(
                Modifier.pressable { showGpsHelp = true }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(gpsUi.level.color()))
                Spacer(Modifier.width(8.dp))
                Text(gpsUi.text, style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1)
            }
            Text(
                if (live.tripId != null) "On trip · ${Fmt.km(live.tripDistanceM)}" else "Today · ${Fmt.num(todayKm)} km",
                style = MaterialTheme.typography.labelLarge, color = Muted,
            )
            if (live.tripId != null && live.tripDistanceM > 500) {
                Spacer(Modifier.height(6.dp))
                ScoreChip(live.driveScore)
            }
        }

        // ── Time, music, shortcuts ──
        Column(
            Modifier.weight(1.05f).fillMaxHeight().padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.entrance(1)) {
                DashboardClock(now, compact = false)
                Spacer(Modifier.height(10.dp))
                Text(
                    "${Fmt.date(now).uppercase()}  ·  ${greeting(now, settings.driverName)}",
                    fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.sp,
                    color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                WeatherChip()
            }

            RoadAlertBanner(live.roadAlert)

            // Stopped for a minute during a trip: offer the parking QR for your phone.
            val gpsLat = gps.lat
            val gpsLon = gps.lon
            if (stoppedLong && gpsLat != null && gpsLon != null) {
                ParkingCard(gpsLat, gpsLon, "Parking here?", Modifier.fillMaxWidth(), qr = 76.dp)
            } else
            // Glance tiles: odometer, today / this trip, next service (turns amber when due)
            Row(Modifier.fillMaxWidth().entrance(2), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlanceTile("ODOMETER", "${Fmt.num(odo, 0)}", "km", Modifier.weight(1f))
                if (live.tripId != null) {
                    GlanceTile("THIS TRIP", Fmt.num(live.tripDistanceM / 1000.0), "km", Modifier.weight(1f))
                } else {
                    GlanceTile("TODAY", Fmt.num(todayKm), "km", Modifier.weight(1f))
                }
                val next = remember(items, odo, now / 60_000) {
                    items.map { it to it.due(odo, now) }.filter { it.second.level != DueLevel.UNKNOWN }
                        .minByOrNull { (_, d) -> minOf(d.daysLeft?.toDouble() ?: 1e9, (d.kmLeft ?: 1e9) / 40.0) }
                }
                GlanceTile(
                    "NEXT SERVICE",
                    next?.second?.let { d ->
                        val days = d.daysLeft
                        val km = d.kmLeft
                        when {
                            days != null && (km == null || days * 40 < km) -> if (days < 0) "${-days}d late" else "${days}d"
                            km != null -> if (km < 0) "${Fmt.num(-km, 0)} late" else "${Fmt.num(km, 0)} km"
                            else -> "—"
                        }
                    } ?: "—",
                    next?.first?.name ?: "Set in Service tab",
                    Modifier.weight(1.3f),
                    warn = next?.second?.level == DueLevel.OVERDUE || next?.second?.level == DueLevel.SOON,
                )
            }

            // Now playing with progress and volume slider
            Column(
                Modifier.fillMaxWidth().entrance(2)
                    .clip(RoundedCornerShape(20.dp))
                    .background(GlassFill)
                    .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
            Row(
                Modifier.fillMaxWidth().pressable(onOpenMusic),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtBox(music.track?.art, music.playing, Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        music.track?.title ?: if (music.playing) "Playing" else "Nothing playing",
                        fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        music.track?.let { listOf(it.artist, it.appName).filter { s -> s.isNotBlank() }.joinToString(" · ") } ?: "Tap for music",
                        style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                ControlButton(if (music.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, big = true) { playPause(context) }
                Spacer(Modifier.width(6.dp))
                ControlButton(Icons.Filled.SkipNext) { next(context) }
            }
                music.track?.let { t ->
                    Spacer(Modifier.height(6.dp))
                    TrackProgress(t)
                }
                VolumeRow(music.am, music.now)
            }

            // Four shortcuts
            Row(Modifier.fillMaxWidth().entrance(3), horizontalArrangement = Arrangement.SpaceBetween) {
                Shortcut("Home", Icons.Filled.Home) { navigateTo(context, settings.homeAddress, "Home") }
                Shortcut("Petrol", Icons.Filled.LocalGasStation) { searchNearby(context, "petrol pump") }
                Shortcut("Map", Icons.Filled.Map, onOpenMap)
                Shortcut("Music", Icons.Filled.MusicNote, onOpenMusic)
            }
        }
    }

    if (showGpsHelp) GpsHelpDialog(onDismiss = { showGpsHelp = false })
}

@Composable
private fun GlanceTile(label: String, value: String, unit: String, modifier: Modifier, warn: Boolean = false) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(GlassFill)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 1.sp, maxLines = 1)
        Text(
            value, fontFamily = com.baleno.companion.ui.theme.Orbitron, fontWeight = FontWeight.Medium, fontSize = 22.sp,
            color = if (warn) Warn else LocalPalette.current.text, maxLines = 1,
        )
        Text(unit, style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Shortcut(label: String, icon: ImageVector, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.pressable(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(GlassFill).border(1.dp, GlassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = p.text, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}
