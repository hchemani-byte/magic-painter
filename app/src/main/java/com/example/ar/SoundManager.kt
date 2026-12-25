package com.example.ar

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * مدير المؤثرات الصوتية والاهتزازات التفاعلية.
 * يولّد الأصوات برمجياً عبر AudioTrack بدقة عالية بدون الحاجة إلى ملفات صوتية خارجية.
 */
class SoundManager(private val context: Context) {

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var vibrationEnabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050
    private var lastDrawChimeMs = 0L

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun playDrawShimmer() {
        val now = System.currentTimeMillis()
        if (!soundEnabled || now - lastDrawChimeMs < 130L) return
        lastDrawChimeMs = now
        val freq = 760.0 + (now % 5) * 95.0
        playToneAsync(durationMs = 55, volume = 0.08f) { t, _ ->
            sin(2.0 * PI * (freq + t * 500.0) * t) * exp(-t * 36.0)
        }
    }

    fun playMagicTransform() {
        if (vibrationEnabled) vibrateTransform()
        if (!soundEnabled) return
        val notes = listOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
        playToneAsync(durationMs = 580, volume = 0.24f) { t, total ->
            val seg = total / notes.size
            val idx = (t / seg).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * seg
            val f = notes[idx]
            val env = exp(-localT * 9.5) * (1.0 - t / total * 0.4)
            (sin(2.0 * PI * f * t) + 0.35 * sin(4.0 * PI * f * t)) * env
        }
    }

    fun playEngineRev() {
        if (!soundEnabled) return
        playToneAsync(durationMs = 480, volume = 0.22f) { t, total ->
            val p = t / total
            val f = 68.0 + p * 125.0 + sin(t * 28.0) * 6.0
            val saw = ((t * f) % 1.0) * 2.0 - 1.0
            val env = if (p < 0.15) p / 0.15 else (1.0 - p).coerceAtLeast(0.0)
            (0.6 * saw + 0.4 * sin(2.0 * PI * f * 2.0 * t)) * env * 0.7
        }
    }

    fun playHonk() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 290, volume = 0.20f) { t, total ->
            val p = t / total
            val env = when {
                p < 0.08 -> p / 0.08
                p in 0.42..0.52 -> 0.05
                p > 0.90 -> (1.0 - p) / 0.10
                else -> 1.0
            }
            (sin(2.0 * PI * 370.0 * t) + sin(2.0 * PI * 466.0 * t)) * 0.45 * env
        }
    }

    fun playCollisionBounce() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 170, volume = 0.18f) { t, _ ->
            val f = 220.0 * exp(-t * 10.0) + 75.0
            sin(2.0 * PI * f * t) * exp(-t * 15.0)
        }
    }

    fun playClickPop() {
        if (!soundEnabled) return
        playToneAsync(durationMs = 45, volume = 0.12f) { t, _ ->
            sin(2.0 * PI * (560.0 + t * 900.0) * t) * exp(-t * 48.0)
        }
    }

    fun playSoundForShape(shape: RecognizedShape) {
        when (shape) {
            RecognizedShape.CAR -> playHonk()
            RecognizedShape.BIRD, RecognizedShape.BUTTERFLY -> playBirdChirp()
            RecognizedShape.CAT -> playCatMeow()
            RecognizedShape.DOG, RecognizedShape.DINOSAUR -> playDogBark()
            RecognizedShape.PLANE, RecognizedShape.ROCKET -> playPlaneZoom()
            RecognizedShape.BOAT, RecognizedShape.FISH -> playCollisionBounce()
            RecognizedShape.ROBOT -> playEngineRev()
            RecognizedShape.HOUSE, RecognizedShape.CROWN -> playMagicTransform()
            RecognizedShape.FLOWER,
            RecognizedShape.SUN,
            RecognizedShape.STAR,
            RecognizedShape.HEART,
            RecognizedShape.TREE,
            RecognizedShape.SNOWMAN,
            RecognizedShape.CREATURE,
            -> playFlowerChime()
        }
    }

    fun playBirdChirp() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 260, volume = 0.16f) { t, total ->
            val p = t / total
            val f = if (p < 0.45) 1450.0 + p * 1800.0 else 1900.0 + sin(t * 90.0) * 320.0
            sin(2.0 * PI * f * t) * (1.0 - p * 0.4) * exp(-((p - 0.25) * (p - 0.25)) * 2.5)
        }
    }

    fun playCatMeow() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 340, volume = 0.18f) { t, total ->
            val p = t / total
            val f = when {
                p < 0.35 -> 440.0 + (p / 0.35) * 320.0
                else -> 760.0 - ((p - 0.35) / 0.65) * 280.0
            }
            val env = sin(p * PI)
            (0.7 * sin(2.0 * PI * f * t) + 0.3 * sin(4.0 * PI * f * t)) * env
        }
    }

    fun playDogBark() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 190, volume = 0.22f) { t, total ->
            val p = t / total
            val f = 260.0 - p * 110.0 + sin(t * 50.0) * 28.0
            val env = exp(-t * 14.0)
            (0.65 * sin(2.0 * PI * f * t) + 0.35 * sin(6.0 * PI * f * t)) * env
        }
    }

    fun playPlaneZoom() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        playToneAsync(durationMs = 460, volume = 0.18f) { t, total ->
            val p = t / total
            val f = 135.0 + sin(p * PI) * 220.0
            val env = sin(p * PI)
            (0.55 * sin(2.0 * PI * f * t) + 0.45 * sin(2.0 * PI * f * 1.5 * t)) * env
        }
    }

    fun playFlowerChime() {
        if (vibrationEnabled) vibrateLight()
        if (!soundEnabled) return
        val notes = listOf(880.0, 1108.73, 1318.51, 1760.0)
        playToneAsync(durationMs = 420, volume = 0.15f) { t, total ->
            val seg = total / notes.size
            val idx = (t / seg).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * seg
            sin(2.0 * PI * notes[idx] * t) * exp(-localT * 10.0)
        }
    }

    fun playCelebrationFanfare() {
        if (vibrationEnabled) vibrateTransform()
        if (!soundEnabled) return
        val notes = listOf(523.25, 659.25, 783.99, 1046.5, 1318.5, 1567.98)
        playToneAsync(durationMs = 680, volume = 0.22f) { t, total ->
            val seg = total / notes.size
            val idx = (t / seg).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * seg
            val f = notes[idx]
            (sin(2.0 * PI * f * t) + 0.28 * sin(4.0 * PI * f * t)) * exp(-localT * 7.5)
        }
    }

    fun vibrateLight() {
        if (!vibrationEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(32L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(32L)
            }
        }
    }

    fun vibrateTransform() {
        if (!vibrationEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 45, 35, 80, 30, 120)
                val amps = intArrayOf(0, 120, 0, 190, 0, 255)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(140L)
            }
        }
    }

    private fun playToneAsync(
        durationMs: Int,
        volume: Float,
        generator: (t: Double, totalDuration: Double) -> Double,
    ) {
        scope.launch {
            runCatching {
                val count = (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
                val samples = ShortArray(count)
                val totalSec = durationMs / 1000.0
                for (i in 0 until count) {
                    val t = i.toDouble() / sampleRate
                    val v = (generator(t, totalSec) * volume).coerceIn(-1.0, 1.0)
                    samples[i] = (v * Short.MAX_VALUE).toInt().toShort()
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((durationMs + 40).toLong())
                track.release()
            }
        }
    }
}
