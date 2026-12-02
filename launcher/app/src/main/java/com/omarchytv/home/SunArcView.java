package com.omarchytv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Small sunrise / sunset graphic for the weather panel: a dashed horizon, an arc for the sun's path,
 * and a dot where the sun is now. Times are drawn under each end of the arc.
 */
final class SunArcView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arc = new Path();
    private final RectF oval = new RectF();

    private String rise = "", set = "";
    /** 0 = sunrise, 1 = sunset; below 0 or above 1 means night. */
    private float progress = -1f;
    private int color = 0xFFFFFFFF, textColor = 0xFFCCCCCC;
    private boolean night;
    /** Moon phase: 0 = new, 0.5 = full, back to 1 = new. */
    private float phase;
    private boolean flip;
    private final Path lit = new Path();
    private final RectF ell = new RectF(), disc = new RectF();

    /** Moon phase 0..1 for a time in ms (mean synodic month from the new moon of 6 Jan 2000, 18:14 UTC). */
    static float moonPhase(long utcMs) {
        double days = (utcMs - 947182440000L) / 86400000.0;
        double p = (days / 29.530588853) % 1.0;
        return (float) (p < 0 ? p + 1 : p);
    }

    SunArcView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2f * getResources().getDisplayMetrics().density);
        dot.setStyle(Paint.Style.FILL);
        txt.setTextSize(12f * getResources().getDisplayMetrics().density);
    }

    void set(String sunrise, String sunset, float progress, int accent, int textColor,
             boolean night, float phase, boolean southern) {
        this.night = night;
        this.phase = phase;
        this.flip = southern;
        set(sunrise, sunset, progress, accent, textColor);
    }

    void set(String sunrise, String sunset, float progress, int accent, int textColor) {
        this.rise = sunrise;
        this.set = sunset;
        this.progress = progress;
        this.color = accent;
        this.textColor = textColor;
        invalidate();
    }

    /** Minutes since midnight to a progress value: 0 at sunrise, 1 at sunset. */
    static float progressOf(int nowMin, int riseMin, int setMin) {
        if (setMin <= riseMin) return -1f;
        return (nowMin - riseMin) / (float) (setMin - riseMin);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int hh = (int) (64f * getResources().getDisplayMetrics().density);
        setMeasuredDimension(resolveSize(0, w), resolveSize(hh, h));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight();
        float textH = 14f * d;
        float horizon = h - textH - 4f * d;
        float pad = 16f * d;
        float r = Math.max(10f * d, Math.min((w - 2 * pad) / 2f, horizon - 4f * d));
        float cx = w / 2f;

        // horizon
        line.setColor(textColor);
        line.setAlpha(90);
        line.setPathEffect(new android.graphics.DashPathEffect(new float[]{6f * d, 6f * d}, 0));
        cv.drawLine(pad * 0.4f, horizon, w - pad * 0.4f, horizon, line);

        // path of the sun (upper half of a circle)
        oval.set(cx - r, horizon - r, cx + r, horizon + r);
        arc.reset();
        arc.addArc(oval, 180f, 180f);
        line.setPathEffect(null);
        line.setColor(color);
        line.setAlpha(120);
        cv.drawPath(arc, line);

        // the sun (or the moon at night) now
        if (progress >= 0f && progress <= 1f) {
            double a = Math.PI * (1.0 - progress);
            float sx = (float) (cx + r * Math.cos(a));
            float sy = (float) (horizon - r * Math.sin(a));
            if (night) {
                drawMoon(cv, sx, sy, 7f * d);
            } else {
                dot.setColor(color);
                dot.setAlpha(60);
                cv.drawCircle(sx, sy, 9f * d, dot);
                dot.setAlpha(255);
                cv.drawCircle(sx, sy, 5f * d, dot);
            }
        }

        // times under the ends of the arc
        txt.setColor(textColor);
        float ty = h - 3f * d;
        txt.setTextAlign(Paint.Align.LEFT);
        cv.drawText("↑ " + rise, 0, ty, txt);
        txt.setTextAlign(Paint.Align.RIGHT);
        cv.drawText("↓ " + set, w, ty, txt);
    }

    /** A moon disc with its lit part drawn for the current phase. */
    private void drawMoon(Canvas cv, float x, float y, float rad) {
        dot.setColor(color);
        dot.setAlpha(55);
        cv.drawCircle(x, y, rad, dot);          // dark side, faint
        double c = Math.cos(2 * Math.PI * phase);   // 1 new .. -1 full
        float w = (float) Math.abs(c) * rad;
        boolean waxing = phase < 0.5f;
        disc.set(x - rad, y - rad, x + rad, y + rad);
        ell.set(x - w, y - rad, x + w, y + rad);
        lit.reset();
        lit.arcTo(disc, -90f, 180f);                       // right half, top to bottom
        lit.arcTo(ell, 90f, c > 0 ? -180f : 180f);        // terminator back to the top
        lit.close();
        dot.setAlpha(255);
        cv.save();
        if (waxing == flip) cv.scale(-1f, 1f, x, y);       // waning (north) or waxing (south) lights the left
        cv.drawPath(lit, dot);
        cv.restore();
    }
}
