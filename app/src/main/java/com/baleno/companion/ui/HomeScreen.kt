package com.baleno.companion.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.DueLevel
import com.baleno.companion.data.MaintenanceItem
import com.baleno.companion.data.Repository
import com.baleno.companion.data.due
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.LiveStatus
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.Fmt
import kotlin.math.roundToInt

@Composable
fun HomeScreen(onOpenApps: () -> Unit) {
    val context = LocalContext.current
    val repo = BalenoApp.repo
    val live by Live.status.collectAsState()
    val settings by repo.settings.collectAsState()
    val items by repo.maintenance.collectAsState(initial = emptyList())
    val now by rememberNow()
    val online by rememberOnline()
    val odo = Repository.odometerKm(settings)

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        SpeedPanel(live, settings.speedLimitKmh, Modifier.weight(1.1f).fillMaxHeight())

        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TripPanel(live, now, Modifier.fillMaxWidth().weight(1f))
            ServicePanel(items, odo, now, Modifier.fillMaxWidth().weight(1f))
        }

        Column(Modifier.weight(0.9f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                Text(Fmt.clock(now), fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text(Fmt.date(now), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(if (online) Good else Bad, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(if (online) "Online" else "Offline")
                }
                Text("Odometer ${Fmt.kmValue(odo)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BigButton("Navigate", Icons.Filled.Navigation, Modifier.fillMaxWidth()) { openMaps(context) }
            BigButton("Music", Icons.Filled.MusicNote, Modifier.fillMaxWidth()) { openMusic(context) }
            BigButton("All apps", Icons.Filled.Apps, Modifier.fillMaxWidth(), onOpenApps)
        }
    }
}

@Composable
private fun SpeedPanel(live: LiveStatus, limit: Int, modifier: Modifier) {
    val color = when {
        !live.gpsFix -> MaterialTheme.colorScheme.onSurfaceVariant
        live.overspeed -> Bad
        else -> MaterialTheme.colorScheme.onSurface
    }
    Panel(modifier) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (live.gpsFix) live.speedKmh.roundToInt().toString() else "--",
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
                Text("km/h", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                when {
                    !live.tracking -> "Logging off"
                    live.gpsFix -> "GPS ok"
                    else -> "Searching GPS…"
                },
                color = if (!live.tracking) Warn else if (live.gpsFix) Good else Warn,
            )
            Text("Alert above $limit", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TripPanel(live: LiveStatus, now: Long, modifier: Modifier) {
    Panel(modifier) {
        Text("Current trip", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val start = live.tripStart
        if (live.tripId == null || start == null) {
            Text("Starts automatically when you drive.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(Modifier.fillMaxWidth()) {
                Stat("Distance", Fmt.km(live.tripDistanceM), Modifier.weight(1f))
                Stat("Time", Fmt.duration(now - start), Modifier.weight(1f))
                Stat("Max", "${live.tripMaxKmh.roundToInt()} km/h", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Hard brakes", live.harshBrakes.toString(), Modifier.weight(1f), if (live.harshBrakes > 0) Warn else Good)
                Stat("Hard accel", live.harshAccels.toString(), Modifier.weight(1f), if (live.harshAccels > 0) Warn else Good)
                Stat("Overspeed", live.overspeedEvents.toString(), Modifier.weight(1f), if (live.overspeedEvents > 0) Warn else Good)
            }
        }
    }
}

@Composable
private fun ServicePanel(items: List<MaintenanceItem>, odo: Double, now: Long, modifier: Modifier) {
    val upcoming = items
        .map { it to it.due(odo, now) }
        .sortedWith(compareBy({ it.second.level.rank }, { it.second.kmLeft ?: Double.MAX_VALUE }))
        .take(3)
    Panel(modifier) {
        Text("Service", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        if (upcoming.isEmpty()) Text("No reminders yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        upcoming.forEach { (item, due) ->
            val color = when (due.level) {
                DueLevel.OVERDUE -> Bad
                DueLevel.SOON -> Warn
                DueLevel.OK -> Good
                DueLevel.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(Modifier.padding(vertical = 3.dp)) {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(due.text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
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
