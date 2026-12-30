package com.neonotes.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.neonotes.app.data.model.HapticStrength

enum class HapticEvent {
    TAP,
    TICK,
    TOGGLE,
    LONG_PRESS,
    ACTION,
}

class NeonotesHaptics(
    context: Context?,
    private val view: View?,
    val enabled: Boolean,
    val strength: HapticStrength,
) {
    private val vibrator: Vibrator? = context?.let { ctx ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun perform(event: HapticEvent = HapticEvent.TAP) {
        if (!enabled) return
        vibrateWith(strength, event)
    }

    /** Plays a live sample vibration for Settings controls even before preferences re-emit. */
    fun preview(previewStrength: HapticStrength) {
        vibrateWith(previewStrength, HapticEvent.TOGGLE)
    }

    private fun vibrateWith(level: HapticStrength, event: HapticEvent) {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            val (durationMs, amplitude) = specFor(level, event)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = if (vib.hasAmplitudeControl()) {
                        VibrationEffect.createOneShot(durationMs, amplitude)
                    } else {
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    }
                    vib.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(durationMs)
                }
            }.onFailure {
                fallbackViewHaptic(event)
            }
        } else {
            fallbackViewHaptic(event)
        }
    }

    private fun fallbackViewHaptic(event: HapticEvent) {
        val constant = when (event) {
            HapticEvent.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            HapticEvent.TICK -> HapticFeedbackConstants.CLOCK_TICK
            HapticEvent.TAP, HapticEvent.TOGGLE, HapticEvent.ACTION -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view?.performHapticFeedback(constant)
    }

    private fun specFor(level: HapticStrength, event: HapticEvent): Pair<Long, Int> = when (level) {
        HapticStrength.LIGHT -> when (event) {
            HapticEvent.TICK -> 8L to 45
            HapticEvent.TAP -> 10L to 60
            HapticEvent.TOGGLE -> 14L to 75
            HapticEvent.ACTION -> 18L to 90
            HapticEvent.LONG_PRESS -> 20L to 100
        }
        HapticStrength.MEDIUM -> when (event) {
            HapticEvent.TICK -> 12L to 95
            HapticEvent.TAP -> 16L to 125
            HapticEvent.TOGGLE -> 22L to 150
            HapticEvent.ACTION -> 26L to 185
            HapticEvent.LONG_PRESS -> 30L to 195
        }
        HapticStrength.STRONG -> when (event) {
            HapticEvent.TICK -> 18L to 180
            HapticEvent.TAP -> 24L to 220
            HapticEvent.TOGGLE -> 32L to 245
            HapticEvent.ACTION -> 38L to 255
            HapticEvent.LONG_PRESS -> 44L to 255
        }
    }
}

val LocalNeonotesHaptics = staticCompositionLocalOf {
    NeonotesHaptics(context = null, view = null, enabled = false, strength = HapticStrength.MEDIUM)
}

@Composable
fun rememberNeonotesHaptics(
    enabled: Boolean,
    strength: HapticStrength,
): NeonotesHaptics {
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    return remember(context, view, enabled, strength) {
        NeonotesHaptics(
            context = context,
            view = view,
            enabled = enabled,
            strength = strength,
        )
    }
}
