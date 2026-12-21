package fr.lecandy.horamix;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** Calcul des plages horaires et programmation des réveils système. */
final class Schedule {
    private Schedule() {}

    static final String ACTION_ALARM = "fr.lecandy.horamix.ALARM";
    static final String EXTRA_TYPE = "type";
    static final int TYPE_START = 0;
    static final int TYPE_END = 1;

    static final String[] DAY_NAMES = {"lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"};

    /** Index du jour : 0 = lundi … 6 = dimanche. */
    static int dayIndex(Calendar cal) {
        return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    /** Début et fin de la plage qui commence le jour {@code day} (minuit), ou null si ce jour est inactif. */
    private static long[] windowFor(Context c, Calendar day) {
        int s = Prefs.start(c), e = Prefs.end(c);
        if (s == e) return null;
        if ((Prefs.days(c) & (1 << dayIndex(day))) == 0) return null;
        Calendar a = (Calendar) day.clone();
        a.set(Calendar.HOUR_OF_DAY, s / 60);
        a.set(Calendar.MINUTE, s % 60);
        Calendar b = (Calendar) day.clone();
        if (e < s) b.add(Calendar.DAY_OF_MONTH, 1); // plage qui passe minuit
        b.set(Calendar.HOUR_OF_DAY, e / 60);
        b.set(Calendar.MINUTE, e % 60);
        return new long[]{a.getTimeInMillis(), b.getTimeInMillis()};
    }

    private static Calendar midnight(long now, int offsetDays) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_MONTH, offsetDays);
        return cal;
    }

    static boolean inWindow(Context c) {
        if (!Prefs.enabled(c)) return false;
        long now = System.currentTimeMillis();
        for (int k = -1; k <= 0; k++) {
            long[] w = windowFor(c, midnight(now, k));
            if (w != null && now >= w[0] && now < w[1]) return true;
        }
        return false;
    }

    /** Prochain changement : {heure, type} ou null s'il n'y en a aucun. */
    static long[] nextTransition(Context c) {
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        int type = -1;
        for (int k = -1; k <= 8; k++) {
            long[] w = windowFor(c, midnight(now, k));
            if (w == null) continue;
            if (w[0] > now && w[0] < best) { best = w[0]; type = TYPE_START; }
            if (w[1] > now && w[0] <= now && w[1] < best) { best = w[1]; type = TYPE_END; }
        }
        return type < 0 ? null : new long[]{best, type};
    }

    /** Prochain début de plage, ou -1. */
    static long nextStart(Context c) {
        long now = System.currentTimeMillis();
        long best = -1;
        for (int k = 0; k <= 8; k++) {
            long[] w = windowFor(c, midnight(now, k));
            if (w != null && w[0] > now && (best < 0 || w[0] < best)) best = w[0];
        }
        return best;
    }

    static String hm(int minutes) {
        return String.format(java.util.Locale.FRANCE, "%02d:%02d", minutes / 60, minutes % 60);
    }

    /** Texte du genre « début aujourd'hui à 10:00 ». */
    static String nextStartLabel(Context c) {
        long t = nextStart(c);
        if (t < 0) return "aucun jour sélectionné";
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(t);
        long now = System.currentTimeMillis();
        String when;
        if (sameDay(cal, midnight(now, 0))) when = "aujourd'hui";
        else if (sameDay(cal, midnight(now, 1))) when = "demain";
        else when = DAY_NAMES[dayIndex(cal)];
        return "début " + when + " à " + hm(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    /** Programme le prochain réveil (début ou fin) ; annule tout si la programmation est coupée. */
    static void reschedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_ALARM);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        long[] next = Prefs.enabled(c) ? nextTransition(c) : null;
        if (next == null) {
            am.cancel(PendingIntent.getBroadcast(c, 0, i, flags));
            return;
        }
        i.putExtra(EXTRA_TYPE, (int) next[1]);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, flags);
        if (Build.VERSION.SDK_INT >= 23) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next[0], pi);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, next[0], pi);
        }
    }
}
