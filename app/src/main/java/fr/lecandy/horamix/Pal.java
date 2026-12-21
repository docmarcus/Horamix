package fr.lecandy.horamix;

import android.content.Context;

/** Palette des couleurs, thème clair ou sombre. */
final class Pal {
    final boolean dark;
    final int bg, text, sub, shadowDark, shadowLight, accent, onAccent, ok, line;

    private Pal(boolean dark, int bg, int text, int sub, int sd, int sl, int accent, int onAccent, int ok, int line) {
        this.dark = dark;
        this.bg = bg;
        this.text = text;
        this.sub = sub;
        this.shadowDark = sd;
        this.shadowLight = sl;
        this.accent = accent;
        this.onAccent = onAccent;
        this.ok = ok;
        this.line = line;
    }

    static final Pal LIGHT = new Pal(false, 0xFFE3E8EF, 0xFF263040, 0xFF566173, 0xFFB6C0CE, 0xFFFFFFFF,
            0xFF1F5BC4, 0xFFFFFFFF, 0xFF1B7A4C, 0xFFCBD3DE);
    static final Pal DARK = new Pal(true, 0xFF2B3038, 0xFFE8ECF2, 0xFFA9B2C0, 0xFF1B1F25, 0xFF3B414B,
            0xFF7AA7FF, 0xFF0F1E3D, 0xFF5FD39A, 0xFF3B414B);

    static Pal get(Context c) {
        return Prefs.dark(c) ? DARK : LIGHT;
    }
}
