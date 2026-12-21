package fr.lecandy.horamix;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Petits outils pour construire les écrans en code. */
final class Ui {
    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static TextView oneLine(TextView t, TextUtils.TruncateAt where) {
        t.setSingleLine(true);
        t.setEllipsize(where);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    static LinearLayout.LayoutParams top(Context c, int w, int h, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(c, topDp);
        return p;
    }

    /** Carte en relief avec marges intérieures. */
    static LinearLayout card(Context c, Pal p, float padV, float padH) {
        LinearLayout l = col(c);
        l.setBackground(Neu.card(c, p));
        l.setPadding(dp(c, padH), dp(c, padV), dp(c, padH), dp(c, padV));
        return l;
    }

    /** Bouton rond en relief contenant une icône. */
    static FrameLayout roundIcon(Context c, Pal p, int icon, int iconColor, int bg, float sizeDp, float iconDp, String label) {
        FrameLayout f = new FrameLayout(c);
        Neu n = Neu.button(c, p, sizeDp / 2).fill(bg);
        f.setBackground(n);
        f.setClickable(true);
        f.setFocusable(true);
        f.setContentDescription(label);
        IconView iv = new IconView(c, icon, iconColor);
        f.addView(iv, new FrameLayout.LayoutParams(dp(c, iconDp), dp(c, iconDp), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return f;
    }

    /** Pastille sélectionnable (jours, durées, thème) : en relief bleue si choisie, en creux sinon. */
    static TextView pill(Context c, Pal p, String label, float radiusDp) {
        TextView t = text(c, label, 14, p.sub, true);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setFocusable(true);
        t.setTag(R_RADIUS, radiusDp);
        return t;
    }

    private static final int R_RADIUS = 0x7f0f0001;

    static void setPill(Context c, Pal p, TextView t, boolean selected) {
        Object r = t.getTag(R_RADIUS);
        float radius = r instanceof Float ? (Float) r : 14f;
        Neu n = selected ? Neu.button(c, p, radius).fill(p.accent) : Neu.inset(c, p, radius);
        t.setBackground(n);
        t.setTextColor(selected ? p.onAccent : p.sub);
        t.setSelected(selected);
        if (t.getParent() instanceof View) ((View) t.getParent()).invalidate();
    }

    /** Coupe le rognage partout : les ombres doivent pouvoir dépasser. */
    static void noClip(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            g.setClipChildren(false);
            g.setClipToPadding(false);
            for (int i = 0; i < g.getChildCount(); i++) noClip(g.getChildAt(i));
        }
    }

    static void windowBg(Activity a, Pal p) {
        a.getWindow().setBackgroundDrawable(new ColorDrawable(p.bg));
    }

    /** Jaquette recadrée en carré aux coins arrondis. */
    static Bitmap rounded(Bitmap src, int size, float radius) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        BitmapShader sh = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float scale = Math.max(size / (float) src.getWidth(), size / (float) src.getHeight());
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate((size - src.getWidth() * scale) / 2f, (size - src.getHeight() * scale) / 2f);
        sh.setLocalMatrix(m);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setShader(sh);
        c.drawRoundRect(new RectF(0, 0, size, size), radius, radius, paint);
        return out;
    }

    static String mmss(int ms) {
        if (ms < 0) return "--:--";
        int s = ms / 1000;
        return String.format(java.util.Locale.FRANCE, "%d:%02d", s / 60, s % 60);
    }
}
