package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Icônes dessinées (trait unique, 2 dp), pas d'emoji. */
final class Icon extends View {
    static final int NEWS = 0, SHOP = 1, PLAY = 2, TIP = 3, USER = 4, REFRESH = 5, STAR = 6, BACK = 7, FLAME = 8, CLOCK = 9, HOME = 10, SEARCH = 11, CHEVRON = 12;

    private int type;
    private int color = Theme.TEXT;
    private boolean filled;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Icon(Context c, int type) {
        super(c);
        this.type = type;
        p.setStrokeWidth(Theme.dp(c, 2.2f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    Icon set(int color, boolean filled) {
        this.color = color;
        this.filled = filled;
        invalidate();
        return this;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h) * 0.78f;
        float ox = (w - s) / 2f, oy = (h - s) / 2f;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        path.reset();
        switch (type) {
            case NEWS: // écran télé + antenne
                r.set(ox + s * .08f, oy + s * .32f, ox + s * .92f, oy + s * .92f);
                if (filled) { p.setStyle(Paint.Style.FILL_AND_STROKE); }
                c.drawRoundRect(r, s * .1f, s * .1f, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(ox + s * .32f, oy + s * .08f, ox + s * .5f, oy + s * .3f, p);
                c.drawLine(ox + s * .68f, oy + s * .08f, ox + s * .5f, oy + s * .3f, p);
                break;
            case SHOP: // sac
                r.set(ox + s * .12f, oy + s * .34f, ox + s * .88f, oy + s * .94f);
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawRoundRect(r, s * .08f, s * .08f, p);
                p.setStyle(Paint.Style.STROKE);
                r.set(ox + s * .32f, oy + s * .06f, ox + s * .68f, oy + s * .56f);
                c.drawArc(r, 180, 180, false, p);
                break;
            case PLAY:
                r.set(ox + s * .04f, oy + s * .16f, ox + s * .96f, oy + s * .84f);
                c.drawRoundRect(r, s * .18f, s * .18f, p);
                path.moveTo(ox + s * .42f, oy + s * .35f);
                path.lineTo(ox + s * .68f, oy + s * .5f);
                path.lineTo(ox + s * .42f, oy + s * .65f);
                path.close();
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case TIP: // ampoule
                r.set(ox + s * .2f, oy + s * .04f, ox + s * .8f, oy + s * .64f);
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawOval(r, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(ox + s * .36f, oy + s * .78f, ox + s * .64f, oy + s * .78f, p);
                c.drawLine(ox + s * .4f, oy + s * .94f, ox + s * .6f, oy + s * .94f, p);
                break;
            case USER:
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawCircle(ox + s * .5f, oy + s * .3f, s * .2f, p);
                r.set(ox + s * .12f, oy + s * .58f, ox + s * .88f, oy + s * 1.2f);
                c.drawArc(r, 180, 180, filled, p);
                break;
            case REFRESH:
                r.set(ox + s * .12f, oy + s * .12f, ox + s * .88f, oy + s * .88f);
                c.drawArc(r, -60, 290, false, p);
                path.moveTo(ox + s * .62f, oy + s * .02f);
                path.lineTo(ox + s * .74f, oy + s * .2f);
                path.lineTo(ox + s * .54f, oy + s * .26f);
                c.drawPath(path, p);
                break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double a = Math.PI / 2 + i * Math.PI / 5;
                    float rad = (i % 2 == 0 ? .48f : .2f) * s;
                    float x = (float) (ox + s * .5f + Math.cos(a) * rad);
                    float y = (float) (oy + s * .52f - Math.sin(a) * rad);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case BACK:
                c.drawLine(ox + s * .2f, oy + s * .5f, ox + s * .85f, oy + s * .5f, p);
                c.drawLine(ox + s * .2f, oy + s * .5f, ox + s * .46f, oy + s * .22f, p);
                c.drawLine(ox + s * .2f, oy + s * .5f, ox + s * .46f, oy + s * .78f, p);
                break;
            case FLAME:
                path.moveTo(ox + s * .5f, oy + s * .02f);
                path.cubicTo(ox + s * .95f, oy + s * .4f, ox + s * .9f, oy + s * .98f, ox + s * .5f, oy + s * .98f);
                path.cubicTo(ox + s * .1f, oy + s * .98f, ox + s * .08f, oy + s * .55f, ox + s * .3f, oy + s * .38f);
                path.cubicTo(ox + s * .32f, oy + s * .55f, ox + s * .4f, oy + s * .6f, ox + s * .45f, oy + s * .6f);
                path.cubicTo(ox + s * .4f, oy + s * .4f, ox + s * .42f, oy + s * .2f, ox + s * .5f, oy + s * .02f);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case CLOCK:
                c.drawCircle(ox + s * .5f, oy + s * .5f, s * .44f, p);
                c.drawLine(ox + s * .5f, oy + s * .5f, ox + s * .5f, oy + s * .24f, p);
                c.drawLine(ox + s * .5f, oy + s * .5f, ox + s * .7f, oy + s * .6f, p);
                break;
            case HOME:
                path.moveTo(ox + s * .08f, oy + s * .46f);
                path.lineTo(ox + s * .5f, oy + s * .08f);
                path.lineTo(ox + s * .92f, oy + s * .46f);
                path.lineTo(ox + s * .92f, oy + s * .94f);
                path.lineTo(ox + s * .62f, oy + s * .94f);
                path.lineTo(ox + s * .62f, oy + s * .64f);
                path.lineTo(ox + s * .38f, oy + s * .64f);
                path.lineTo(ox + s * .38f, oy + s * .94f);
                path.lineTo(ox + s * .08f, oy + s * .94f);
                path.close();
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case SEARCH:
                c.drawCircle(ox + s * .42f, oy + s * .42f, s * .3f, p);
                c.drawLine(ox + s * .64f, oy + s * .64f, ox + s * .92f, oy + s * .92f, p);
                break;
            case CHEVRON:
                c.drawLine(ox + s * .38f, oy + s * .2f, ox + s * .68f, oy + s * .5f, p);
                c.drawLine(ox + s * .68f, oy + s * .5f, ox + s * .38f, oy + s * .8f, p);
                break;
            default:
                break;
        }
    }
}
