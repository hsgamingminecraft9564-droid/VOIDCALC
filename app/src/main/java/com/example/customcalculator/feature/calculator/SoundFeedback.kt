package com.example.customcalculator.feature.calculator

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.example.customcalculator.R

enum class KeySound(val label: String, val resId: Int) {
    IPHONE("iPhone", R.raw.keypress_iphone),
    LAPTOP("Laptop", R.raw.keypress_laptop),
}

data class SoundSettings(
    val keySound: Boolean = true,
    val keyStyle: KeySound = KeySound.IPHONE,
    val resultSound: Boolean = true,
    val vibration: Boolean = true,
    val volume: Int = 70,   // 0 to 100
)

/** Plays the key and result sounds and vibrates. Every call does nothing when its feature is off. */
class SoundFeedback(context: Context) {
    private val appContext = context.applicationContext
    private val loaded = HashSet<Int>()
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val keySounds: Map<KeySound, Int> = KeySound.entries.associateWith { pool.load(appContext, it.resId, 1) }
    private val resultId: Int = pool.load(appContext, R.raw.result_rising, 1)
    private val vibrator: Vibrator? = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) loaded.add(sampleId) }
    }

    fun keyPressed(s: SoundSettings) {
        if (s.keySound) play(keySounds.getValue(s.keyStyle), s.volume)
        if (s.vibration) vibrate(10)
    }

    fun resultShown(s: SoundSettings) {
        if (s.resultSound) play(resultId, s.volume)
        if (s.vibration) vibrate(20)
    }

    /** Plays the chosen key sound, even when key sounds are switched off, so the user can hear it. */
    fun preview(s: SoundSettings) = play(keySounds.getValue(s.keyStyle), s.volume)

    fun release() = pool.release()

    private fun play(id: Int, volume: Int) {
        if (id !in loaded) return
        val v = volume.coerceIn(0, 100) / 100f
        pool.play(id, v, v, 1, 0, 1f)
    }

    private fun vibrate(ms: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(ms)
        }
    }
}
