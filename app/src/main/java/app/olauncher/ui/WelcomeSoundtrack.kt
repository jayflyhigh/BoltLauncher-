package app.olauncher.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.*

/** Original nine-second synthesized score. No network or audio permissions required. */
internal class WelcomeSoundtrack(context: Context) {
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val main = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var generation = 0
    private var focus: android.media.AudioFocusRequest? = null
    private var legacyFocus = false
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change < 0) main.post { stop() }
    }
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    fun start(canPlay: () -> Boolean, onReady: () -> Unit) {
        stop()
        if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { onReady(); return }
        val token = generation
        Thread {
            val pcm = try { synthesize() } catch (_: Exception) { null }
            main.post {
                if (token != generation) return@post
                if (!canPlay()) { onReady(); return@post }
                if (pcm == null) { onReady(); return@post }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        val request = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                            .setAudioAttributes(attributes)
                            .setOnAudioFocusChangeListener(focusListener, main)
                            .build()
                        if (manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) focus = request
                    } else {
                        @Suppress("DEPRECATION")
                        val result = manager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC,
                            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        legacyFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    }
                    val player = AudioTrack.Builder().setAudioAttributes(attributes)
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC).build()
                    track = player
                    if (player.write(pcm, 0, pcm.size) > 0) {
                        player.setVolume(0.95f)
                        player.play()
                    } else stop()
                } catch (error: Exception) {
                    android.util.Log.w("BoltWelcomeAudio", "Intro audio playback failed", error)
                    stop()
                }
                onReady()
            }
        }.start()
    }

    fun playbackProgress(): Float? = track?.let {
        (it.playbackHeadPosition.toFloat() / (RATE * 9)).coerceIn(0f, 1f)
    }

    fun stop() {
        generation++
        val player = track
        track = null
        if (player != null) {
            try { player.setVolume(0f) } catch (_: Exception) {}
            try { player.pause() } catch (_: Exception) {}
            try { player.stop() } catch (_: Exception) {}
            try { player.release() } catch (_: Exception) {}
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            focus?.let { manager.abandonAudioFocusRequest(it) }
        } else if (legacyFocus) {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusListener)
        }
        legacyFocus = false
        focus = null
    }

    private fun synthesize(): ShortArray {
        val output = ShortArray(RATE * 9)
        val random = java.util.Random(831)
        var low = 0.0
        var rumble = 0.0
        val notes = doubleArrayOf(146.83, 220.0, 293.66, 369.99, 440.0, 587.33)
        val starts = doubleArrayOf(2.07, 2.54, 3.01, 3.48, 3.95, 4.42)
        val chord = doubleArrayOf(73.42, 110.0, 146.83, 185.0, 220.0)
        fun wave(f: Double, t: Double) = sin(2.0 * PI * f * t)
        for (i in output.indices) {
            val t = i.toDouble() / RATE
            val noise = random.nextDouble() * 2.0 - 1.0
            low += 0.055 * (noise - low)
            rumble += 0.012 * (noise - rumble)
            val tail = ((8.75 - t) / 1.8).coerceIn(0.0, 1.0)
            val fade = min(1.0, t / 0.4) * tail * tail * (3.0 - 2.0 * tail)
            val swell = min(1.0, t / 2.1)
            var value = 0.0
            for (f in chord) {
                value += (wave(f, t) + 0.22 * wave(f * 1.003, t)) * 0.022 * swell
            }
            // Electric wind before impact, followed by a softened crack and deep thunder tail.
            val pre = ((t - 0.4) / 1.04).coerceIn(0.0, 1.0)
            if (t < 1.44) value += (noise - low) * 0.055 * pre * pre
            val hit = t - 1.44
            if (hit >= 0.0) {
                value += (noise - low) * 0.32 * exp(-hit * 16.0)
                value += (rumble * 1.1 + low * 0.3 + wave(65.0, hit) * 0.13) * exp(-hit * 1.75)
            }
            // Rising glass-like notes accompany the name sliding into place.
            for (n in notes.indices) {
                val age = t - starts[n]
                if (age >= 0.0) {
                    val env = min(1.0, age / 0.045) * exp(-age * 2.0)
                    value += (wave(notes[n], age) + 0.19 * wave(notes[n] * 2.0, age)) * env * 0.09
                }
            }
            // Warm resolving chord as the tagline settles.
            val resolve = t - 5.85
            if (resolve >= 0.0) {
                val env = min(1.0, resolve / 0.4) * exp(-resolve * 0.65)
                for (f in doubleArrayOf(293.66, 369.99, 440.0, 587.33))
                    value += wave(f, resolve) * env * 0.035
            }
            output[i] = (tanh(value * 3.0) * fade * 26000.0).toInt().toShort()
        }
        return output
    }

    companion object { private const val RATE = 22050 }
}
