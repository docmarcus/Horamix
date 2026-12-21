package fr.lecandy.horamix;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Écran principal : morceau en cours, programmation, dossier. */
public class MainActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Pal p;
    private final Handler h = new Handler();
    private boolean builtDark;

    private View statusDot;
    private TextView status, title, artist, album, pos, count, dur, folderPath, folderInfo, startValue, endValue;
    private ImageView coverImg;
    private IconView coverNote, playIcon;
    private NeuBar bar;
    private NeuSwitch enableSwitch;
    private LinearLayout timesRow, daysRow;
    private final TextView[] dayButtons = new TextView[7];
    private Bitmap shownCover;
    private String scanning;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            h.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        build();
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
        }
        // Reprise en cours de plage et programmation du prochain réveil
        PlayerService.send(this, PlayerService.A_APPLY);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Prefs.dark(this) != builtDark) {
            recreate();
            return;
        }
        refreshSchedule();
        h.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
    }

    // ---------------------------------------------------------------- construction de l'écran

    private void build() {
        p = Pal.get(this);
        builtDark = p.dark;
        Ui.windowBg(this, p);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(p.bg);
        scroll.setFillViewport(true);
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 20));
        scroll.addView(root, new ScrollView.LayoutParams(MATCH, WRAP));

        root.addView(header());
        root.addView(nowPlaying(), Ui.top(this, MATCH, WRAP, 16));
        root.addView(program(), Ui.top(this, MATCH, WRAP, 18));
        root.addView(folder(), Ui.top(this, MATCH, WRAP, 18));

        Ui.noClip(root);
        setContentView(scroll);
    }

    private View header() {
        LinearLayout row = Ui.row(this);
        LinearLayout titles = Ui.col(this);
        titles.addView(Ui.text(this, "Horamix", 20, p.text, true));
        TextView sub = Ui.text(this, "Lecture aléatoire programmée", 12, p.sub, false);
        titles.addView(sub, Ui.top(this, WRAP, WRAP, 3));
        row.addView(titles, Ui.weight(1));

        FrameLayout theme = Ui.roundIcon(this, p, p.dark ? IconView.SUN : IconView.MOON, p.sub, p.bg, 44, 20,
                "Changer de thème");
        theme.setOnClickListener(v -> {
            Prefs.setDark(this, !Prefs.dark(this));
            recreate();
        });
        row.addView(theme);
        FrameLayout gear = Ui.roundIcon(this, p, IconView.GEAR, p.sub, p.bg, 44, 20, "Réglages");
        ((LinearLayout.LayoutParams) gear.getLayoutParams()).leftMargin = Ui.dp(this, 12);
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        row.addView(gear);
        return row;
    }

    private View nowPlaying() {
        LinearLayout card = Ui.card(this, p, 14, 16);

        LinearLayout st = Ui.row(this);
        statusDot = new View(this);
        st.addView(statusDot, Ui.lp(Ui.dp(this, 8), Ui.dp(this, 8)));
        status = Ui.oneLine(Ui.text(this, "", 12, p.sub, false), TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = Ui.weight(1);
        slp.leftMargin = Ui.dp(this, 8);
        st.addView(status, slp);
        card.addView(st);

        LinearLayout info = Ui.row(this);
        FrameLayout coverBox = new FrameLayout(this);
        coverBox.setBackground(Neu.inset(this, p, 14));
        coverNote = new IconView(this, IconView.NOTE, p.sub);
        coverBox.addView(coverNote, new FrameLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        coverImg = new ImageView(this);
        coverImg.setContentDescription("Jaquette de l'album");
        coverBox.addView(coverImg, new FrameLayout.LayoutParams(MATCH, MATCH));
        info.addView(coverBox, Ui.lp(Ui.dp(this, 84), Ui.dp(this, 84)));

        LinearLayout texts = Ui.col(this);
        title = Ui.text(this, "", 17, p.text, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLineSpacing(0, 1.1f);
        texts.addView(title);
        artist = Ui.oneLine(Ui.text(this, "", 13, p.sub, false), TextUtils.TruncateAt.END);
        texts.addView(artist, Ui.top(this, MATCH, WRAP, 5));
        album = Ui.oneLine(Ui.text(this, "", 13, p.sub, false), TextUtils.TruncateAt.END);
        texts.addView(album, Ui.top(this, MATCH, WRAP, 3));
        LinearLayout.LayoutParams tlp = Ui.weight(1);
        tlp.leftMargin = Ui.dp(this, 14);
        info.addView(texts, tlp);
        card.addView(info, Ui.top(this, MATCH, WRAP, 10));

        bar = new NeuBar(this, p);
        card.addView(bar, Ui.top(this, MATCH, Ui.dp(this, 8), 12));

        LinearLayout times = Ui.row(this);
        pos = Ui.text(this, "--:--", 11, p.sub, false);
        count = Ui.text(this, "", 11, p.sub, false);
        count.setGravity(Gravity.CENTER);
        dur = Ui.text(this, "--:--", 11, p.sub, false);
        dur.setGravity(Gravity.RIGHT);
        times.addView(pos, Ui.weight(1));
        times.addView(count, Ui.weight(2));
        times.addView(dur, Ui.weight(1));
        card.addView(times, Ui.top(this, MATCH, WRAP, 6));

        LinearLayout ctrl = Ui.row(this);
        ctrl.setGravity(Gravity.CENTER);
        FrameLayout play = Ui.roundIcon(this, p, IconView.PLAY, p.onAccent, p.accent, 52, 22, "Lecture ou pause");
        playIcon = (IconView) play.getChildAt(0);
        play.setOnClickListener(v -> {
            PlayerService.send(this, PlayerService.A_TOGGLE);
            h.postDelayed(this::refresh, 150);
        });
        ctrl.addView(play);
        FrameLayout next = Ui.roundIcon(this, p, IconView.NEXT, p.text, p.bg, 44, 20, "Morceau suivant");
        ((LinearLayout.LayoutParams) next.getLayoutParams()).leftMargin = Ui.dp(this, 22);
        next.setOnClickListener(v -> PlayerService.send(this, PlayerService.A_NEXT));
        ctrl.addView(next);
        card.addView(ctrl, Ui.top(this, MATCH, WRAP, 10));
        return card;
    }

    private View program() {
        LinearLayout card = Ui.card(this, p, 12, 14);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, "Activer la programmation", 15, p.text, false), Ui.weight(1));
        enableSwitch = new NeuSwitch(this, p, Prefs.enabled(this), "Activer la programmation");
        enableSwitch.setListener(on -> {
            Prefs.setEnabled(this, on);
            applySchedule();
        });
        head.addView(enableSwitch);
        card.addView(head);

        timesRow = Ui.row(this);
        startValue = timeBox(timesRow, "DÉBUT", true);
        View gap = new View(this);
        timesRow.addView(gap, Ui.lp(Ui.dp(this, 12), 1));
        endValue = timeBox(timesRow, "FIN", false);
        card.addView(timesRow, Ui.top(this, MATCH, WRAP, 8));

        daysRow = Ui.row(this);
        String[] letters = {"L", "M", "M", "J", "V", "S", "D"};
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            FrameLayout cell = new FrameLayout(this);
            TextView b = Ui.pill(this, p, letters[i], 20);
            b.setContentDescription(Schedule.DAY_NAMES[i]);
            b.setOnClickListener(v -> {
                int d = Prefs.days(this) ^ (1 << idx);
                Prefs.setDays(this, d);
                applySchedule();
            });
            cell.addView(b, new FrameLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40), Gravity.CENTER));
            dayButtons[i] = b;
            daysRow.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1));
        }
        card.addView(daysRow, Ui.top(this, MATCH, WRAP, 12));
        return card;
    }

    private TextView timeBox(LinearLayout parent, String label, final boolean isStart) {
        LinearLayout box = Ui.col(this);
        Neu bg = Neu.inset(this, p, 14);
        box.setBackground(bg);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        box.setClickable(true);
        box.setFocusable(true);
        box.addView(Ui.text(this, label, 11, p.sub, true));
        TextView v = Ui.text(this, "", 26, p.text, true);
        box.addView(v, Ui.top(this, WRAP, WRAP, 4));
        box.setOnClickListener(x -> pickTime(isStart));
        parent.addView(box, Ui.weight(1));
        return v;
    }

    private View folder() {
        LinearLayout card = Ui.card(this, p, 12, 14);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(Neu.inset(this, p, 12));
        ic.addView(new IconView(this, IconView.FOLDER, p.accent),
                new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        card.addView(ic, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));

        LinearLayout texts = Ui.col(this);
        folderPath = Ui.oneLine(Ui.text(this, "", 14, p.text, false), TextUtils.TruncateAt.START);
        texts.addView(folderPath);
        folderInfo = Ui.oneLine(Ui.text(this, "", 12, p.sub, false), TextUtils.TruncateAt.END);
        texts.addView(folderInfo, Ui.top(this, MATCH, WRAP, 4));
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.leftMargin = Ui.dp(this, 12);
        lp.rightMargin = Ui.dp(this, 10);
        card.addView(texts, lp);

        TextView change = Ui.text(this, "Changer", 13, p.accent, true);
        change.setGravity(Gravity.CENTER);
        change.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        change.setBackground(Neu.button(this, p, 22));
        change.setClickable(true);
        change.setOnClickListener(v -> startActivity(new Intent(this, FolderActivity.class)));
        card.addView(change, Ui.lp(WRAP, Ui.dp(this, 44)));
        return card;
    }

    // ---------------------------------------------------------------- actions

    private void pickTime(final boolean isStart) {
        int cur = isStart ? Prefs.start(this) : Prefs.end(this);
        int theme = p.dark ? AlertDialog.THEME_HOLO_DARK : AlertDialog.THEME_HOLO_LIGHT;
        TimePickerDialog d = new TimePickerDialog(this, theme, (view, hour, minute) -> {
            int m = hour * 60 + minute;
            if (isStart) Prefs.setStart(this, m);
            else Prefs.setEnd(this, m);
            applySchedule();
        }, cur / 60, cur % 60, true);
        d.setTitle(isStart ? "Heure de début" : "Heure de fin");
        d.show();
    }

    private void applySchedule() {
        refreshSchedule();
        PlayerService.send(this, PlayerService.A_APPLY);
    }

    // ---------------------------------------------------------------- affichage

    private void refreshSchedule() {
        boolean on = Prefs.enabled(this);
        enableSwitch.set(on);
        startValue.setText(Schedule.hm(Prefs.start(this)));
        endValue.setText(Schedule.hm(Prefs.end(this)));
        timesRow.setAlpha(on ? 1f : 0.5f);
        daysRow.setAlpha(on ? 1f : 0.5f);
        int days = Prefs.days(this);
        for (int i = 0; i < 7; i++) Ui.setPill(this, p, dayButtons[i], (days & (1 << i)) != 0);
    }

    private void refresh() {
        PlayerService s = PlayerService.instance;
        boolean session = s != null && s.session;

        String st;
        int stColor;
        if (session && s.playing) {
            if (s.manual) st = "En lecture · lancée à la main";
            else st = "En lecture · arrêt à " + Schedule.hm(Prefs.end(this)) + (Prefs.fade(this) ? " avec fondu" : "");
            stColor = p.ok;
        } else if (session) {
            st = "En pause";
            stColor = p.sub;
        } else if (s != null && s.message != null) {
            st = s.message;
            stColor = p.sub;
        } else if (!Prefs.enabled(this)) {
            st = "Programmation désactivée";
            stColor = p.sub;
        } else {
            st = "En attente · " + Schedule.nextStartLabel(this);
            stColor = p.sub;
        }
        status.setText(st);
        status.setTextColor(stColor);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(stColor);
        statusDot.setBackground(dot);

        if (session && s.current != null) {
            title.setText(s.title);
            artist.setText(s.artist.isEmpty() ? " " : s.artist);
            album.setText(s.album.isEmpty() ? " " : s.album);
            int ps = s.position(), d = s.duration();
            pos.setText(Ui.mmss(ps));
            dur.setText(Ui.mmss(d));
            bar.setProgress(d > 0 && ps >= 0 ? ps / (float) d : 0);
            count.setText("Morceau " + s.index() + " sur " + s.total());
            setCover(s.cover);
        } else {
            title.setText("Aucune lecture");
            artist.setText(" ");
            album.setText(" ");
            pos.setText("--:--");
            dur.setText("--:--");
            bar.setProgress(0);
            count.setText("");
            setCover(null);
        }
        playIcon.setType(session && s.playing ? IconView.PAUSE : IconView.PLAY);

        String folder = Prefs.folder(this);
        folderPath.setText(folder);
        int n = Library.cachedCount(folder);
        if (n < 0) {
            folderInfo.setText("Recherche des morceaux…");
            scanFolder(folder);
        } else {
            SpannableStringBuilder sb = new SpannableStringBuilder(n + (n > 1 ? " morceaux" : " morceau"));
            if (s != null && s.analyzing && s.analyzeTotal > 0) {
                sb.append(" · ");
                int a = sb.length();
                sb.append("analyse ").append(String.valueOf(s.analyzedCount * 100 / s.analyzeTotal)).append(" %");
                sb.setSpan(new ForegroundColorSpan(p.accent), a, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            folderInfo.setText(sb);
        }
    }

    private void setCover(Bitmap b) {
        if (b == shownCover) return;
        shownCover = b;
        if (b == null) {
            coverImg.setImageDrawable(null);
            coverNote.setVisibility(View.VISIBLE);
        } else {
            int size = Ui.dp(this, 84);
            coverImg.setImageBitmap(Ui.rounded(b, size, Ui.dp(this, 14)));
            coverNote.setVisibility(View.INVISIBLE);
        }
    }

    private void scanFolder(final String folder) {
        if (folder.equals(scanning)) return;
        scanning = folder;
        new Thread(() -> {
            Library.load(folder);
            h.post(() -> scanning = null);
        }, "horamix-compte").start();
    }
}
