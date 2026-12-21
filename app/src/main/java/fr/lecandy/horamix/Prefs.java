package fr.lecandy.horamix;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.File;

/** Tous les réglages de l'appli, stockés dans les préférences. */
final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("horamix", Context.MODE_PRIVATE);
    }

    // Plage horaire, en minutes depuis minuit
    static int start(Context c) { return sp(c).getInt("start", 10 * 60); }
    static int end(Context c) { return sp(c).getInt("end", 18 * 60); }
    static void setStart(Context c, int v) { sp(c).edit().putInt("start", v).apply(); }
    static void setEnd(Context c, int v) { sp(c).edit().putInt("end", v).apply(); }

    /** Jours actifs : bit 0 = lundi … bit 6 = dimanche. */
    static int days(Context c) { return sp(c).getInt("days", 0x7F); }
    static void setDays(Context c, int v) { sp(c).edit().putInt("days", v).apply(); }

    static boolean enabled(Context c) { return sp(c).getBoolean("enabled", true); }
    static void setEnabled(Context c, boolean v) { sp(c).edit().putBoolean("enabled", v).apply(); }

    static String folder(Context c) {
        String def = new File(Environment.getExternalStorageDirectory(), "Music").getAbsolutePath();
        return sp(c).getString("folder", def);
    }
    static void setFolder(Context c, String v) { sp(c).edit().putString("folder", v).apply(); }

    static boolean fade(Context c) { return sp(c).getBoolean("fade", true); }
    static void setFade(Context c, boolean v) { sp(c).edit().putBoolean("fade", v).apply(); }

    static int fadeSeconds(Context c) { return sp(c).getInt("fadeSec", 5); }
    static void setFadeSeconds(Context c, int v) { sp(c).edit().putInt("fadeSec", v).apply(); }

    static boolean normalize(Context c) { return sp(c).getBoolean("normalize", true); }
    static void setNormalize(Context c, boolean v) { sp(c).edit().putBoolean("normalize", v).apply(); }

    static boolean forceVolume(Context c) { return sp(c).getBoolean("forceVolume", true); }
    static void setForceVolume(Context c, boolean v) { sp(c).edit().putBoolean("forceVolume", v).apply(); }

    static boolean boot(Context c) { return sp(c).getBoolean("boot", true); }
    static void setBoot(Context c, boolean v) { sp(c).edit().putBoolean("boot", v).apply(); }

    static boolean dark(Context c) { return sp(c).getBoolean("dark", false); }
    static void setDark(Context c, boolean v) { sp(c).edit().putBoolean("dark", v).apply(); }
}
