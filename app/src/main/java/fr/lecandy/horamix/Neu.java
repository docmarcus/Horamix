package fr.lecandy.horamix;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewParent;

/**
 * Fond « neumorphique » : forme en relief (ombre sombre en bas à droite, claire en haut à gauche)
 * ou en creux (ombres intérieures). Android 4.4 n'a pas d'ombres natives : tout est dessiné ici,
 * en rendu logiciel (accélération matérielle coupée dans le manifeste, nécessaire au flou).
 * Les ombres débordent de la vue : les parents ont clipChildren = false.
 */
final class Neu extends Drawable {
    static final int RAISED = 0;
    static final int INSET = 1;

    private final Pal pal;
    private final int mode;
    private final float radius, dist, blur;
    private int fill;
    private boolean pressable;
    private boolean pressed;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    Neu(Context c, Pal pal, int mode, float radiusDp, float distDp, float blurDp) {
        float d = c.getResources().getDisplayMetrics().density;
        this.pal = pal;
        this.mode = mode;
        this.radius = radiusDp * d;
        this.dist = distDp * d;
        this.blur = Math.max(1f, blurDp * d);
        this.fill = pal.bg;
        shadowPaint.setMaskFilter(new BlurMaskFilter(this.blur, BlurMaskFilter.Blur.NORMAL));
    }

    /** Raccourcis : carte, petit bouton, creux. */
    static Neu card(Context c, Pal p) { return new Neu(c, p, RAISED, 20, 6, 12); }
    static Neu button(Context c, Pal p, float r) { return new Neu(c, p, RAISED, r, 4, 8).pressable(); }
    static Neu inset(Context c, Pal p, float r) { return new Neu(c, p, INSET, r, 3, 5); }

    Neu fill(int color) {
        if (fill != color) {
            fill = color;
            invalidateAll();
        }
        return this;
    }

    /** Le bouton passe en creux quand on appuie dessus. */
    Neu pressable() {
        pressable = true;
        return this;
    }

    @Override
    public void draw(Canvas c) {
        rect.set(getBounds());
        if (rect.width() <= 0 || rect.height() <= 0) return;
        float r = Math.min(radius, Math.min(rect.width(), rect.height()) / 2f);
        boolean inset = mode == INSET || (pressable && pressed);
        if (!inset) {
            shadow(c, r, pal.shadowDark, dist);
            shadow(c, r, pal.shadowLight, -dist);
            fillPaint.setColor(fill);
            c.drawRoundRect(rect, r, r, fillPaint);
        } else {
            fillPaint.setColor(fill);
            c.drawRoundRect(rect, r, r, fillPaint);
            int save = c.save();
            Path clip = new Path();
            clip.addRoundRect(rect, r, r, Path.Direction.CW);
            c.clipPath(clip);
            Path frame = new Path();
            frame.setFillType(Path.FillType.EVEN_ODD);
            RectF outer = new RectF(rect);
            outer.inset(-blur * 4, -blur * 4);
            frame.addRect(outer, Path.Direction.CW);
            frame.addRoundRect(rect, r, r, Path.Direction.CW);
            float d = Math.max(1f, dist);
            shadowPaint.setColor(pal.shadowDark);
            c.save();
            c.translate(d, d);
            c.drawPath(frame, shadowPaint);
            c.restore();
            shadowPaint.setColor(pal.shadowLight);
            c.save();
            c.translate(-d, -d);
            c.drawPath(frame, shadowPaint);
            c.restore();
            c.restoreToCount(save);
        }
    }

    private void shadow(Canvas c, float r, int color, float off) {
        shadowPaint.setColor(color);
        c.save();
        c.translate(off, off);
        c.drawRoundRect(rect, r, r, shadowPaint);
        c.restore();
    }

    @Override
    public boolean isStateful() {
        return pressable;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean p = false;
        for (int s : state) if (s == android.R.attr.state_pressed) p = true;
        if (p != pressed) {
            pressed = p;
            invalidateAll();
            return true;
        }
        return false;
    }

    /** Redessine aussi le parent, puisque les ombres dépassent de la vue. */
    void invalidateAll() {
        invalidateSelf();
        Object cb = getCallback();
        if (cb instanceof View) {
            ViewParent vp = ((View) cb).getParent();
            if (vp instanceof View) ((View) vp).invalidate();
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
