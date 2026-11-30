package com.baleno.companion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.TrackPoint
import com.baleno.companion.data.Trip
import com.baleno.companion.data.avgSpeedKmh
import com.baleno.companion.data.distanceKm
import com.baleno.companion.data.durationMs
import com.baleno.companion.data.fuelStats
import com.baleno.companion.data.score
import com.baleno.companion.ui.theme.Bad
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.Fmt
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

private fun scoreColor(score: Int): Color = when {
    score >= 80 -> Good
    score >= 60 -> Warn
    else -> Bad
}

@Composable
fun TripsScreen() {
    val repo = BalenoApp.repo
    val trips by repo.trips.collectAsState(initial = emptyList())
    val fuel by repo.fuel.collectAsState(initial = emptyList())
    val settings by repo.settings.collectAsState()
    val kmpl = remember(fuel, settings.defaultKmpl) { fuelStats(fuel).avgKmpl ?: settings.defaultKmpl }
    val now by rememberNow(10_000)
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf<Trip?>(null) }
    val selected = trips.firstOrNull { it.id == selectedId }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val week = trips.filter { it.startTime >= now - 7 * 86_400_000L }
            val weekKm = week.sumOf { it.distanceKm }
            Panel(Modifier.fillMaxWidth()) {
                Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Stat("Trips", week.size.toString(), Modifier.weight(1f))
                    Stat("Distance", Fmt.km(weekKm * 1000), Modifier.weight(1f))
                    Stat("Fuel cost", Fmt.money(weekKm / kmpl * settings.fuelPricePerL), Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(12.dp))
            if (trips.isEmpty()) {
                Text("No trips yet. Just drive and they'll appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(trips, key = { it.id }) { trip ->
                    TripRow(trip, selected = trip.id == selectedId, now = now) { selectedId = trip.id }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (selected != null) {
                TripDetail(selected, kmpl, settings.fuelPricePerL, now, onDelete = { confirmDelete = selected })
            } else {
                Text(
                    "Tap a trip to see its route and details.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }

    confirmDelete?.let { trip ->
        ConfirmDialog(
            title = "Delete the trip from ${Fmt.dateTime(trip.startTime)}?",
            onConfirm = {
                repo.deleteTrip(trip.id)
                selectedId = null
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun TripRow(trip: Trip, selected: Boolean, now: Long, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = com.baleno.companion.ui.theme.LocalPalette.current.glassTop,
            contentColor = com.baleno.companion.ui.theme.LocalPalette.current.text,
        ),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, com.baleno.companion.ui.theme.LocalPalette.current.borderTop),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    Fmt.dateTime(trip.startTime) + (trip.endTime?.let { " – " + Fmt.clock(it) } ?: "  (in progress)"),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${Fmt.km(trip.distanceM)} · ${Fmt.duration(trip.durationMs(now))}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(trip.score.toString(), style = MaterialTheme.typography.headlineSmall, color = scoreColor(trip.score))
        }
    }
}

@Composable
private fun TripDetail(trip: Trip, kmpl: Double, price: Double, now: Long, onDelete: () -> Unit) {
    var points by remember(trip.id) { mutableStateOf<List<TrackPoint>>(emptyList()) }
    LaunchedEffect(trip.id, trip.endTime, trip.distanceM.roundToInt() / 200) {
        points = BalenoApp.repo.trackPoints(trip.id)
    }
    val litres = trip.distanceKm / kmpl
    Panel(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.dateTime(trip.startTime), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete trip") }
        }
        Row(Modifier.fillMaxWidth()) {
            Stat("Distance", Fmt.km(trip.distanceM), Modifier.weight(1f))
            Stat("Time", Fmt.duration(trip.durationMs(now)), Modifier.weight(1f))
            Stat("Avg", "${trip.avgSpeedKmh.roundToInt()} km/h", Modifier.weight(1f))
            Stat("Max", "${trip.maxSpeedKmh.roundToInt()} km/h", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat("Score", trip.score.toString(), Modifier.weight(1f), scoreColor(trip.score))
            Stat("Hard brakes", trip.harshBrakes.toString(), Modifier.weight(1f))
            Stat("Hard accel", trip.harshAccels.toString(), Modifier.weight(1f))
            Stat("Overspeed", trip.overspeedEvents.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat("Idle", Fmt.duration(trip.idleTimeMs), Modifier.weight(1f))
            Stat("Est. fuel", "${Fmt.num(litres)} L", Modifier.weight(1f))
            Stat("Est. cost", Fmt.money(litres * price), Modifier.weight(1f))
        }
        TrackCanvas(
            points,
            MaterialTheme.colorScheme.primary,
            Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp),
        )
    }
}

/** Draws the route shape without a map, so it works fully offline. */
@Composable
private fun TrackCanvas(points: List<TrackPoint>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val cosLat = cos(Math.toRadians(points.first().lat))
        val xs = points.map { it.lon * cosLat }
        val ys = points.map { it.lat }
        val minX = xs.min(); val maxX = xs.max()
        val minY = ys.min(); val maxY = ys.max()
        val spanX = (maxX - minX).coerceAtLeast(1e-6)
        val spanY = (maxY - minY).coerceAtLeast(1e-6)
        val pad = 16f
        val scale = min((size.width - 2 * pad) / spanX, (size.height - 2 * pad) / spanY)
        val offX = (size.width - spanX * scale) / 2
        val offY = (size.height - spanY * scale) / 2
        fun toOffset(i: Int) = Offset(
            (offX + (xs[i] - minX) * scale).toFloat(),
            (size.height - (offY + (ys[i] - minY) * scale)).toFloat(),
        )
        val path = Path()
        points.indices.forEach { i ->
            val p = toOffset(i)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Good, radius = 10f, center = toOffset(0))
        drawCircle(Bad, radius = 10f, center = toOffset(points.lastIndex))
    }
}
