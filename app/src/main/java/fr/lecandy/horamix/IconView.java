package fr.lecandy.horamix;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Petites icônes dessinées au trait (Android 4.4 ne connaît pas les icônes vectorielles). */
final class IconView extends View {
    static final int MOON = 0, SUN = 1, GEAR = 2, PLAY = 3, PAUSE = 4, NEXT = 5,
            FOLDER = 6, BACK = 7, CHEVRON = 8, UP = 9, NOTE = 10, LOGO = 11;

    private int type;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint second = new Paint(Paint.ANTI_ALIAS_FLAG);

    IconView(Context c, int type, int color) {
        super(c);
        this.type = type;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        second.setStyle(Paint.Style.STROKE);
        second.setStrokeCap(Paint.Cap.ROUND);
        second.setStrokeJoin(Paint.Join.ROUND);
        setColor(color);
        second.setColor(color);
    }

    /** Couleur des aiguilles du logo. */
    void setSecondColor(int color) {
        second.setColor(color);
        invalidate();
    }

    void setColor(int color) {
        stroke.setColor(color);
        fill.setColor(color);
        invalidate();
    }

    void setType(int t) {
        if (t != type) {
            type = t;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        if (s <= 0) return;
        c.save();
        c.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        c.scale(s, s);
        Path p = new Path();
        switch (type) {
            case MOON: {
                Path a = new Path();
                a.addCircle(12, 12, 8.5f, Path.Direction.CW);
                Path b = new Path();
                b.addCircle(17, 7.5f, 7f, Path.Direction.CW);
                a.op(b, Path.Op.DIFFERENCE);
                c.drawPath(a, stroke);
                break;
            }
            case SUN:
                c.drawCircle(12, 12, 4, stroke);
                for (int i = 0; i < 8; i++) {
                    double ang = Math.PI / 4 * i;
                    float cx = (float) Math.cos(ang), cy = (float) Math.sin(ang);
                    c.drawLine(12 + cx * 7, 12 + cy * 7, 12 + cx * 9.5f, 12 + cy * 9.5f, stroke);
                }
                break;
            case GEAR:
                c.drawCircle(12, 12, 3, stroke);
                c.drawCircle(12, 12, 7, stroke);
                stroke.setStrokeWidth(3f);
                for (int i = 0; i < 8; i++) {
                    double ang = Math.PI / 4 * i;
                    float cx = (float) Math.cos(ang), cy = (float) Math.sin(ang);
                    c.drawLine(12 + cx * 8, 12 + cy * 8, 12 + cx * 10, 12 + cy * 10, stroke);
                }
                stroke.setStrokeWidth(2f);
                break;
            case PLAY:
                p.moveTo(8, 5); p.lineTo(8, 19); p.lineTo(19, 12); p.close();
                c.drawPath(p, fill);
                break;
            case PAUSE:
                c.drawRoundRect(new RectF(6, 5, 10, 19), 1, 1, fill);
                c.drawRoundRect(new RectF(14, 5, 18, 19), 1, 1, fill);
                break;
            case NEXT:
                p.moveTo(6, 6); p.lineTo(6, 18); p.lineTo(14.5f, 12); p.close();
                c.drawPath(p, fill);
                c.drawRoundRect(new RectF(16, 6, 18.5f, 18), 1, 1, fill);
                break;
            case FOLDER:
                p.moveTo(3, 6.5f); p.lineTo(9, 6.5f); p.lineTo(11, 8.5f); p.lineTo(21, 8.5f);
                p.lineTo(21, 19); p.lineTo(3, 19); p.close();
                c.drawPath(p, stroke);
                break;
            case BACK:
                p.moveTo(15, 18); p.lineTo(9, 12); p.lineTo(15, 6);
                c.drawPath(p, stroke);
                break;
            case CHEVRON:
                p.moveTo(9, 18); p.lineTo(15, 12); p.lineTo(9, 6);
                c.drawPath(p, stroke);
                break;
            case UP:
                p.moveTo(12, 19); p.lineTo(12, 5);
                p.moveTo(5, 12); p.lineTo(12, 5); p.lineTo(19, 12);
                c.drawPath(p, stroke);
                break;
            case LOGO: {
                // Logo C : croche dont la tête est une petite horloge (dessin sur 100 unités)
                c.scale(0.24f, 0.24f);
                stroke.setStrokeWidth(7f);
                second.setStrokeWidth(6f);
                c.drawCircle(38, 66, 17, stroke);
                p.moveTo(38, 66); p.lineTo(38, 57); p.moveTo(38, 66); p.lineTo(45, 66);
                c.drawPath(p, second);
                Path stem = new Path();
                stem.moveTo(55, 64); stem.lineTo(55, 16);
                stem.cubicTo(68, 20, 75, 30, 70, 45);
                c.drawPath(stem, stroke);
                stroke.setStrokeWidth(2f);
                break;
            }
            case NOTE:
                p.moveTo(9, 18); p.lineTo(9, 5); p.lineTo(21, 3); p.lineTo(21, 16);
                c.drawPath(p, stroke);
                c.drawCircle(6, 18, 3, stroke);
                c.drawCircle(18, 16, 3, stroke);
                break;
        }
        c.restore();
    }
}
