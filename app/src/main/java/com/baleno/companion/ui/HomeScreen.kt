package com.baleno.companion.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.DueInfo
import com.baleno.companion.data.DueLevel
import com.baleno.companion.data.MaintenanceItem
import com.baleno.companion.data.Repository
import com.baleno.companion.data.Trip
import com.baleno.companion.data.distanceKm
import com.baleno.companion.data.due
import com.baleno.companion.data.durationMs
import com.baleno.companion.tracking.Gps
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.LiveStatus
import com.baleno.companion.ui.theme.Accent
import com.baleno.companion.ui.theme.AccentBrush
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Muted
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.CarPhoto
import com.baleno.companion.util.Fmt
import java.util.Calendar

@Composable
fun HomeScreen(onOpenApps: () -> Unit) {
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

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight().entrance(0), padding = 14.dp) {
            Text("SPEED", style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 3.sp)
            Speedometer(
                speedKmh = live.speedKmh,
                hasFix = live.gpsFix,
                limitKmh = settings.speedLimitKmh,
                overspeed = live.overspeed,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            GpsChip(gpsUi, Modifier.fillMaxWidth()) { showGpsHelp = true }
        }

        Column(Modifier.weight(1.3f).fillMaxHeight().entrance(1), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CarHero(
                speedKmh = if (live.gpsFix) live.speedKmh else 0.0,
                greeting = greeting(now, settings.driverName),
                odoKm = odo,
                photo = photo,
                bodyColor = Color(settings.carColor),
                night = isNight(now),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            TripStrip(live, trips, now, Modifier.fillMaxWidth())
        }

        Column(Modifier.weight(0.95f).fillMaxHeight().entrance(2), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ClockPanel(now, online, Modifier.fillMaxWidth())
            ServicePanel(items, odo, now, Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                QuickAction("Navigate", Icons.Filled.Navigation) { openMaps(context) }
                QuickAction("Music", Icons.Filled.MusicNote) { openMusic(context) }
                QuickAction("Apps", Icons.Filled.Apps, onOpenApps)
            }
        }
    }

    if (showGpsHelp) GpsHelpDialog(onDismiss = { showGpsHelp = false })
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
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, contentDescription = null, tint = color,
            modifier = Modifier.size(20.dp).alpha(if (state.level == GpsLevel.OK) 1f else a),
        )
        Spacer(Modifier.width(8.dp))
        Text(state.text, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TripStrip(live: LiveStatus, trips: List<Trip>, now: Long, modifier: Modifier) {
    Panel(modifier, padding = 16.dp) {
        val start = live.tripStart
        if (live.tripId != null && start != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveDot()
                Spacer(Modifier.width(8.dp))
                Text("ON TRIP", style = MaterialTheme.typography.labelMedium, color = Accent, letterSpacing = 3.sp)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                AnimatedStat("Distance", live.tripDistanceM / 1000.0, "km", 1, Modifier.weight(1f))
                Stat("Time", Fmt.duration(now - start), Modifier.weight(1f))
                AnimatedStat("Top speed", live.tripMaxKmh, "km/h", 0, Modifier.weight(1f))
                val events = live.harshBrakes + live.harshAccels + live.overspeedEvents
                Stat("Alerts", events.toString(), Modifier.weight(0.7f), if (events == 0) Good else Warn)
            }
        } else {
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val today = trips.filter { it.startTime >= dayStart }
            Text("TODAY", style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 3.sp)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                AnimatedStat("Distance", today.sumOf { it.distanceKm }, "km", 1, Modifier.weight(1f))
                Stat("Trips", today.size.toString(), Modifier.weight(1f))
                Stat("Drive time", Fmt.duration(today.sumOf { it.durationMs(now) }), Modifier.weight(1f))
            }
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
private fun ClockPanel(now: Long, online: Boolean, modifier: Modifier) {
    val parts = Fmt.clock(now).split(":")
    val colon by animateFloatAsState(if ((now / 1000) % 2 == 0L) 1f else 0.25f, tween(400), label = "colon")
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(parts.getOrElse(0) { "" }, fontSize = 54.sp, fontWeight = FontWeight.Thin, color = Color.White)
            Text(":", fontSize = 54.sp, fontWeight = FontWeight.Thin, color = Color.White, modifier = Modifier.alpha(colon))
            Text(parts.getOrElse(1) { "" }, fontSize = 54.sp, fontWeight = FontWeight.Thin, color = Color.White)
        }
        Text(Fmt.date(now).uppercase(), style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 2.sp)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).background((if (online) Good else Bad).copy(alpha = 0.13f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (online) Good else Bad))
            Spacer(Modifier.width(6.dp))
            Text(if (online) "Online" else "Offline", style = MaterialTheme.typography.labelMedium, color = if (online) Good else Bad)
        }
    }
}

@Composable
private fun ServicePanel(items: List<MaintenanceItem>, odo: Double, now: Long, modifier: Modifier) {
    val upcoming = items
        .map { it to it.due(odo, now) }
        .sortedWith(compareBy({ it.second.level.rank }, { it.second.kmLeft ?: Double.MAX_VALUE }))
        .take(2)
    Panel(modifier, padding = 16.dp) {
        Text("SERVICE", style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 3.sp)
        Spacer(Modifier.height(6.dp))
        if (upcoming.isEmpty()) Text("No reminders yet.", color = Muted)
        upcoming.forEach { (item, due) ->
            val color = when (due.level) {
                DueLevel.OVERDUE -> Bad
                DueLevel.SOON -> Warn
                DueLevel.OK -> Good
                DueLevel.UNKNOWN -> Muted
            }
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Text(due.text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                GradientProgress(
                    usedFraction(item, due),
                    if (due.level == DueLevel.OVERDUE) Brush.horizontalGradient(listOf(Bad, Bad)) else AccentBrush,
                    Modifier.fillMaxWidth(),
                )
            }
        }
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

@Composable
private fun QuickAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(Modifier.pressable(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(60.dp).clip(CircleShape).background(GlassFill).border(1.dp, GlassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}

private fun openMaps(context: Context) {
    val maps = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
    launch(context, maps ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")))
}

private fun openMusic(context: Context) {
    launch(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
}

private fun launch(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app found for this", Toast.LENGTH_SHORT).show()
    }
}
