package com.baleno.companion.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.DueInfo
import com.baleno.companion.data.DueLevel
import com.baleno.companion.data.MaintenanceItem
import com.baleno.companion.data.Repository
import com.baleno.companion.data.Trip
import com.baleno.companion.data.distanceKm
import com.baleno.companion.data.due
import com.baleno.companion.media.NowPlaying
import com.baleno.companion.tracking.Gps
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.LiveStatus
import com.baleno.companion.ui.theme.Accent
import com.baleno.companion.ui.theme.AccentBrush
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Muted
import com.baleno.companion.ui.theme.Rajdhani
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.CarPhoto
import com.baleno.companion.util.Fmt
import java.util.Calendar

@Composable
fun HomeScreen(onOpenMap: () -> Unit) {
    val context = LocalContext.current
    val repo = BalenoApp.repo
    val live by Live.status.collectAsState()
    val gps by Gps.health.collectAsState()
    val settings by repo.settings.collectAsState()
    val items by repo.maintenance.collectAsState(initial = emptyList())
    val trips by repo.trips.collectAsState(initial = emptyList())
    val now by rememberNow()
    val online by rememberOnline()
    val photoVersion by CarPhoto.version.collectAsState()
    val photo by produceState<ImageBitmap?>(null, settings.useCarPhoto, photoVersion) {
        value = if (settings.useCarPhoto) CarPhoto.load(context) else null
    }
    val hasPermission = rememberLocationPermission()
    var showGpsHelp by remember { mutableStateOf(false) }
    val odo = Repository.odometerKm(settings)
    val gpsUi = gpsStatus(gps, live, hasPermission)

    LaunchedEffect(Unit) { NowPlaying.start(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { NowPlaying.start(context) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // ── Speed ──
        Panel(Modifier.weight(0.9f).fillMaxHeight().entrance(0), padding = 14.dp) {
            BoardLabel("SPEED")
            Speedometer(
                speedKmh = live.speedKmh,
                hasFix = live.gpsFix,
                limitKmh = settings.speedLimitKmh,
                overspeed = live.overspeed,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            TripMini(live, trips, now)
            Spacer(Modifier.height(8.dp))
            GpsChip(gpsUi, Modifier.fillMaxWidth()) { showGpsHelp = true }
        }

        // ── Clock, car, music ──
        Column(Modifier.weight(1.35f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ClockBoard(now, online, Modifier.fillMaxWidth().entrance(1))
            CarHero(
                speedKmh = if (live.gpsFix) live.speedKmh else 0.0,
                greeting = greeting(now, settings.driverName),
                odoKm = odo,
                photo = photo,
                bodyColor = Color(settings.carColor),
                night = isNight(now),
                modifier = Modifier.fillMaxWidth().height(112.dp).entrance(2),
            )
            NowPlayingBoard(Modifier.fillMaxWidth().weight(1f).entrance(3))
        }

        // ── Navigation, service ──
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RoadAlertBanner(Live.status.collectAsState().value.roadAlert)
            EcoTipBanner(Live.status.collectAsState().value.ecoTip)
            NavigationBoard(onOpenMap, Modifier.fillMaxWidth().weight(1f).entrance(4))
            ServiceMini(items, odo, now, Modifier.fillMaxWidth().entrance(5))
        }
    }

    if (showGpsHelp) GpsHelpDialog(onDismiss = { showGpsHelp = false })
}

@Composable
private fun ClockBoard(now: Long, online: Boolean, modifier: Modifier) {
    val cal = remember(now / 60_000) { Calendar.getInstance().apply { timeInMillis = now } }
    val day = remember(now / 60_000) { java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(cal.time) }
    Panel(modifier, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DashboardClock(now, compact = true)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(day.uppercase(), fontFamily = Rajdhani, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 2.sp, maxLines = 1)
                Text(Fmt.dateOnly(now), style = MaterialTheme.typography.labelLarge, color = Muted, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (online) Good else Bad))
                    Spacer(Modifier.width(6.dp))
                    Text(if (online) "ONLINE" else "OFFLINE", style = MaterialTheme.typography.labelMedium, color = if (online) Good else Bad, letterSpacing = 1.sp)
                }
                WeatherChip(Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun GpsChip(state: GpsUi, modifier: Modifier, onClick: () -> Unit) {
    val color = state.level.color()
    val pulse = rememberInfiniteTransition(label = "gpsPulse")
    val a by pulse.animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "gpsAlpha")
    val icon = when (state.level) {
        GpsLevel.OK -> Icons.Filled.GpsFixed
        GpsLevel.SEARCHING -> Icons.Filled.GpsNotFixed
        GpsLevel.PROBLEM -> Icons.Filled.GpsOff
    }
    Row(
        modifier
            .pressable(onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, contentDescription = null, tint = color,
            modifier = Modifier.size(20.dp).alpha(if (state.level == GpsLevel.OK) 1f else a),
        )
        Spacer(Modifier.width(8.dp))
        Text(state.text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TripMini(live: LiveStatus, trips: List<Trip>, now: Long) {
    val start = live.tripStart
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (live.tripId != null && start != null) {
            LiveDot()
            Spacer(Modifier.width(8.dp))
            AnimatedStat("Trip", live.tripDistanceM / 1000.0, "km", 1, Modifier.weight(1f))
            Stat("Time", Fmt.duration(now - start), Modifier.weight(1f))
        } else {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val today = trips.filter { it.startTime >= dayStart }
            AnimatedStat("Today", today.sumOf { it.distanceKm }, "km", 1, Modifier.weight(1f))
            Stat("Trips", today.size.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun LiveDot() {
    val t = rememberInfiniteTransition(label = "live")
    val s by t.animateFloat(0.6f, 1.25f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "liveScale")
    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size((14 * s).dp).clip(CircleShape).background(Accent.copy(alpha = 0.3f)))
        Box(Modifier.size(7.dp).clip(CircleShape).background(Accent))
    }
}

@Composable
private fun ServiceMini(items: List<MaintenanceItem>, odo: Double, now: Long, modifier: Modifier) {
    val next = items
        .map { it to it.due(odo, now) }
        .sortedWith(compareBy({ it.second.level.rank }, { it.second.kmLeft ?: Double.MAX_VALUE }))
        .firstOrNull()
    Panel(modifier, padding = 14.dp) {
        BoardLabel("NEXT SERVICE")
        if (next == null) {
            Text("No reminders yet.", color = Muted)
            return@Panel
        }
        val (item, due) = next
        val color = when (due.level) {
            DueLevel.OVERDUE -> Bad
            DueLevel.SOON -> Warn
            DueLevel.OK -> Good
            DueLevel.UNKNOWN -> Muted
        }
        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
        Text(due.text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        GradientProgress(
            usedFraction(item, due),
            if (due.level == DueLevel.OVERDUE) Brush.horizontalGradient(listOf(Bad, Bad)) else AccentBrush,
            Modifier.fillMaxWidth(),
        )
    }
}

private fun usedFraction(item: MaintenanceItem, due: DueInfo): Float {
    val km = due.kmLeft
    val interval = item.intervalKm
    if (km != null && interval != null && interval > 0) return (1f - (km / interval).toFloat()).coerceIn(0f, 1f)
    val days = due.daysLeft
    val dInterval = item.intervalDays
    if (days != null && dInterval != null && dInterval > 0) return (1f - days.toFloat() / dInterval).coerceIn(0f, 1f)
    return 0f
}
