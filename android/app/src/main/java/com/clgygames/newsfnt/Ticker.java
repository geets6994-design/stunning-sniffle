package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.provider.Settings;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Le bandeau « EN DIRECT » qui défile en bas de l'écran. */
final class Ticker extends View {
    private final Paint bg = new Paint();
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final List<String> items = new ArrayList<>();
    private String line = "";
    private float offset;
    private long last;
    private boolean still;
    private int stillIndex;
    private long stillSince;

    Ticker(Context c) {
        super(c);
        bg.setColor(Theme.YELLOW);
        txt.setColor(Theme.ON_YELLOW);
        txt.setTypeface(Theme.display(c));
        txt.setTextSize(Theme.dp(c, 15));
        txt.setTextSkewX(-0.18f);
        badge.setColor(Theme.LIVE_RED);
        dot.setColor(Theme.ON_YELLOW);
        try {
            still = Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Exception ignored) {
        }
        setContentDescription("Bandeau en direct");
    }

    void setItems(List<String> list) {
        items.clear();
        for (String s : list) if (s != null && !s.isEmpty()) items.add(s.toUpperCase(Locale.FRANCE));
        StringBuilder sb = new StringBuilder();
        for (String s : items) sb.append(s).append("     ●     ");
        line = sb.toString();
        if (!items.isEmpty()) setContentDescription("En direct : " + String.join(". ", list));
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Theme.dp(getContext(), 36));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        float y = h / 2f - (txt.descent() + txt.ascent()) / 2f;

        // Badge fixe à gauche
        String live = "EN DIRECT";
        Paint bt = new Paint(txt);
        bt.setColor(Theme.TEXT);
        float pad = Theme.dp(getContext(), 10);
        float bw = bt.measureText(live) + pad * 2 + Theme.dp(getContext(), 12);
        r.set(0, 0, bw, h);
        c.drawRect(r, badge);
        long now = System.currentTimeMillis();
        Paint pulse = new Paint(Paint.ANTI_ALIAS_FLAG);
        pulse.setColor(Theme.TEXT);
        pulse.setAlpha(still ? 255 : (int) (140 + 115 * Math.abs(Math.sin(now / 400.0))));
        c.drawCircle(pad + Theme.dp(getContext(), 3), h / 2f, Theme.dp(getContext(), 3.5f), pulse);
        c.drawText(live, pad + Theme.dp(getContext(), 12), y, bt);

        c.save();
        c.clipRect(bw, 0, w, h);
        if (line.isEmpty()) {
            c.drawText("CHARGEMENT DU DIRECT…", bw + pad, y, txt);
        } else if (still) {
            if (now - stillSince > 4000) {
                stillIndex = (stillIndex + 1) % items.size();
                stillSince = now;
            }
            c.drawText(items.get(stillIndex % items.size()), bw + pad, y, txt);
            postInvalidateDelayed(1000);
        } else {
            float lw = txt.measureText(line);
            float dt = last == 0 ? 0 : (now - last) / 1000f;
            last = now;
            offset += dt * Theme.dp(getContext(), 48);
            if (offset > lw) offset -= lw;
            float x = bw + pad - offset;
            while (x < w) {
                c.drawText(line, x, y, txt);
                x += lw;
            }
        }
        c.restore();
        if (!still && isShown()) postInvalidateOnAnimation();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        last = 0;
        invalidate();
    }
}
