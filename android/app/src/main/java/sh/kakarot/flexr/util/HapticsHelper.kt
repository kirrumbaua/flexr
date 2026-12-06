package sh.kakarot.flexr.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import sh.kakarot.flexr.domain.FlexVerdict

object HapticsHelper {
    fun fireVerdictHaptic(context: Context, verdict: FlexVerdict) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return

        val effect = when (verdict) {
            FlexVerdict.VERIFIED_FLEX ->
                // Crisp tactile double-tap
                VibrationEffect.createWaveform(longArrayOf(0, 22, 60, 32), intArrayOf(0, 140, 0, 210), -1)
            FlexVerdict.LARP ->
                // Firm triple warning buzz
                VibrationEffect.createWaveform(
                    longArrayOf(0, 55, 55, 55, 55, 90),
                    intArrayOf(0, 230, 0, 230, 0, 255),
                    -1
                )
            FlexVerdict.OVERSTATED, FlexVerdict.THIN_LIQUIDITY ->
                // Two deliberate warning pulses
                VibrationEffect.createWaveform(longArrayOf(0, 48, 70, 64), intArrayOf(0, 190, 0, 220), -1)
            FlexVerdict.UNVERIFIED_CLAIM ->
                VibrationEffect.createOneShot(25, 110)
        }
        runCatching { vibrator.vibrate(effect) }
    }
}
