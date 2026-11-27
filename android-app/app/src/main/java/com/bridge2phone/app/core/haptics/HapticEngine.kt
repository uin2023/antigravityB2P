package com.bridge2phone.app.core.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

enum class HapticIntensity(val label: String, val scale: Float) {
    LIGHT("轻柔", 0.45f),
    MEDIUM("均衡", 0.75f),
    STRONG("扎实", 1.0f),
}

class HapticEngine(context: Context?) {
    var enabled: Boolean = true
    var intensity: HapticIntensity = HapticIntensity.MEDIUM

    private val vibrator: Vibrator? = if (context == null) {
        null
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    /** Crisp micro-tick for model/effort/permission selection. */
    fun tick() {
        playPrimitive(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_TICK
            } else {
                -1
            },
            fallbackDurationMs = 10L,
            baseAmplitude = 110,
        )
    }

    /** Soft damped tick for dropdown expansion and collapsible cards. */
    fun softExpand() {
        playPrimitive(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_TICK
            } else {
                -1
            },
            fallbackDurationMs = 14L,
            baseAmplitude = 85,
        )
    }

    /** Solid click for sending messages, copying code, or confirming actions. */
    fun confirm() {
        playPrimitive(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            } else {
                -1
            },
            fallbackDurationMs = 18L,
            baseAmplitude = 165,
        )
    }

    /** Light double-pulse for successful pairing or completed generation. */
    fun success() {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        val scale = intensity.scale
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val comp = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f * scale)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f * scale, 55)
                .compose()
            vibrator.vibrate(comp)
        } else {
            val amp = (150 * scale).toInt().coerceIn(1, 255)
            val timings = longArrayOf(0, 12, 55, 18)
            val amps = intArrayOf(0, (amp * 0.7f).toInt().coerceAtLeast(1), 0, amp)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }

    /** Heavy double-thud for destructive actions or connection errors. */
    fun warning() {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        val scale = intensity.scale
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val comp = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.8f * scale)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f * scale, 70)
                .compose()
            vibrator.vibrate(comp)
        } else {
            val amp = (210 * scale).toInt().coerceIn(1, 255)
            val timings = longArrayOf(0, 26, 70, 32)
            val amps = intArrayOf(0, (amp * 0.85f).toInt().coerceAtLeast(1), 0, amp)
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }

    private fun playPrimitive(
        primitiveId: Int,
        fallbackDurationMs: Long,
        baseAmplitude: Int,
    ) {
        if (!enabled || vibrator == null || !vibrator.hasVibrator()) return
        val scale = intensity.scale
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && primitiveId >= 0) {
            try {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(primitiveId, scale.coerceIn(0.1f, 1.0f))
                    .compose()
                vibrator.vibrate(effect)
                return
            } catch (_: Throwable) {
                // Fall back to one-shot on devices without primitive support.
            }
        }
        val amp = (baseAmplitude * scale).toInt().coerceIn(1, 255)
        vibrator.vibrate(VibrationEffect.createOneShot(fallbackDurationMs, amp))
    }
}

val LocalHapticEngine = staticCompositionLocalOf { HapticEngine(null) }

@Composable
fun rememberHapticEngine(): HapticEngine {
    val context = LocalContext.current.applicationContext
    return remember(context) { HapticEngine(context) }
}
