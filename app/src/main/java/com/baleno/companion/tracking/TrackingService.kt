package com.baleno.companion.tracking

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.baleno.companion.BalenoApp
import com.baleno.companion.util.Notifications
import com.baleno.companion.util.Perms
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground service that logs GPS trips. Uses the plain Android LocationManager (no Google Play
 * Services), because many head units ship without it or with a very old version.
 */
class TrackingService : Service(), TripTracker.Alerts {

    private sealed interface Event {
        data class Fix(val location: Location) : Event
        data object Tick : Event
        data object Stop : Event
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    // Single consumer → events are processed strictly one after another.
    private val events = Channel<Event>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private var locationManager: LocationManager? = null
    private var tone: ToneGenerator? = null
    private var running = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            events.trySend(Event.Fix(location))
        }

        // Must be overridden explicitly: on Android 10 and older these are abstract and
        // missing them crashes with AbstractMethodError.
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            if (running) events.trySend(Event.Stop) else stopSelf()
            return START_NOT_STICKY
        }
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running && !begin()) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun goForeground(): Boolean {
        if (!Perms.hasLocation(this)) return false
        return try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, Notifications.tracking(this), type)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not enter foreground", e)
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun begin(): Boolean {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
        } catch (e: Exception) {
            // SecurityException (permission revoked) or IllegalArgumentException (no GPS provider).
            Log.e(TAG, "GPS unavailable", e)
            return false
        }
        locationManager = lm
        running = true
        tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }.getOrNull()
        Live.status.value = Live.status.value.copy(tracking = true)

        val tracker = TripTracker(BalenoApp.repo, this)
        scope.launch {
            runCatching { tracker.recover() }.onFailure { Log.e(TAG, "recover failed", it) }
            for (event in events) {
                try {
                    when (event) {
                        is Event.Fix -> tracker.onFix(event.location)
                        Event.Tick -> tracker.onTick()
                        Event.Stop -> {
                            tracker.finish()
                            break
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    // Never let one bad fix kill trip logging.
                    Log.e(TAG, "Event failed: $event", e)
                }
            }
            withContext(Dispatchers.Main) { stopSelf() }
        }
        scope.launch {
            while (isActive) {
                delay(15_000)
                events.trySend(Event.Tick)
            }
        }
        return true
    }

    override fun onDestroy() {
        locationManager?.removeUpdates(listener)
        tone?.release()
        scope.cancel()
        running = false
        Live.status.value = LiveStatus(tracking = false)
        super.onDestroy()
    }

    override fun overspeed(limitKmh: Int) {
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
    }

    override fun breakReminder(minutes: Int) {
        Notifications.alert(this, 2001, "Time for a break", "You've been driving for $minutes minutes. Take a short break.")
        tone?.startTone(ToneGenerator.TONE_PROP_ACK, 600)
    }

    companion object {
        private const val TAG = "TrackingService"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.baleno.companion.action.STOP_TRACKING"

        fun start(context: Context) {
            if (!Perms.hasLocation(context)) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, TrackingService::class.java))
            } catch (e: Exception) {
                // e.g. ForegroundServiceStartNotAllowedException on Android 12+ from the background.
                Log.w(TAG, "Could not start tracking", e)
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_STOP))
            } catch (e: Exception) {
                Log.w(TAG, "Could not stop tracking", e)
            }
        }
    }
}
