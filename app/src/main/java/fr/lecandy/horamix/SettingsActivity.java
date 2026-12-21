package fr.lecandy.horamix;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Réglages : fondu, normalisation, volume, démarrage, thème. */
public class SettingsActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int[] DURATIONS = {3, 5, 10};

    private Pal p;
    private final Handler h = new Handler();
    private TextView normStatus;
    private LinearLayout durRow;
    private final TextView[] durButtons = new TextView[DURATIONS.length];
    private final TextView[] themeButtons = new TextView[2];

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refreshNorm();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Pal.get(this);
        Ui.windowBg(this, p);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(p.bg);
        scroll.setFillViewport(true);
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 20));
        scroll.addView(root, new ScrollView.LayoutParams(MATCH, WRAP));

        // En-tête
        LinearLayout head = Ui.row(this);
        FrameLayout back = Ui.roundIcon(this, p, IconView.BACK, p.sub, p.bg, 44, 20, "Retour");
        back.setOnClickListener(v -> finish());
        head.addView(back);
        TextView t = Ui.text(this, "Réglages", 20, p.text, true);
        LinearLayout.LayoutParams tl = Ui.weight(1);
        tl.leftMargin = Ui.dp(this, 12);
        head.addView(t, tl);
        root.addView(head);

        // Fondu
        LinearLayout fade = Ui.card(this, p, 10, 14);
        NeuSwitch fadeSw = new NeuSwitch(this, p, Prefs.fade(this), "Fondu au début et à la fin");
        fade.addView(settingRow("Fondu au début et à la fin", "Montée et descente progressives du son", fadeSw, null));
        durRow = Ui.row(this);
        for (int i = 0; i < DURATIONS.length; i++) {
            final int sec = DURATIONS[i];
            TextView b = Ui.pill(this, p, sec + " s", 14);
            b.setOnClickListener(v -> {
                Prefs.setFadeSeconds(this, sec);
                refreshPills();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            if (i > 0) lp.leftMargin = Ui.dp(this, 10);
            durRow.addView(b, lp);
            durButtons[i] = b;
        }
        fade.addView(durRow, Ui.top(this, MATCH, WRAP, 8));
        fadeSw.setListener(on -> {
            Prefs.setFade(this, on);
            refreshPills();
        });
        root.addView(fade, Ui.top(this, MATCH, WRAP, 18));

        // Niveau sonore et démarrage
        LinearLayout sound = Ui.card(this, p, 4, 14);
        NeuSwitch normSw = new NeuSwitch(this, p, Prefs.normalize(this), "Normaliser les morceaux");
        normSw.setListener(on -> {
            Prefs.setNormalize(this, on);
            PlayerService.send(this, PlayerService.A_SETTINGS);
            refreshNorm();
        });
        TextView[] holder = new TextView[1];
        sound.addView(settingRow("Normaliser les morceaux", "", normSw, holder));
        normStatus = holder[0];
        sound.addView(divider());
        NeuSwitch volSw = new NeuSwitch(this, p, Prefs.forceVolume(this), "Volume forcé à 100 %");
        volSw.setListener(on -> {
            Prefs.setForceVolume(this, on);
            PlayerService.send(this, PlayerService.A_SETTINGS);
        });
        sound.addView(settingRow("Volume forcé à 100 %", "Remis à chaque démarrage de lecture", volSw, null));
        sound.addView(divider());
        NeuSwitch bootSw = new NeuSwitch(this, p, Prefs.boot(this), "Lancer au démarrage du téléphone");
        bootSw.setListener(on -> Prefs.setBoot(this, on));
        sound.addView(settingRow("Lancer au démarrage", "Après une coupure de courant", bootSw, null));
        root.addView(sound, Ui.top(this, MATCH, WRAP, 18));

        // Thème
        LinearLayout theme = Ui.card(this, p, 12, 14);
        theme.addView(Ui.text(this, "Thème", 15, p.text, false));
        LinearLayout tr = Ui.row(this);
        String[] names = {"Clair", "Sombre"};
        for (int i = 0; i < 2; i++) {
            final boolean dark = i == 1;
            TextView b = Ui.pill(this, p, names[i], 14);
            b.setOnClickListener(v -> {
                if (Prefs.dark(this) != dark) {
                    Prefs.setDark(this, dark);
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            if (i > 0) lp.leftMargin = Ui.dp(this, 10);
            tr.addView(b, lp);
            themeButtons[i] = b;
        }
        theme.addView(tr, Ui.top(this, MATCH, WRAP, 10));
        root.addView(theme, Ui.top(this, MATCH, WRAP, 18));

        Ui.noClip(root);
        setContentView(scroll);
        refreshPills();
        refreshNorm();
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
    }

    private View settingRow(String title, String sub, NeuSwitch sw, TextView[] subOut) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.text(this, title, 15, p.text, false));
        TextView s = Ui.text(this, sub, 12, p.sub, false);
        s.setMaxLines(2);
        s.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(s, Ui.top(this, MATCH, WRAP, 4));
        if (subOut != null) subOut[0] = s;
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.rightMargin = Ui.dp(this, 12);
        row.addView(texts, lp);
        row.addView(sw);
        return row;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(p.line);
        v.setLayoutParams(Ui.lp(MATCH, Math.max(1, Ui.dp(this, 1))));
        return v;
    }

    private void refreshPills() {
        int cur = Prefs.fadeSeconds(this);
        for (int i = 0; i < DURATIONS.length; i++) Ui.setPill(this, p, durButtons[i], DURATIONS[i] == cur);
        durRow.setAlpha(Prefs.fade(this) ? 1f : 0.5f);
        Ui.setPill(this, p, themeButtons[0], !Prefs.dark(this));
        Ui.setPill(this, p, themeButtons[1], Prefs.dark(this));
    }

    private void refreshNorm() {
        PlayerService s = PlayerService.instance;
        String txt;
        if (!Prefs.normalize(this)) txt = "Désactivée : chaque morceau garde son niveau";
        else if (s != null && s.analyzing) txt = "Analyse en cours · " + s.analyzedCount + " sur " + s.analyzeTotal;
        else txt = "Tous les morceaux au même niveau";
        normStatus.setText(txt);
    }
}
