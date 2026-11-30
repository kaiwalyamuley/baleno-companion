package com.baleno.companion.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow

data class Track(
    val title: String,
    val artist: String,
    val appName: String,
    val packageName: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    /** SystemClock.elapsedRealtime() when [positionMs] was measured. */
    val positionAt: Long,
    val speed: Float,
) {
    fun currentPositionMs(nowElapsed: Long = SystemClock.elapsedRealtime()): Long {
        if (!playing || positionMs < 0) return positionMs.coerceAtLeast(0)
        val p = positionMs + ((nowElapsed - positionAt) * speed).toLong()
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p
    }
}

/**
 * Follows whatever app is playing media (head-unit music, Bluetooth audio, Spotify, YouTube Music…)
 * through Android's media sessions. Needs "Notification access" for this app.
 */
object NowPlaying {
    private const val TAG = "NowPlaying"

    /** From media sessions (Full edition with notification access). Has album art. */
    val track = MutableStateFlow<Track?>(null)
    /** From public player broadcasts (works in both editions, no art). */
    val broadcastTrack = MutableStateFlow<Track?>(null)
    val hasAccess = MutableStateFlow(false)

    /** True when we can control the player directly (otherwise use media keys). */
    val hasController: Boolean get() = controller != null

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var lastArtSource: Bitmap? = null
    private var lastArt: ImageBitmap? = null

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // A different app may have just started playing.
            if (state?.state == PlaybackState.STATE_PLAYING) publish() else refresh()
        }
        override fun onSessionDestroyed() = refresh()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    fun accessGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Safe to call often; does nothing extra once connected. */
    fun start(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val granted = accessGranted(ctx)
        hasAccess.value = granted
        if (!granted) return
        if (manager != null) {
            refresh()
            return
        }
        try {
            val m = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val component = ComponentName(ctx, MediaListenerService::class.java)
            m.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            manager = m
            pick(m.getActiveSessions(component))
        } catch (e: SecurityException) {
            Log.w(TAG, "No notification access yet", e)
            hasAccess.value = false
        } catch (e: Exception) {
            Log.w(TAG, "Media sessions unavailable", e)
        }
    }

    fun refresh() {
        val ctx = appContext ?: return
        val m = manager ?: return
        try {
            pick(m.getActiveSessions(ComponentName(ctx, MediaListenerService::class.java)))
        } catch (e: Exception) {
            Log.w(TAG, "refresh failed", e)
        }
    }

    private fun pick(list: List<MediaController>?) {
        val sessions = list.orEmpty()
        val chosen = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull { it.sessionToken == controller?.sessionToken }
            ?: sessions.firstOrNull()
        if (chosen?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = chosen
            chosen?.registerCallback(callback, handler)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) {
            track.value = null
            return
        }
        val ps = c.playbackState
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val bitmap = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (bitmap !== lastArtSource) {
            lastArtSource = bitmap
            lastArt = bitmap?.let { runCatching { it.asImageBitmap() }.getOrNull() }
        }
        val pm = appContext?.packageManager
        val appName = runCatching {
            pm?.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0))?.toString()
        }.getOrNull() ?: c.packageName

        track.value = Track(
            title = title.ifBlank { "Unknown track" },
            artist = artist,
            appName = appName,
            packageName = c.packageName,
            art = lastArt,
            playing = ps?.state == PlaybackState.STATE_PLAYING,
            positionMs = ps?.position ?: 0L,
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
            positionAt = ps?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = ps?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
        )
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
}
