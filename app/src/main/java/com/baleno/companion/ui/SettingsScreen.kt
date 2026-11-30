package com.baleno.companion.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.Repository
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.TrackingService
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.Fmt
import com.baleno.companion.util.Perms

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repo = BalenoApp.repo
    val s by repo.settings.collectAsState()
    val live by Live.status.collectAsState()

    var speedLimit by remember { mutableStateOf(s.speedLimitKmh.toString()) }
    var breakMin by remember { mutableStateOf(s.breakReminderMin.toString()) }
    var fuelPrice by remember { mutableStateOf(Fmt.num(s.fuelPricePerL, 2)) }
    var kmpl by remember { mutableStateOf(Fmt.num(s.defaultKmpl, 1)) }
    val initialOdo = remember { Fmt.num(Repository.odometerKm(s), 0) }
    var odo by remember { mutableStateOf(initialOdo) }

    // Re-check permissions when coming back from Android's settings screens.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    val hasLocation = remember(resumeTick) { Perms.hasLocation(context) }
    val hasBackground = remember(resumeTick) { Perms.hasBackgroundLocation(context) }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Driving", style = MaterialTheme.typography.titleLarge)
            NumberField(speedLimit, { speedLimit = it }, "Beep above (km/h)", Modifier.fillMaxWidth())
            NumberField(breakMin, { breakMin = it }, "Break reminder after (minutes, 0 = off)", Modifier.fillMaxWidth())
            Text("Fuel", style = MaterialTheme.typography.titleLarge)
            NumberField(fuelPrice, { fuelPrice = it }, "Petrol price (₹ per litre)", Modifier.fillMaxWidth())
            NumberField(kmpl, { kmpl = it }, "Mileage to assume until the fuel log has data (km/l)", Modifier.fillMaxWidth())
            Text("Odometer", style = MaterialTheme.typography.titleLarge)
            NumberField(odo, { odo = it }, "Current odometer reading (km)", Modifier.fillMaxWidth())
            Button(onClick = {
                repo.prefs.update { cur ->
                    cur.copy(
                        speedLimitKmh = speedLimit.toIntOrNull()?.coerceIn(20, 200) ?: cur.speedLimitKmh,
                        breakReminderMin = breakMin.toIntOrNull()?.coerceIn(0, 600) ?: cur.breakReminderMin,
                        fuelPricePerL = fuelPrice.toDoubleOrNull()?.takeIf { it > 0 } ?: cur.fuelPricePerL,
                        defaultKmpl = kmpl.toDoubleOrNull()?.takeIf { it > 0 } ?: cur.defaultKmpl,
                    )
                }
                if (odo != initialOdo) odo.toDoubleOrNull()?.let { repo.calibrateOdometer(it) }
                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            }) { Text("Save settings") }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Trip logging", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Start automatically", modifier = Modifier.weight(1f))
                Switch(checked = s.autoStart, onCheckedChange = { v -> repo.prefs.update { it.copy(autoStart = v) } })
            }
            Text(
                if (live.tracking) "Logging is running" else "Logging is stopped",
                color = if (live.tracking) Good else Warn,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { TrackingService.start(context) }) { Text("Start") }
                OutlinedButton(onClick = { TrackingService.stop(context) }) { Text("Stop") }
            }

            Text("Head unit setup", style = MaterialTheme.typography.titleLarge)
            StatusLine("Location permission", hasLocation)
            if (Build.VERSION.SDK_INT >= 29) {
                StatusLine("Location \"Allow all the time\" (for start on boot)", hasBackground)
            }
            OutlinedButton(onClick = { openAppSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open app permissions")
            }
            OutlinedButton(onClick = { requestNoBatteryOptimisation(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Stop Android from killing logging")
            }
            OutlinedButton(onClick = { open(context, Intent(Settings.ACTION_HOME_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Make this the home screen")
            }
            Text(
                "Tip: connect the head unit's Wi-Fi to your JioMotive hotspot so it's online whenever the car is on.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Text(if (ok) "Granted" else "Missing", color = if (ok) Good else Warn)
    }
}

private fun openAppSettings(context: Context) =
    open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))

@SuppressLint("BatteryLife")
private fun requestNoBatteryOptimisation(context: Context) =
    open(context, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "This head unit doesn't have that settings screen", Toast.LENGTH_LONG).show()
    }
}
