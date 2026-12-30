package dev.kalugaman.grandtap.home

import android.app.AlarmManager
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
import java.time.LocalDateTime

/** The clock, the next alarm, the battery and the screen, watched only while somebody collects them. */
class DeviceStatus(
    private val context: Context,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    val time: Flow<LocalDateTime> =
        broadcasts(Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, startsAtOnce = true)
            .map { LocalDateTime.now() }

    /** When the next alarm rings, in epoch millis, or null. Android does not tell which app has set it, so it may be any. */
    val nextAlarm: Flow<Long?> =
        broadcasts(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED, startsAtOnce = true)
            .map { alarms.nextAlarmClock?.triggerTime }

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

    /** With [startsAtOnce] an empty one comes first, and only when no other can be missed any more. */
    private fun broadcasts(
        vararg actions: String,
        startsAtOnce: Boolean = false,
    ): Flow<Intent> =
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
            if (startsAtOnce) trySend(Intent())
            awaitClose { context.unregisterReceiver(receiver) }
        }.conflate()
}
