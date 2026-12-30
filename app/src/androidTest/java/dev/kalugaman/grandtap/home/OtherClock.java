package dev.kalugaman.grandtap.home;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.annotation.RequiresPermission;

/** Stands in for the clock app of the phone: sets its only alarm to the extra "at", or takes it away. In Java like the engine. */
public class OtherClock extends BroadcastReceiver {
    // It is in the manifest of the tests, which Android Lint does not look into.
    @RequiresPermission(Manifest.permission.SCHEDULE_EXACT_ALARM)
    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        Intent ring = new Intent(context, OtherClock.class);
        PendingIntent ringing = PendingIntent.getBroadcast(context, 0, ring, PendingIntent.FLAG_IMMUTABLE);
        if (intent.hasExtra("at")) {
            alarms.setAlarmClock(new AlarmManager.AlarmClockInfo(intent.getLongExtra("at", 0), null), ringing);
        } else {
            alarms.cancel(ringing);
        }
    }
}
