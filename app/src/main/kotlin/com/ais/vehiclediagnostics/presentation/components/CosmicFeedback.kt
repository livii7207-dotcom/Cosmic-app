package com.ais.vehiclediagnostics.presentation.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.ais.vehiclediagnostics.data.local.LocalStore
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** UI tick/chirp via SoundPool (synthesized WAVs in cache) + detent haptics.
 *  Separate Settings toggles; sounds respect silent/vibrate ringer. */
object CosmicFeedback {
    private var pool: SoundPool? = null
    private var tickId = 0
    private var chirpId = 0
    private var loaded = false

    private fun ensure(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(2)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        p.setOnLoadCompleteListener { _, _, status -> if (status == 0) loaded = true }
        tickId = p.load(writeWav(context, "cosmic_tick.wav", listOf(1800.0 to 0.035)), 1)
        chirpId = p.load(writeWav(context, "cosmic_chirp.wav", listOf(1320.0 to 0.07, 1980.0 to 0.09)), 1)
        pool = p
    }

    private fun writeWav(context: Context, name: String, tones: List<Pair<Double, Double>>): String {
        val f = File(context.cacheDir, name)
        if (f.exists() && f.length() > 44) return f.absolutePath
        val rate = 44100
        val samples = tones.flatMap { (freq, secs) ->
            val n = (rate * secs).toInt()
            (0 until n).map { i ->
                val env = 1.0 - i.toDouble() / n
                (sin(2 * PI * freq * i / rate) * env * 0.35 * 32767).toInt().toShort()
            }
        }
        val dataSize = samples.size * 2
        f.outputStream().use { out ->
            fun s(v: String) = out.write(v.toByteArray(Charsets.US_ASCII))
            fun i32(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun i16(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            s("RIFF"); i32(36 + dataSize); s("WAVEfmt "); i32(16); i16(1); i16(1)
            i32(rate); i32(rate * 2); i16(2); i16(16); s("data"); i32(dataSize)
            samples.forEach { i16(it.toInt()) }
        }
        return f.absolutePath
    }

    private fun play(context: Context, chirp: Boolean) {
        runCatching {
            if (!LocalStore(context).uiSoundsEnabled()) return
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            ensure(context)
            if (!loaded) return
            pool?.play(if (chirp) chirpId else tickId, 0.5f, 0.5f, 1, 0, 1f)
        }
    }

    fun tick(context: Context) = play(context, false)
    fun chirp(context: Context) = play(context, true)

    fun detent(context: Context, heavy: Boolean) {
        runCatching {
            if (!LocalStore(context).uiHapticsEnabled()) return
            // Respect the system-wide touch/haptic feedback setting.
            val systemHaptics = android.provider.Settings.System.getInt(
                context.contentResolver,
                android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED, 1
            )
            if (systemHaptics == 0) return
            val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vib?.hasVibrator() != true) return
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(
                    if (heavy) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
                )
            } else {
                VibrationEffect.createOneShot(if (heavy) 28L else 12L, if (heavy) 180 else 90)
            }
            vib.vibrate(effect)
        }
    }
}
