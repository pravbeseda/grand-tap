package io.github.pravbeseda.grandtap.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDateTime

/** The clock, the battery and the screen, watched only while somebody collects them. */
class DeviceStatus(
    private val context: Context,
) {
    val time: Flow<LocalDateTime> =
        broadcasts(Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
            .map { LocalDateTime.now() }
            .onStart { emit(LocalDateTime.now()) }

    val battery: Flow<Battery?> =
        broadcasts(Intent.ACTION_BATTERY_CHANGED).map { report ->
            batteryOf(
                level = report.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                scale = report.getIntExtra(BatteryManager.EXTRA_SCALE, -1),
                plugged = report.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            )
        }

    /** One event every time the phone falls asleep. */
    val sleep: Flow<Unit> = broadcasts(Intent.ACTION_SCREEN_OFF).map {}

    private fun broadcasts(vararg actions: String): Flow<Intent> =
        callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(intent)
                    }
                }
            context.registerReceiver(receiver, IntentFilter().apply { actions.forEach(::addAction) })
            awaitClose { context.unregisterReceiver(receiver) }
        }.conflate()
}
