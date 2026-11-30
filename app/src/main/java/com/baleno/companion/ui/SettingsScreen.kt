package com.baleno.companion.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.baleno.companion.BalenoApp
import com.baleno.companion.BuildConfig
import com.baleno.companion.util.WelcomeAudio
import com.baleno.companion.data.Repository
import com.baleno.companion.media.NowPlaying
import com.baleno.companion.tracking.Live
import com.baleno.companion.tracking.TrackingService
import com.baleno.companion.ui.theme.Accent
import com.baleno.companion.ui.theme.Good
import com.baleno.companion.ui.theme.Muted
import com.baleno.companion.ui.theme.Warn
import com.baleno.companion.util.CarPhoto
import com.baleno.companion.util.Fmt
import com.baleno.companion.util.Perms
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = BalenoApp.repo
    val s by repo.settings.collectAsState()
    val live by Live.status.collectAsState()

    var speedLimit by remember { mutableStateOf(s.speedLimitKmh.toString()) }
    var breakMin by remember { mutableStateOf(s.breakReminderMin.toString()) }
    var fuelPrice by remember { mutableStateOf(Fmt.num(s.fuelPricePerL, 2)) }
    var kmpl by remember { mutableStateOf(Fmt.num(s.defaultKmpl, 1)) }
    var name by remember { mutableStateOf(s.driverName) }
    var homeAddr by remember { mutableStateOf(s.homeAddress) }
    var workAddr by remember { mutableStateOf(s.workAddress) }
    val initialOdo = remember { Fmt.num(Repository.odometerKm(s), 0) }
    var odo by remember { mutableStateOf(initialOdo) }

    val hasLocation = rememberLocationPermission()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { NowPlaying.start(context) }
    val hasBackground = remember(hasLocation) { Perms.hasBackgroundLocation(context) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            if (CarPhoto.save(context, uri)) {
                repo.prefs.update { it.copy(useCarPhoto = true) }
                Toast.makeText(context, "Photo set", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Couldn't read that image", Toast.LENGTH_LONG).show()
            }
        }
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("Appearance")
                Text("Clock", color = Muted, style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("modern" to "Modern", "flip" to "Flip").forEach { (style, label) ->
                        val selected = s.clockStyle == style
                        Box(
                            Modifier
                                .weight(1f)
                                .pressable { repo.prefs.update { it.copy(clockStyle = style) } }
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .then(
                                    if (selected) Modifier.background(com.baleno.companion.ui.theme.AccentBrush)
                                    else Modifier.background(com.baleno.companion.ui.theme.LocalPalette.current.chip)
                                )
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else com.baleno.companion.ui.theme.LocalPalette.current.text)
                        }
                    }
                }
                Text("Home dashboard", color = Muted, style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("minimal" to "Minimal", "detailed" to "Detailed").forEach { (style, label) ->
                        val selected = s.dashboardStyle == style
                        Box(
                            Modifier
                                .weight(1f)
                                .pressable { repo.prefs.update { it.copy(dashboardStyle = style) } }
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .then(
                                    if (selected) Modifier.background(com.baleno.companion.ui.theme.AccentBrush)
                                    else Modifier.background(com.baleno.companion.ui.theme.LocalPalette.current.chip)
                                )
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else com.baleno.companion.ui.theme.LocalPalette.current.text)
                        }
                    }
                }
                Text("Theme", color = Muted, style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("auto" to "Auto (sunrise/sunset)", "day" to "Day", "night" to "Night").forEach { (mode, label) ->
                        val selected = s.themeMode == mode
                        Box(
                            Modifier
                                .weight(if (mode == "auto") 1.8f else 1f)
                                .pressable { repo.prefs.update { it.copy(themeMode = mode) } }
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                .then(
                                    if (selected) Modifier.background(com.baleno.companion.ui.theme.AccentBrush)
                                    else Modifier.background(com.baleno.companion.ui.theme.LocalPalette.current.chip)
                                )
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else com.baleno.companion.ui.theme.LocalPalette.current.text)
                        }
                    }
                }
                CarIllustration(Color(s.carColor), Modifier.fillMaxWidth().height(110.dp), headlights = { 1f })
                Text(BalenoColors.firstOrNull { it.second == s.carColor }?.first ?: "Custom", color = Muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BalenoColors.forEach { (_, argb) ->
                        val selected = s.carColor == argb
                        Box(
                            Modifier
                                .size(40.dp)
                                .pressable { repo.prefs.update { it.copy(carColor = argb) } }
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (selected) 3.dp else 1.dp, if (selected) Accent else com.baleno.companion.ui.theme.LocalPalette.current.tickMinor, CircleShape)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickPhoto.launch("image/*") }) { Text("Use my car photo") }
                    if (s.useCarPhoto) {
                        OutlinedButton(onClick = { repo.prefs.update { it.copy(useCarPhoto = false) } }) { Text("Use drawing") }
                    }
                }
                OutlinedTextField(
                    name, { name = it },
                    label = { Text("Your name (for the greeting)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow("Welcome animation on start", s.welcomeAnimation) { v -> repo.prefs.update { it.copy(welcomeAnimation = v) } }
                SwitchRow("Welcome chime on ignition", s.welcomeSound) { v -> repo.prefs.update { it.copy(welcomeSound = v) } }
                SwitchRow("Spoken greeting on ignition", s.welcomeVoice) { v -> repo.prefs.update { it.copy(welcomeVoice = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { Welcome.replay.value++ }) { Text("Play animation") }
                    OutlinedButton(onClick = { WelcomeAudio.play(context, test = true) }) { Text("Test sound") }
                }
            }

            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("Driving & fuel")
                NumberField(speedLimit, { speedLimit = it }, "Beep above (km/h)", Modifier.fillMaxWidth())
                NumberField(breakMin, { breakMin = it }, "Break reminder after (minutes, 0 = off)", Modifier.fillMaxWidth())
                NumberField(fuelPrice, { fuelPrice = it }, "Petrol price (₹ per litre)", Modifier.fillMaxWidth())
                NumberField(kmpl, { kmpl = it }, "Mileage until the fuel log has data (km/l)", Modifier.fillMaxWidth())
                NumberField(odo, { odo = it }, "Current odometer reading (km)", Modifier.fillMaxWidth())
                Button(onClick = {
                    repo.prefs.update { cur ->
                        cur.copy(
                            speedLimitKmh = speedLimit.toIntOrNull()?.coerceIn(20, 200) ?: cur.speedLimitKmh,
                            breakReminderMin = breakMin.toIntOrNull()?.coerceIn(0, 600) ?: cur.breakReminderMin,
                            fuelPricePerL = fuelPrice.toDoubleOrNull()?.takeIf { it > 0 } ?: cur.fuelPricePerL,
                            defaultKmpl = kmpl.toDoubleOrNull()?.takeIf { it > 0 } ?: cur.defaultKmpl,
                            driverName = name.trim(),
                        )
                    }
                    if (odo != initialOdo) odo.toDoubleOrNull()?.let { repo.calibrateOdometer(it) }
                    Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
                }) { Text("Save settings") }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("GPS")
                GpsDiagnostics()
            }

            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("Music & navigation")
                SwitchRow("Return to dashboard after starting music", s.musicReturn) { v -> repo.prefs.update { it.copy(musicReturn = v) } }
                Row(Modifier.fillMaxWidth()) {
                    Text("Edition", modifier = Modifier.weight(1f))
                    Text(if (BuildConfig.MEDIA_ACCESS) "Full" else "Standard", color = Good)
                }
                val tick by rememberNow(2_000)
                Row(Modifier.fillMaxWidth()) {
                    Text("Song info source", modifier = Modifier.weight(1f))
                    Text(remember(tick) { NowPlaying.sourceName() }, color = Muted)
                }
                Row(Modifier.fillMaxWidth()) {
                    Text("Map tab", modifier = Modifier.weight(1f))
                    Text(
                        if (BuildConfig.HAS_MAPS_KEY) "Google Maps" else "OpenStreetMap",
                        color = Good,
                    )
                }
                if (BuildConfig.MEDIA_ACCESS) {
                    val access by NowPlaying.hasAccess.collectAsState()
                    Row(Modifier.fillMaxWidth()) {
                        Text("Notification access", modifier = Modifier.weight(1f))
                        Text(if (access) "Allowed" else "Not allowed", color = if (access) Good else Warn)
                    }
                    Text(
                        "Needed for track names and for Google Maps turn-by-turn on the Home screen. " +
                            "Only the music details and navigation instructions are read. Nothing is stored or sent anywhere.",
                        style = MaterialTheme.typography.labelMedium, color = Muted,
                    )
                    OutlinedButton(onClick = { openNotificationAccess(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (access) "Notification access settings" else "Allow notification access")
                    }
                } else {
                    Text(
                        "Standard edition: music controls always work. Song names and album art appear only for players " +
                            "that share them without permission (head-unit music/Bluetooth apps often do; Spotify needs " +
                            "Settings → Device broadcast status; many streaming apps such as YouTube Music don't). " +
                            "For every player, install the Full edition from the download page.",
                        style = MaterialTheme.typography.labelMedium, color = Muted,
                    )
                }
                OutlinedTextField(
                    homeAddr, { homeAddr = it },
                    label = { Text("Home address (for the Home button)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    workAddr, { workAddr = it },
                    label = { Text("Work address (for the Work button)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = {
                    repo.prefs.update { it.copy(homeAddress = homeAddr.trim(), workAddress = workAddr.trim()) }
                    Toast.makeText(context, "Addresses saved", Toast.LENGTH_SHORT).show()
                }) { Text("Save addresses") }
            }

            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("Trip logging")
                SwitchRow("Start automatically", s.autoStart) { v -> repo.prefs.update { it.copy(autoStart = v) } }
                Text(
                    if (live.tracking) "Logging is running" else "Logging is stopped",
                    color = if (live.tracking) Good else Warn,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { TrackingService.start(context) }) { Text("Start") }
                    OutlinedButton(onClick = { TrackingService.stop(context) }) { Text("Stop") }
                }
            }

            Panel(Modifier.fillMaxWidth(), spacing = 10.dp) {
                SectionTitle("Head unit setup")
                if (Build.VERSION.SDK_INT >= 29) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("Location \"Allow all the time\"", modifier = Modifier.weight(1f))
                        Text(if (hasBackground) "Granted" else "Missing", color = if (hasBackground) Good else Warn)
                    }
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
                    color = Muted,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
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
