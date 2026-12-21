package fr.lecandy.horamix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Interrupteur en creux avec un bouton rond. */
final class NeuSwitch extends View {
    interface Listener { void onChange(boolean on); }

    private final Pal pal;
    private final Neu track;
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private boolean on;
    private Listener listener;

    NeuSwitch(Context c, Pal pal, boolean on, String label) {
        super(c);
        this.pal = pal;
        this.on = on;
        this.d = c.getResources().getDisplayMetrics().density;
        track = new Neu(c, pal, Neu.INSET, 15, 2, 4);
        track.setCallback(this);
        setClickable(true);
        setFocusable(true);
        setContentDescription(label);
        setOnClickListener(v -> {
            set(!this.on);
            if (listener != null) listener.onChange(this.on);
        });
    }

    void setListener(Listener l) { listener = l; }

    void set(boolean v) {
        on = v;
        invalidate();
        if (getParent() instanceof View) ((View) getParent()).invalidate();
    }

    boolean isOn() { return on; }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Math.round(58 * d), Math.round(44 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        int tw = Math.round(54 * d), th = Math.round(30 * d);
        int left = getWidth() - tw, top = (getHeight() - th) / 2;
        track.fill(on ? pal.accent : pal.bg);
        track.setBounds(left, top, left + tw, top + th);
        track.draw(c);
        knob.setColor(on ? pal.onAccent : pal.sub);
        float kr = 12 * d, pad = 3 * d;
        float cx = on ? left + tw - pad - kr : left + pad + kr;
        c.drawCircle(cx, top + th / 2f, kr, knob);
    }
}
