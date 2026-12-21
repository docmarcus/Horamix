package fr.lecandy.horamix;

import android.app.Activity;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Navigateur de dossiers (Android 4.4 n'a pas de sélecteur de dossier intégré). */
public class FolderActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private Pal p;
    private final Handler h = new Handler();
    private File current; // null = liste des mémoires
    private volatile int generation;
    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    private TextView pathText, useButton, useInfo;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Pal.get(this);
        Ui.windowBg(this, p);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(p.bg);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));

        LinearLayout head = Ui.row(this);
        FrameLayout back = Ui.roundIcon(this, p, IconView.BACK, p.sub, p.bg, 44, 20, "Retour");
        back.setOnClickListener(v -> finish());
        head.addView(back);
        LinearLayout.LayoutParams tl = Ui.weight(1);
        tl.leftMargin = Ui.dp(this, 12);
        head.addView(Ui.text(this, "Choisir le dossier", 20, p.text, true), tl);
        root.addView(head);

        pathText = Ui.oneLine(Ui.text(this, "", 14, p.text, false), TextUtils.TruncateAt.START);
        pathText.setGravity(Gravity.CENTER_VERTICAL);
        pathText.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        pathText.setBackground(Neu.inset(this, p, 14));
        root.addView(pathText, Ui.top(this, MATCH, Ui.dp(this, 44), 16));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        int sp = Ui.dp(this, 14);
        scroll.setPadding(sp, sp, sp, sp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(MATCH, 0, 1);
        slp.topMargin = Ui.dp(this, 2);
        slp.leftMargin = -sp;
        slp.rightMargin = -sp;
        LinearLayout card = Ui.card(this, p, 6, 8);
        list = Ui.col(this);
        card.addView(list);
        scroll.addView(card, new ScrollView.LayoutParams(MATCH, WRAP));
        root.addView(scroll, slp);

        useButton = Ui.text(this, "", 15, p.onAccent, true);
        useButton.setGravity(Gravity.CENTER);
        useButton.setBackground(Neu.button(this, p, 26).fill(p.accent));
        useButton.setClickable(true);
        useButton.setOnClickListener(v -> choose());
        root.addView(useButton, Ui.top(this, MATCH, Ui.dp(this, 52), 6));
        useInfo = Ui.text(this, "", 12, p.sub, false);
        useInfo.setGravity(Gravity.CENTER);
        root.addView(useInfo, Ui.top(this, MATCH, WRAP, 8));

        Ui.noClip(root);
        scroll.setClipChildren(true);
        setContentView(root);

        File start = new File(Prefs.folder(this));
        open(start.isDirectory() ? start : null);
    }

    /** Mémoire interne et carte SD (le GT-N7105 a un lecteur de carte). */
    private Map<String, File> roots() {
        Map<String, File> r = new LinkedHashMap<>();
        r.put("Mémoire interne", Environment.getExternalStorageDirectory());
        List<String> extra = new ArrayList<>();
        String sec = System.getenv("SECONDARY_STORAGE");
        if (sec != null) for (String s : sec.split(":")) if (!s.isEmpty()) extra.add(s);
        extra.add("/storage/extSdCard");
        extra.add("/storage/sdcard1");
        for (String s : extra) {
            File f = new File(s);
            if (f.isDirectory() && f.canRead() && f.list() != null && !r.containsValue(f)) {
                r.put("Carte SD", f);
                break;
            }
        }
        return r;
    }

    private void open(File dir) {
        current = dir;
        final int gen = ++generation;
        list.removeAllViews();

        if (dir == null) {
            pathText.setText("Mémoires du téléphone");
            for (Map.Entry<String, File> e : roots().entrySet()) addRow(e.getKey(), e.getValue(), gen, true);
            useButton.setText("Choisis un dossier");
            useButton.setAlpha(0.5f);
            useInfo.setText(" ");
            Ui.noClip(list);
            return;
        }

        pathText.setText(dir.getAbsolutePath());
        addParentRow();
        List<File> subs = Library.subdirs(dir);
        for (File f : subs) addRow(f.getName(), f, gen, true);
        if (subs.isEmpty()) {
            TextView none = Ui.text(this, "Aucun sous-dossier", 13, p.sub, false);
            none.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), 0, Ui.dp(this, 16));
            list.addView(none);
        }
        useButton.setText("Utiliser « " + dir.getName() + " »");
        useButton.setAlpha(1f);
        useInfo.setText("Recherche des morceaux…");
        pool.execute(() -> {
            if (gen != generation) return;
            final int n = Library.count(dir, 0);
            h.post(() -> {
                if (gen == generation) useInfo.setText(plural(n) + ", sous-dossiers compris");
            });
        });
        Ui.noClip(list);
    }

    private boolean isRoot(File dir) {
        for (File r : roots().values()) if (r.getAbsolutePath().equals(dir.getAbsolutePath())) return true;
        return false;
    }

    private void addParentRow() {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        row.setClickable(true);
        row.addView(new IconView(this, IconView.UP, p.sub), Ui.lp(Ui.dp(this, 20), Ui.dp(this, 20)));
        TextView t = Ui.text(this, "Dossier parent", 14, p.sub, false);
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.leftMargin = Ui.dp(this, 12);
        row.addView(t, lp);
        row.setOnClickListener(v -> {
            File parent = current.getParentFile();
            if (isRoot(current) || parent == null || !parent.canRead()) open(null);
            else open(parent);
        });
        list.addView(row, Ui.lp(MATCH, Ui.dp(this, 52)));
    }

    private void addRow(String name, final File dir, final int gen, boolean countIt) {
        if (list.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(p.line);
            list.addView(line, Ui.lp(MATCH, Math.max(1, Ui.dp(this, 1))));
        }
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        row.setClickable(true);

        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(Neu.inset(this, p, 10));
        ic.addView(new IconView(this, IconView.FOLDER, p.accent),
                new FrameLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16), Gravity.CENTER));
        row.addView(ic, Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32)));

        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.oneLine(Ui.text(this, name, 15, p.text, false), TextUtils.TruncateAt.END));
        final TextView info = Ui.oneLine(Ui.text(this, "…", 12, p.sub, false), TextUtils.TruncateAt.END);
        texts.addView(info, Ui.top(this, MATCH, WRAP, 3));
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.leftMargin = Ui.dp(this, 12);
        row.addView(texts, lp);
        row.addView(new IconView(this, IconView.CHEVRON, p.sub), Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        row.setOnClickListener(v -> open(dir));
        list.addView(row, Ui.lp(MATCH, Ui.dp(this, 58)));

        if (countIt) {
            pool.execute(() -> {
                if (gen != generation) return;
                final int n = Library.count(dir, 0);
                final int subs = Library.subdirs(dir).size();
                h.post(() -> {
                    if (gen != generation) return;
                    String s = plural(n);
                    if (subs > 0) s += " · " + subs + (subs > 1 ? " sous-dossiers" : " sous-dossier");
                    info.setText(s);
                });
            });
        }
    }

    @Override
    protected void onDestroy() {
        generation++;
        pool.shutdownNow();
        super.onDestroy();
    }

    private static String plural(int n) {
        return n + (n > 1 ? " morceaux" : " morceau");
    }

    private void choose() {
        if (current == null) return;
        Prefs.setFolder(this, current.getAbsolutePath());
        PlayerService.send(this, PlayerService.A_FOLDER);
        finish();
    }
}
