package com.baleno.companion.ui

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Work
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.media.AudioManager
import android.view.KeyEvent
import com.baleno.companion.BalenoApp
import com.baleno.companion.BuildConfig
import com.baleno.companion.media.NavWatcher
import com.baleno.companion.media.NowPlaying
import com.baleno.companion.media.Track
import com.baleno.companion.tracking.Gps
import com.baleno.companion.tracking.Live
import com.baleno.companion.ui.theme.Accent
import com.baleno.companion.ui.theme.Accent2
import com.baleno.companion.ui.theme.AccentBrush
import com.baleno.companion.ui.theme.Cyan
import com.baleno.companion.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

// ───────────────────────────── Now Playing ─────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingBoard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val track by NowPlaying.track.collectAsState()
    val access by NowPlaying.hasAccess.collectAsState()

    Panel(modifier, padding = 14.dp) {
        if (!BuildConfig.MEDIA_ACCESS || !access) {
            BasicMusicControls(showAccessLink = BuildConfig.MEDIA_ACCESS)
            return@Panel
        }
        val t = track
        if (t == null) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                ArtBox(null, playing = false, Modifier.fillMaxHeight().aspectRatio(1f))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    BoardLabel("NOW PLAYING")
                    Text("Nothing playing", style = MaterialTheme.typography.titleMedium)
                    Text("Start music or Bluetooth audio", color = Muted, style = MaterialTheme.typography.labelMedium)
                }
                ControlButton(Icons.Filled.MusicNote, big = true) { openMusicApp(context) }
            }
            return@Panel
        }

        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ArtBox(t.art, t.playing, Modifier.fillMaxHeight().aspectRatio(1f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BoardLabel(t.appName.uppercase(), Modifier.weight(1f))
                    Equalizer(t.playing)
                }
                AnimatedContent(
                    targetState = t.title to t.artist,
                    transitionSpec = { (fadeIn(tween(300)) + slideInHorizontally(tween(350)) { it / 6 }) togetherWith fadeOut(tween(150)) },
                    label = "track",
                ) { (title, artist) ->
                    Column {
                        Text(
                            title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                        )
                        if (artist.isNotBlank()) {
                            Text(artist, color = Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                TrackProgress(t)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    ControlButton(Icons.Filled.SkipPrevious) { NowPlaying.previous() }
                    ControlButton(if (t.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, big = true) { NowPlaying.playPause() }
                    ControlButton(Icons.Filled.SkipNext) { NowPlaying.next() }
                }
            }
        }
    }
}

/**
 * Works without any special permission: sends media keys to whichever app is playing and
 * shows whether music is active. Used by the Standard edition, or before access is granted.
 */
@Composable
private fun BasicMusicControls(showAccessLink: Boolean) {
    val context = LocalContext.current
    val am = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val now by rememberNow(1_000)
    val active = remember(now) { am.isMusicActive }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        ArtBox(null, playing = active, Modifier.fillMaxHeight().aspectRatio(1f))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BoardLabel("MUSIC", Modifier.weight(1f))
                Equalizer(active)
            }
            Text(if (active) "Playing" else "Not playing", style = MaterialTheme.typography.titleMedium)
            if (showAccessLink) {
                Text(
                    "Tap here to show track names",
                    style = MaterialTheme.typography.labelMedium, color = Accent2,
                    modifier = Modifier.pressable { openNotificationAccess(context) },
                )
            } else {
                Text("Controls whichever app is playing", style = MaterialTheme.typography.labelMedium, color = Muted)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                ControlButton(Icons.Filled.SkipPrevious) { mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
                ControlButton(if (active) Icons.Filled.Pause else Icons.Filled.PlayArrow, big = true) {
                    mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                }
                ControlButton(Icons.Filled.SkipNext) { mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) }
                ControlButton(Icons.Filled.MusicNote) { openMusicApp(context) }
            }
        }
    }
}

private fun mediaKey(context: Context, code: Int) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

