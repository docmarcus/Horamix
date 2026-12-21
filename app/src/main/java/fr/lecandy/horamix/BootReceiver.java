package fr.lecandy.horamix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Redémarrage du téléphone, changement d'heure ou mise à jour de l'appli. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String a = intent.getAction();
        boolean boot = Intent.ACTION_BOOT_COMPLETED.equals(a) || "android.intent.action.QUICKBOOT_POWERON".equals(a);
        if (boot) {
            if (!Prefs.boot(context)) return;
            // Relance la programmation (et la lecture si on est dans la plage) puis ouvre l'appli
            PlayerService.send(context, PlayerService.A_APPLY);
            Intent ui = new Intent(context, MainActivity.class);
            ui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(ui);
        } else {
            Schedule.reschedule(context);
        }
    }
}
