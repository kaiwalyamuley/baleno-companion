package com.baleno.companion.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.baleno.companion.BalenoApp
import com.baleno.companion.tracking.TrackingService
import com.baleno.companion.ui.theme.BalenoTheme
import com.baleno.companion.util.Perms

class MainActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startTrackingIfAllowed() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { BalenoTheme { AppRoot() } }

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

    override fun onResume() {
        super.onResume()
        // Starting from the foreground is the most reliable path on every Android version.
        startTrackingIfAllowed()
    }

    private fun startTrackingIfAllowed() {
        if (BalenoApp.repo.prefs.current.autoStart) TrackingService.start(this)
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Trips("Trips", Icons.Filled.DirectionsCar),
    Service("Service", Icons.Filled.Build),
    Fuel("Fuel", Icons.Filled.LocalGasStation),
    Apps("Apps", Icons.Filled.Apps),
    Settings("Settings", Icons.Filled.Settings),
}

@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.entries.forEach { t ->
                NavigationRailItem(
                    selected = tab == t,
                    onClick = { tab = t },
                    icon = { Icon(t.icon, contentDescription = t.label, modifier = Modifier.size(30.dp)) },
                    label = { Text(t.label) },
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
            when (tab) {
                Tab.Home -> HomeScreen(onOpenApps = { tab = Tab.Apps })
                Tab.Trips -> TripsScreen()
                Tab.Service -> MaintenanceScreen()
                Tab.Fuel -> FuelScreen()
                Tab.Apps -> AppsScreen()
                Tab.Settings -> SettingsScreen()
            }
        }
    }
}