@Composable
private fun ArtBox(art: androidx.compose.ui.graphics.ImageBitmap?, playing: Boolean, modifier: Modifier) {
    val breathe = rememberInfiniteTransition(label = "art")
    val s by breathe.animateFloat(1f, 1.04f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "artScale")
    val scale = if (playing) s else 1f
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Accent.copy(alpha = 0.55f), Cyan.copy(alpha = 0.35f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art, contentDescription = "Album art", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun TrackProgress(t: Track) {
    val now by rememberNow(1_000)
    val pos = remember(now, t) { t.currentPositionMs(SystemClock.elapsedRealtime()) }
    if (t.durationMs > 0) {
        Column {
            GradientProgress(pos.toFloat() / t.durationMs, AccentBrush, Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(mmss(pos), style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.weight(1f))
                Text(mmss(t.durationMs), style = MaterialTheme.typography.labelMedium, color = Muted)
            }
        }
    }
}

private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** Little animated bars while music plays. */
@Composable
private fun Equalizer(playing: Boolean) {
    val t = rememberInfiniteTransition(label = "eq")
    val bars = listOf(420, 300, 520, 360).map { d ->
        t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(d), RepeatMode.Reverse), label = "bar$d")
    }
    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        bars.forEach { b ->
            val h = if (playing) b.value else 0.2f
            Box(Modifier.width(3.dp).fillMaxHeight(h).clip(RoundedCornerShape(1.dp)).background(AccentBrush))
        }
    }
}

@Composable
private fun ControlButton(icon: ImageVector, big: Boolean = false, onClick: () -> Unit) {
    val size = if (big) 52.dp else 42.dp
    Box(
        Modifier
            .pressable(onClick)
            .size(size)
            .clip(CircleShape)
            .then(if (big) Modifier.background(AccentBrush) else Modifier.background(Color(0x1FFFFFFF))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(if (big) 30.dp else 24.dp))
    }
}

// ───────────────────────────── Navigation ─────────────────────────────

