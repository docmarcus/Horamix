package fr.lecandy.horamix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Barre de progression du morceau, en creux. */
final class NeuBar extends View {
    private final Pal pal;
    private final Neu track;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float progress;

    NeuBar(Context c, Pal pal) {
        super(c);
        this.pal = pal;
        track = new Neu(c, pal, Neu.INSET, 4, 1.5f, 3);
        track.setCallback(this);
        paint.setColor(pal.accent);
    }

    void setProgress(float p) {
        p = Math.max(0, Math.min(1, p));
        if (Math.abs(p - progress) > 0.001f) {
            progress = p;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        track.setBounds(0, 0, getWidth(), getHeight());
        track.draw(c);
        if (progress > 0) {
            float h = getHeight();
            r.set(0, 0, Math.max(h, getWidth() * progress), h);
            c.drawRoundRect(r, h / 2, h / 2, paint);
        }
    }
}
