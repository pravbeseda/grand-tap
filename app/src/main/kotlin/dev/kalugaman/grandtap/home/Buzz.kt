package dev.kalugaman.grandtap.home

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator

private const val BUZZ_MILLIS = 60L

/** Tells the finger that the tap worked. The user depends on it, so the phone's switch for touch feedback does not silence it. */
fun Context.buzz() {
    val vibrator = getSystemService(Vibrator::class.java)
    val effect = VibrationEffect.createOneShot(BUZZ_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY))
    } else {
        vibrator.vibrate(effect)
    }
}
