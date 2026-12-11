package app.wakt.data.dhikr

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.wakt.domain.dhikr.TasbihPulse
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The feel of each bead. Uses haptic primitives where the motor supports them (crisp on
 * Pixel/Samsung flagships and mid-rangers with a linear motor), then predefined effects, then
 * plain one-shot pulses on older phones.
 *
 * - TICK: a light, short tick, so a hundred in a row stays comfortable.
 * - MILESTONE / STEP: a firm click, so you feel each 33 or the switch to the next dhikr.
 * - DONE: a double click with a soft landing, unmistakable in a pocket.
 */
@Singleton
class TasbihHaptics @Inject constructor(@ApplicationContext context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    val available: Boolean get() = vibrator?.hasVibrator() == true

    private val tick: VibrationEffect? by lazy { tickEffect() }
    private val click: VibrationEffect? by lazy { clickEffect() }
    private val done: VibrationEffect? by lazy { doneEffect() }

    /** Until when a milestone or completion pattern is still playing; ticks wait it out. */
    private var strongUntil = 0L

    fun play(pulse: TasbihPulse, mode: TasbihHapticsMode) {
        val v = vibrator ?: return
        if (!v.hasVibrator() || mode == TasbihHapticsMode.OFF) return
        val now = SystemClock.uptimeMillis()
        val effect = when (pulse) {
            // A fast next tap must not cut the completion pattern short (it would cancel it).
            TasbihPulse.TICK -> if (mode == TasbihHapticsMode.EVERY_BEAD && now >= strongUntil) tick else null
            TasbihPulse.MILESTONE, TasbihPulse.STEP -> click.also { strongUntil = now + 80 }
            TasbihPulse.DONE -> done.also { strongUntil = now + 320 }
        } ?: return
        v.vibrate(effect)
    }

    /** A light confirmation for undo and reset. */
    fun light(mode: TasbihHapticsMode) {
        if (mode != TasbihHapticsMode.OFF) tick?.let { vibrator?.vibrate(it) }
    }

    private fun primitives(vararg ids: Int): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator?.areAllPrimitivesSupported(*ids) == true

    private fun tickEffect(): VibrationEffect? = when {
        primitives(VibrationEffect.Composition.PRIMITIVE_TICK) ->
            VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.8f).compose()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        else -> oneShot(12, 90)
    }

    private fun clickEffect(): VibrationEffect? = when {
        primitives(VibrationEffect.Composition.PRIMITIVE_CLICK) ->
            VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f).compose()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
        else -> oneShot(35, 200)
    }

    private fun doneEffect(): VibrationEffect? = when {
        primitives(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_QUICK_FALL) ->
            VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 110)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.7f, 60)
                .compose()
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
        else -> VibrationEffect.createWaveform(longArrayOf(0, 40, 90, 40, 90, 120), intArrayOf(0, 255, 0, 255, 0, 140), -1)
    }

    private fun oneShot(ms: Long, amplitude: Int): VibrationEffect =
        VibrationEffect.createOneShot(ms, if (vibrator?.hasAmplitudeControl() == true) amplitude else VibrationEffect.DEFAULT_AMPLITUDE)
}
