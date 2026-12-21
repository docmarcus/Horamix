package fr.lecandy.horamix;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/**
 * Mémorise le niveau sonore mesuré de chaque morceau (en dB).
 * La mesure est refaite si le fichier a changé (taille ou date).
 */
final class GainStore {
    private GainStore() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("horamix_niveaux", Context.MODE_PRIVATE);
    }

    private static String stamp(File f) {
        return f.length() + ":" + f.lastModified() + ":";
    }

    /** true si le morceau a déjà été analysé (même en cas d'échec de l'analyse). */
    static boolean has(Context c, File f) {
        String v = sp(c).getString(f.getAbsolutePath(), null);
        return v != null && v.startsWith(stamp(f));
    }

    /** Niveau mesuré en dB, ou NaN si inconnu ou impossible à mesurer. */
    static float get(Context c, File f) {
        String v = sp(c).getString(f.getAbsolutePath(), null);
        String s = stamp(f);
        if (v == null || !v.startsWith(s)) return Float.NaN;
        try {
            return Float.parseFloat(v.substring(s.length()));
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    static void put(Context c, File f, float db) {
        sp(c).edit().putString(f.getAbsolutePath(), stamp(f) + (Float.isNaN(db) ? "NaN" : Float.toString(db))).apply();
    }
}
