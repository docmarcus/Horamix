package fr.lecandy.horamix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

/** Réveil système à l'heure de début ou de fin : transmis au service de lecture. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        // Garde le téléphone éveillé le temps que le service prenne le relais
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "horamix:alarm");
        wl.acquire(15000);
        int type = intent.getIntExtra(Schedule.EXTRA_TYPE, Schedule.TYPE_START);
        PlayerService.send(context, type == Schedule.TYPE_END ? PlayerService.A_END : PlayerService.A_START);
    }
}
