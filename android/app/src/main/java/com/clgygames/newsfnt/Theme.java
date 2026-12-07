package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Habillage « chaîne info » aux couleurs du jeu. */
final class Theme {
    // Plateau de nuit
    static final int NIGHT = 0xFF14063A;
    static final int NIGHT_2 = 0xFF1A0848;
    static final int PANEL = 0xFF2A0E70;
    static final int PANEL_HI = 0xFF4313A8;
    static final int LINE = 0x33FFFFFF;
    // Antenne
    static final int YELLOW = 0xFFFFD21E;
    static final int ON_YELLOW = 0xFF1C0A45;
    static final int SKY = 0xFF39C6FF;
    static final int TEXT = 0xFFFFFFFF;
    static final int TEXT_2 = 0xFFC9BBEF;
    static final int LIVE_RED = 0xFFE0213F;
    static final int OK_GREEN = 0xFF55E39B;
    static final int GLOW = 0xFFA15CFF;
    // Rareté
    static final int R_COMMON = 0xFFB8B8C8;
    static final int R_UNCOMMON = 0xFF69BB1E;
    static final int R_RARE = 0xFF2CC3FC;
    static final int R_EPIC = 0xFFB238F7;
    static final int R_LEGENDARY = 0xFFF0762F;
    static final int R_MYTHIC = 0xFFF4C43B;

    private static Typeface display;

    private Theme() {}

    static Typeface display(Context c) {
        if (display == null) {
            try {
                display = Typeface.createFromAsset(c.getAssets(), "anton.ttf");
            } catch (Exception e) {
                display = Typeface.create("sans-serif-condensed", Typeface.BOLD);
            }
        }
        return display;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable box(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    static GradientDrawable stroke(int fill, float radius, int stroke, int w) {
        GradientDrawable g = box(fill, radius);
        g.setStroke(w, stroke);
        return g;
    }

    static GradientDrawable vertical(int top, int bottom, float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setCornerRadius(radius);
        return g;
    }

    /** Titre d'antenne : condensé, penché comme un habillage télé. */
    static TextView headline(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s.toUpperCase(Locale.FRANCE));
        t.setTypeface(display(c));
        t.setTextSize(sp);
        t.setTextColor(color);
        t.getPaint().setTextSkewX(-0.14f);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 0.95f);
        return t;
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.18f);
        return t;
    }

    static TextView bold(Context c, String s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    static TextView lines(TextView t, int n) {
        t.setMaxLines(n);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** Bouton plein jaune (action principale) ou contour. */
    static TextView button(Context c, String s, boolean primary, View.OnClickListener l) {
        TextView b = headline(c, s, 18, primary ? ON_YELLOW : TEXT);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
        b.setBackground(primary ? box(YELLOW, dp(c, 10)) : stroke(0x00000000, dp(c, 10), TEXT_2, dp(c, 2)));
        b.setOnClickListener(l);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Petite étiquette (source, rareté…). */
    static TextView tag(Context c, String s, int bg, int fg) {
        TextView t = bold(c, s, 12, fg);
        t.setPadding(dp(c, 8), dp(c, 3), dp(c, 8), dp(c, 3));
        t.setBackground(box(bg, dp(c, 4)));
        t.setLineSpacing(0, 1f);
        return t;
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams full() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams full(Context c, int top, int bottom) {
        LinearLayout.LayoutParams lp = full();
        lp.setMargins(0, dp(c, top), 0, dp(c, bottom));
        return lp;
    }

    static int rarity(String v) {
        if (v == null) return R_COMMON;
        switch (v.toLowerCase(Locale.ROOT)) {
            case "uncommon": return R_UNCOMMON;
            case "rare": return R_RARE;
            case "epic": return R_EPIC;
            case "legendary": return R_LEGENDARY;
            case "mythic": return R_MYTHIC;
            case "marvel": return 0xFFE7323C;
            case "dc": return 0xFF5476F2;
            case "icon": return 0xFF34E0E8;
            case "gaminglegends": return 0xFF7E59F2;
            case "shadow": return 0xFF6B6B7E;
            case "starwars": return 0xFFE8E8E8;
            case "lava": return 0xFFE8553C;
            case "frozen": return 0xFFA6DDF7;
            case "slurp": return 0xFF1FDCC8;
            case "dark": return 0xFFD437E0;
            default: return R_COMMON;
        }
    }

    /** « il y a 12 min » */
    static String ago(long t) {
        if (t <= 0) return "";
        long s = (System.currentTimeMillis() - t) / 1000;
        if (s < 60) return "à l'instant";
        if (s < 3600) return "il y a " + (s / 60) + " min";
        if (s < 86400) return "il y a " + (s / 3600) + " h";
        long d = s / 86400;
        return d == 1 ? "hier" : "il y a " + d + " j";
    }

    static int level(int xp) {
        return 1 + xp / 100;
    }
}
