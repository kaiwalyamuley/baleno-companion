package com.baleno.companion.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.baleno.companion.BalenoApp
import com.baleno.companion.data.DueLevel
import com.baleno.companion.data.Repository
import com.baleno.companion.data.due
import com.baleno.companion.ui.greeting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Ignition welcome: a short synthesized chime (original, generated in code) followed by a spoken
 * greeting through the head unit's text-to-speech. Music is ducked while it plays.
 */
object WelcomeAudio {
    private const val TAG = "WelcomeAudio"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var busy = false

    private val mediaAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** [test] plays both parts even if they are switched off in Settings. */
    fun play(context: Context, test: Boolean = false) {
        val ctx = context.applicationContext
        val s = BalenoApp.repo.prefs.current
        val chime = test || s.welcomeSound
        val voice = test || s.welcomeVoice
        if (!chime && !voice) return
        if (busy) return
        busy = true
        scope.launch {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val focus = requestFocus(am)
            try {
                if (chime) playChime()
                if (voice) speak(ctx, buildGreeting())
            } catch (e: Exception) {
                Log.w(TAG, "Welcome audio failed", e)
            } finally {
                abandonFocus(am, focus)
                busy = false
            }
        }
    }

    private suspend fun buildGreeting(): String {
        val repo = BalenoApp.repo
        val s = repo.prefs.current
        val sb = StringBuilder(greeting(System.currentTimeMillis(), s.driverName))
        sb.append(". Welcome aboard your Baleno.")
        runCatching {
            val odo = Repository.odometerKm(s)
            val now = System.currentTimeMillis()
            val items = withTimeoutOrNull(2_000) { repo.maintenance.first() }.orEmpty()
            val overdue = items.firstOrNull { it.due(odo, now).level == DueLevel.OVERDUE }
            val soon = items.firstOrNull { it.due(odo, now).level == DueLevel.SOON }
            when {
                overdue != null -> sb.append(" Reminder: ${overdue.name} is overdue.")
                soon != null -> sb.append(" ${soon.name} is due soon.")
            }
        }
        sb.append(" Drive safe.")
        return sb.toString()
    }

    /** Four-note rising chime with soft bell-like harmonics, ~2 seconds. */
    private suspend fun playChime() = withContext(Dispatchers.Default) {
        val sr = 44_100
        val total = (sr * 2.0).toInt()
        val buf = FloatArray(total)
        val notes = listOf(523.25 to 0.0, 659.25 to 0.16, 783.99 to 0.32, 1046.50 to 0.50)
        for ((freq, start) in notes) {
            val s0 = (start * sr).toInt()
            for (i in s0 until total) {
                val t = (i - s0).toDouble() / sr
                val attack = if (t < 0.008) t / 0.008 else 1.0
                val env = attack * exp(-t / 0.5)
                val v = sin(2 * PI * freq * t) + 0.35 * sin(4 * PI * freq * t) + 0.12 * sin(6 * PI * freq * t)
                buf[i] += (v * env).toFloat()
            }
        }
        var peak = 1e-6f
        for (x in buf) if (abs(x) > peak) peak = abs(x)
        val fadeLen = sr / 10
        val pcm = ShortArray(total) { i ->
            val fade = if (i > total - fadeLen) (total - i).toFloat() / fadeLen else 1f
            (buf[i] / peak * 0.55f * fade * Short.MAX_VALUE).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(mediaAttrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(total * 1000L / sr + 150)
            track.stop()
        } finally {
            track.release()
        }
    }

    private suspend fun speak(context: Context, text: String) {
        withTimeoutOrNull(25_000) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<Unit> { cont ->
                    var tts: TextToSpeech? = null
                    fun finish() {
                        tts?.shutdown()
                        if (cont.isActive) cont.resume(Unit)
                    }
                    tts = TextToSpeech(context) { status ->
                        val t = tts
                        if (status != TextToSpeech.SUCCESS || t == null) {
                            Log.w(TAG, "Text-to-speech unavailable (status $status)")
                            finish()
                            return@TextToSpeech
                        }
                        val indian = Locale("en", "IN")
                        t.language = if (t.isLanguageAvailable(indian) >= TextToSpeech.LANG_AVAILABLE) indian else Locale.UK
                        t.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        t.setSpeechRate(0.95f)
                        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) = finish()

                            @Deprecated("Deprecated in Android API 21")
                            override fun onError(utteranceId: String?) = finish()
                        })
                        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "welcome") != TextToSpeech.SUCCESS) finish()
                    }
                    cont.invokeOnCancellation { tts?.shutdown() }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestFocus(am: AudioManager): Any? = runCatching {
        if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(mediaAttrs)
                .build()
            am.requestAudioFocus(req)
            req
        } else {
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            null
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun abandonFocus(am: AudioManager, token: Any?) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 26 && token is AudioFocusRequest) am.abandonAudioFocusRequest(token)
            else am.abandonAudioFocus(null)
        }
    }
}