@Composable
fun NavigationBoard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val nav by NavWatcher.instruction.collectAsState()
    val access by NowPlaying.hasAccess.collectAsState()
    val live by Live.status.collectAsState()
    val settings by BalenoApp.repo.settings.collectAsState()

    Panel(modifier, padding = 16.dp) {
        val n = nav
        if (n != null) {
            // Active turn-by-turn from Google Maps / Waze / Mappls…
            val pulse = rememberInfiniteTransition(label = "turn")
            val glow by pulse.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "turnGlow")
            Column(
                Modifier.fillMaxSize().pressable {
                    runCatching { n.open?.send() }.onFailure { openMaps(context) }
                },
            ) {
                BoardLabel("NAVIGATING · ${n.appName.uppercase()}")
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(84.dp).clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Accent.copy(alpha = glow), Accent2.copy(alpha = 0.25f)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        val arrow = n.arrow
                        if (arrow != null) {
                            Image(arrow, contentDescription = "Next turn", colorFilter = ColorFilter.tint(Color.White), modifier = Modifier.size(56.dp))
                        } else {
                            Text("↑", fontSize = 44.sp, color = Color.White)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    AnimatedContent(n.distance, label = "dist") { d ->
                        Text(d, fontSize = 34.sp, fontWeight = FontWeight.Light, color = Color.White, maxLines = 2)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(n.instruction, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                if (n.eta.isNotBlank()) {
                    Text(n.eta, style = MaterialTheme.typography.bodyMedium, color = Cyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            return@Panel
        }

        // Not navigating: compass, where you are, quick destinations
        BoardLabel("NAVIGATION")
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Compass(live.bearing, Modifier.fillMaxHeight().aspectRatio(1f))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                val b = live.bearing
                Text(
                    if (b != null) "Heading ${compassPoint(b)}" else "Not moving",
                    style = MaterialTheme.typography.titleMedium,
                )
                PlaceName()
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DestinationChip("Home", Icons.Filled.Home, Modifier.weight(1f)) { navigateTo(context, settings.homeAddress, "Home") }
            DestinationChip("Work", Icons.Filled.Work, Modifier.weight(1f)) { navigateTo(context, settings.workAddress, "Work") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DestinationChip("Petrol", Icons.Filled.LocalGasStation, Modifier.weight(1f)) { searchNearby(context, "petrol pump") }
            DestinationChip("Search", Icons.Filled.Search, Modifier.weight(1f)) { openMaps(context) }
        }
        if (BuildConfig.MEDIA_ACCESS && !access) {
            Text(
                "Allow notification access (Settings) to see turn-by-turn here.",
                style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun Compass(bearing: Float?, modifier: Modifier) {
    // Rotate the dial the short way round, smoothly.
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(bearing) {
        if (bearing == null) return@LaunchedEffect
        val target = -bearing
        var delta = (target - rotation.value) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        rotation.animateTo(rotation.value + delta, tween(700, easing = FastOutSlowInEasing))
    }
    val idle = rememberInfiniteTransition(label = "compassIdle")
    val sweep by idle.animateFloat(0f, 360f, infiniteRepeatable(tween(6000)), label = "radar")
    val active = bearing != null
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = center
        drawCircle(Color(0x14FFFFFF), r, c)
        drawCircle(Color(0x33FFFFFF), r - 1f, c, style = Stroke(1.5f))
        if (!active) {
            // slow radar sweep while waiting for movement
            rotate(sweep, c) {
                drawArc(
                    Brush.sweepGradient(listOf(Color.Transparent, Cyan.copy(alpha = 0.35f)), c),
                    0f, 90f, true, topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                )
            }
        }
        rotate(rotation.value, c) {
            for (i in 0 until 12) {
                rotate(i * 30f, c) {
                    drawLine(
                        if (i % 3 == 0) Color(0xAAFFFFFF) else Color(0x44FFFFFF),
                        Offset(c.x, c.y - r + 4f), Offset(c.x, c.y - r + if (i % 3 == 0) 14f else 9f),
                        strokeWidth = 2f,
                    )
                }
            }
            // North marker
            val north = Path().apply {
                moveTo(c.x, c.y - r + 16f); lineTo(c.x - 6f, c.y - r + 28f); lineTo(c.x + 6f, c.y - r + 28f); close()
            }
            drawPath(north, Accent)
        }
        // Car arrow (always points up = direction of travel)
        val arrow = Path().apply {
            moveTo(c.x, c.y - r * 0.38f)
            lineTo(c.x + r * 0.22f, c.y + r * 0.28f)
            lineTo(c.x, c.y + r * 0.14f)
            lineTo(c.x - r * 0.22f, c.y + r * 0.28f)
            close()
        }
        drawPath(arrow, if (active) Color.White else Color(0x66FFFFFF))
    }
}

/** "Baner, Pune" style place name from the system geocoder, when the head unit has one. */
@Composable
private fun PlaceName() {
    val context = LocalContext.current
    val health by Gps.health.collectAsState()
    var place by remember { mutableStateOf<String?>(null) }
    var lastLat by remember { mutableStateOf(0.0) }
    var lastLon by remember { mutableStateOf(0.0) }
    val lat = health.lat
    val lon = health.lon
    LaunchedEffect(lat?.let { (it * 300).roundToInt() }, lon?.let { (it * 300).roundToInt() }) {
        if (lat == null || lon == null || !Geocoder.isPresent()) return@LaunchedEffect
        if (place != null && abs(lat - lastLat) < 0.003 && abs(lon - lastLon) < 0.003) return@LaunchedEffect
        val name = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                Geocoder(context).getFromLocation(lat, lon, 1)?.firstOrNull()?.let { a ->
                    listOfNotNull(a.subLocality ?: a.thoroughfare, a.locality).distinct().joinToString(", ")
                }
            }.getOrNull()
        }
        if (!name.isNullOrBlank()) {
            place = name
            lastLat = lat
            lastLon = lon
        }
    }
    Text(
        place ?: if (lat != null) "Location found" else "Waiting for location…",
        color = Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun DestinationChip(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .pressable(onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(GlassFill)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Accent2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

// ───────────────────────────── shared ─────────────────────────────

@Composable
private fun BoardLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = Muted, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

@Composable
private fun AccessPrompt(why: String, context: Context) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        BoardLabel("NOW PLAYING")
        Text(why, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
        BigButton("Allow notification access", Icons.Filled.MusicNote) { openNotificationAccess(context) }
    }
}

fun openNotificationAccess(context: Context) {
    val intents = listOf(
        Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )
    for (i in intents) {
        try {
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            Toast.makeText(context, "Turn on Baleno Companion", Toast.LENGTH_LONG).show()
            return
        } catch (e: Exception) {
            // try the next screen
        }
    }
}

private fun compassPoint(deg: Float): String {
    val points = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    return points[(((deg % 360f + 360f) % 360f + 22.5f) / 45f).toInt() % 8]
}

private fun mapsIntent(context: Context, uri: Uri): Intent {
    val i = Intent(Intent.ACTION_VIEW, uri)
    if (context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps") != null) {
        i.setPackage("com.google.android.apps.maps")
    }
    return i
}

private fun startSafely(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "No maps app found", Toast.LENGTH_SHORT).show()
    }
}

private fun navigateTo(context: Context, address: String, label: String) {
    if (address.isBlank()) {
        Toast.makeText(context, "Set your $label address in Settings → Navigation", Toast.LENGTH_LONG).show()
        return
    }
    startSafely(context, mapsIntent(context, Uri.parse("google.navigation:q=" + Uri.encode(address))))
}

private fun searchNearby(context: Context, what: String) =
    startSafely(context, mapsIntent(context, Uri.parse("geo:0,0?q=" + Uri.encode(what))))

private fun openMaps(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
    startSafely(context, launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")))
}

private fun openMusicApp(context: Context) =
    startSafely(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
