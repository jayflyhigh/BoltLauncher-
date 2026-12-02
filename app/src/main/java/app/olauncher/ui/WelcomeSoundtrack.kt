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

    fun start(canPlay: () -> Boolean, homeReveal: Boolean = false, onReady: () -> Unit) {
        stop()
        if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) { onReady(); return }
        val token = generation
        Thread {
            val pcm = try { if (homeReveal) synthesizeReveal() else synthesize() } catch (_: Exception) { null }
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
                        if (homeReveal) main.postDelayed({ if (token == generation) stop() }, 2600L)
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

    // A separate short, non-looping sonic logo for the four staggered home elements.
    private fun synthesizeReveal(): ShortArray {
        val notes = doubleArrayOf(293.66, 369.99, 440.0, 587.33)
        return ShortArray((RATE * 2.4).toInt()) { i ->
            val t = i.toDouble() / RATE
            var sum = 0.0
            for (n in notes.indices) {
                val age = t - n * 0.48
                if (age >= 0) {
                    val env = min(1.0, age / 0.07) * exp(-age * 3.2)
                    sum += env * (sin(2 * PI * notes[n] * age) + 0.25 * sin(4 * PI * notes[n] * age)) * 0.15
                }
            }
            val fade = ((2.35 - t) / 0.45).coerceIn(0.0,1.0)
            val pad = min(1.0,t/0.35) * 0.035 * (sin(2*PI*146.83*t)+sin(2*PI*220*t)+sin(2*PI*293.66*t))
            (tanh(sum + pad) * fade * 26000).toInt().toShort()
        }
    }

    private fun synthesize(): ShortArray {
        val output = ShortArray(RATE * 9)
        val random = java.util.Random(831)
        var bassNoise = 0.0
        var midNoise = 0.0
        var previousNoise = 0.0
        val strike = 1.44
        val echoes = doubleArrayOf(0.0, 0.085, 0.22, 0.47, 0.83, 1.24)
        val gains = doubleArrayOf(1.0, 0.58, 0.45, 0.36, 0.24, 0.14)
        val melody = doubleArrayOf(293.66, 440.0, 493.88, 587.33, 554.37, 440.0, 587.33)
        val starts = doubleArrayOf(2.07, 2.49, 2.91, 3.33, 3.96, 4.59, 5.85)
        val d = doubleArrayOf(146.83, 220.0, 277.18, 329.63)
        val g = doubleArrayOf(98.0, 196.0, 246.94, 293.66)
        val a = doubleArrayOf(110.0, 220.0, 277.18, 329.63)
        fun wave(f: Double, t: Double) = sin(2.0 * PI * f * t)
        fun smooth(x: Double): Double { val z=x.coerceIn(0.0,1.0); return z*z*(3-2*z) }
        for (i in output.indices) {
            val t = i.toDouble() / RATE
            val noise = random.nextDouble() * 2.0 - 1.0
            bassNoise += 0.027 * (noise - bassNoise)
            midNoise += 0.16 * (noise - midNoise)
            val crack = noise - previousNoise
            previousNoise = noise
            var value = 0.0
            // Broadband transient, multiple rolling reflections, and noisy bass rather than a pitched beep.
            for (j in echoes.indices) {
                val age = t - strike - echoes[j]
                if (age >= 0.0) {
                    val attack = min(1.0, age / 0.004)
                    value += gains[j] * attack * (crack * 0.27 * exp(-age * 38)
                        + midNoise * 0.42 * exp(-age * 8)
                        + bassNoise * 1.8 * exp(-age * 2.3))
                }
            }
            if (t < strike) value += midNoise * 0.12 * smooth(t / strike)
            // Warm cinematic pads crossfade through a deliberate chord progression.
            val music = smooth((t - 1.72) / 0.8)
            val toG = smooth((t - 3.5) / 0.75)
            val toA = smooth((t - 4.65) / 0.65)
            val resolve = smooth((t - 5.85) / 0.65)
            for (n in d.indices) {
                val weights = doubleArrayOf((1-toG)*(1-resolve)+resolve, toG*(1-toA)*(1-resolve), toA*(1-resolve))
                value += music * 0.043 * (weights[0]*(wave(d[n],t)+0.18*wave(d[n]*1.004,t)) +
                    weights[1]*wave(g[n],t)+weights[2]*wave(a[n],t))
            }
            // Expressive, softly attacked melodic motif timed to the title and tagline.
            for (n in melody.indices) {
                val age = t - starts[n]
                if (age >= 0.0) {
                    val env = smooth(age / 0.055) * exp(-age * if(n == melody.lastIndex) 1.25 else 2.8)
                    val f = melody[n]
                    value += env * 0.13 * (wave(f,age)+0.28*wave(f*2,age)+0.09*wave(f*3,age))
                    val delay = age - 0.19
                    if(delay >= 0) value += 0.025*smooth(delay/0.05)*exp(-delay*3)*wave(f,delay)
                }
            }
            val fade = smooth(t / 0.18) * smooth((8.75-t)/1.8)
            output[i] = (tanh(value * 1.8) * fade * 29000).toInt().toShort()
        }
        return output
    }

    companion object { private const val RATE = 22050 }
}
