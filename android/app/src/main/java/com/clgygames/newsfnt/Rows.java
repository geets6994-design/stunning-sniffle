package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lignes recyclées des listes (fil, boutique, vidéos, astuces). */
final class Rows extends BaseAdapter {
    static final int SECTION = 0, FEED = 1, SHOP_PAIR = 2, VIDEO = 3, TIP = 4, INFO = 5;

    interface Host {
        void open(Data.Item it);

        void favorite(Data.Item it, Icon star);

        boolean isFavorite(Data.Item it);

        void retry();
    }

    static final class Row {
        final int type;
        Data.Item a, b;
        String text;
        boolean action;

        Row(int type) {
            this.type = type;
        }

        static Row section(String t) {
            Row r = new Row(SECTION);
            r.text = t;
            return r;
        }

        static Row info(String t, boolean retry) {
            Row r = new Row(INFO);
            r.text = t;
            r.action = retry;
            return r;
        }

        static Row item(int type, Data.Item it) {
            Row r = new Row(type);
            r.a = it;
            return r;
        }
    }

    final List<Row> rows = new ArrayList<>();
    private final Context c;
    private final Host host;
    private final int screenW;
    private static final java.text.SimpleDateFormat HM = new java.text.SimpleDateFormat("HH:mm", Locale.FRANCE);

    Rows(Context c, Host host) {
        this.c = c;
        this.host = host;
        this.screenW = c.getResources().getDisplayMetrics().widthPixels;
    }

    void set(List<Row> list) {
        rows.clear();
        rows.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Object getItem(int i) {
        return rows.get(i);
    }

    @Override
    public long getItemId(int i) {
        return i;
    }

    @Override
    public int getViewTypeCount() {
        return 6;
    }

    @Override
    public int getItemViewType(int i) {
        return rows.get(i).type;
    }

    @Override
    public boolean isEnabled(int i) {
        return false; // chaque ligne gère ses propres clics
    }

    private int dp(float v) {
        return Theme.dp(c, v);
    }

    @Override
    public View getView(int i, View v, ViewGroup parent) {
        Row r = rows.get(i);
        switch (r.type) {
            case SECTION: return section(r, v);
            case FEED: return feed(r, v);
            case SHOP_PAIR: return pair(r, v);
            case VIDEO: return video(r, v);
            case TIP: return tip(r, v);
            default: return info(r, v);
        }
    }

    // ------------------------------------------------------------ section

    private View section(Row r, View v) {
        TextView t = v instanceof TextView ? (TextView) v : null;
        if (t == null) {
            t = Theme.headline(c, "", 22, Theme.TEXT);
            t.setPadding(dp(16), dp(22), dp(16), dp(8));
        }
        t.setText(r.text.toUpperCase(Locale.FRANCE));
        return t;
    }

    // ------------------------------------------------------------ ligne du fil : heure | titre | favori

    private static final class FeedVH {
        TextView time, title, meta, src;
        Icon star;
        View row;
    }

    private View feed(final Row r, View v) {
        FeedVH h;
        if (v == null || !(v.getTag() instanceof FeedVH)) {
            h = new FeedVH();
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(14), dp(12), dp(2), dp(12));
            row.setMinimumHeight(dp(68));
            row.setBackground(Theme.box(0x40200A5C, dp(14)));

            h.time = Theme.headline(c, "", 17, Theme.YELLOW);
            h.time.setFontFeatureSettings("tnum");
            row.addView(h.time, new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            h.src = Theme.tag(c, "", Theme.PANEL_HI, Theme.TEXT);
            LinearLayout.LayoutParams tp = Theme.wrap();
            tp.bottomMargin = dp(6);
            col.addView(h.src, tp);
            h.title = Theme.lines(Theme.bold(c, "", 16, Theme.TEXT), 3);
            col.addView(h.title);
            h.meta = Theme.oneLine(Theme.text(c, "", 13, Theme.TEXT_2));
            h.meta.setPadding(0, dp(4), 0, 0);
            col.addView(h.meta);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            h.star = new Icon(c, Icon.STAR);
            h.star.setContentDescription("Ajouter aux favoris");
            row.addView(h.star, new LinearLayout.LayoutParams(dp(48), dp(48)));

            LinearLayout wrap = new LinearLayout(c);
            wrap.setPadding(dp(12), dp(4), dp(12), dp(4));
            wrap.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            v = wrap;
            v.setTag(h);
            h.row = row;
        } else {
            h = (FeedVH) v.getTag();
        }
        final Data.Item it = r.a;
        h.time.setText(it.time > 0 && System.currentTimeMillis() - it.time < 86400000L ? HM.format(it.time) : day(it.time));
        h.title.setText(it.title);
        String src = it.kind == Data.EPIC ? "OFFICIEL" : it.kind == Data.VIDEO ? "VIDÉO" : "";
        h.src.setVisibility(src.isEmpty() ? View.GONE : View.VISIBLE);
        h.src.setText(src);
        h.src.setBackground(Theme.box(it.kind == Data.EPIC ? Theme.SKY : it.kind == Data.VIDEO ? Theme.LIVE_RED : Theme.PANEL_HI, dp(4)));
        h.src.setTextColor(it.kind == Data.EPIC ? Theme.ON_YELLOW : Theme.TEXT);
        String meta = it.source.isEmpty() ? Theme.ago(it.time) : it.source + ", " + Theme.ago(it.time);
        h.meta.setText(meta);
        final Icon star = h.star;
        star.set(host.isFavorite(it) ? Theme.YELLOW : Theme.TEXT_2, host.isFavorite(it));
        star.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                host.favorite(it, star);
            }
        });
        h.row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                host.open(it);
            }
        });
        return v;
    }

    private static String day(long t) {
        if (t <= 0) return "";
        return new java.text.SimpleDateFormat("dd/MM", Locale.FRANCE).format(t);
    }

    // ------------------------------------------------------------ boutique : deux cartes par ligne

    private static final class CardVH {
        FrameLayout frame;
        ImageView img;
        TextView name, price, kind, old;
    }

    private View pair(Row r, View v) {
        LinearLayout row;
        CardVH[] hs;
        if (v == null || !(v.getTag() instanceof CardVH[])) {
            row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(12), dp(6), dp(12), dp(6));
            hs = new CardVH[2];
            for (int k = 0; k < 2; k++) {
                hs[k] = card();
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(4), 0, dp(4), 0);
                row.addView(hs[k].frame, lp);
            }
            row.setTag(hs);
            v = row;
        } else {
            hs = (CardVH[]) v.getTag();
        }
        bindCard(hs[0], r.a);
        bindCard(hs[1], r.b);
        return v;
    }

    private CardVH card() {
        CardVH h = new CardVH();
        h.frame = new FrameLayout(c);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        h.img = new ImageView(c);
        h.img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int side = (screenW - dp(40)) / 2;
        col.addView(h.img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, side));
        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), dp(8), dp(10), dp(10));
        info.setBackground(Theme.box(0xE6100524, 0));
        h.name = Theme.oneLine(Theme.headline(c, "", 17, Theme.TEXT));
        info.addView(h.name);
        h.kind = Theme.oneLine(Theme.text(c, "", 12, Theme.TEXT_2));
        info.addView(h.kind);
        LinearLayout pr = new LinearLayout(c);
        pr.setOrientation(LinearLayout.HORIZONTAL);
        pr.setGravity(Gravity.CENTER_VERTICAL);
        pr.setPadding(0, dp(4), 0, 0);
        h.price = Theme.headline(c, "", 16, Theme.YELLOW);
        h.price.setFontFeatureSettings("tnum");
        pr.addView(h.price);
        h.old = Theme.text(c, "", 12, Theme.TEXT_2);
        h.old.setPaintFlags(h.old.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        h.old.setPadding(dp(8), 0, 0, 0);
        pr.addView(h.old);
        info.addView(pr);
        col.addView(info);
        h.frame.addView(col);
        h.frame.setClipToOutline(true);
        return h;
    }

    private void bindCard(CardVH h, final Data.Item it) {
        if (it == null) {
            h.frame.setVisibility(View.INVISIBLE);
            h.frame.setOnClickListener(null);
            return;
        }
        h.frame.setVisibility(View.VISIBLE);
        GradientDrawable g = Theme.vertical(it.color, darker(it.color), dp(16));
        g.setStroke(dp(2), 0x55FFFFFF);
        h.frame.setBackground(g);
        h.name.setText(it.title.toUpperCase(Locale.FRANCE));
        h.kind.setText(it.rarity.isEmpty() ? it.body : it.rarity + (it.body.isEmpty() ? "" : ", " + it.body));
        if (it.kind == Data.SHOP) {
            h.price.setText(NumberFormat.getIntegerInstance(Locale.FRANCE).format(it.price) + " V-bucks");
            h.old.setText(it.regularPrice > it.price ? NumberFormat.getIntegerInstance(Locale.FRANCE).format(it.regularPrice) : "");
            h.frame.setContentDescription(it.title + ", " + it.price + " V-bucks");
        } else {
            h.price.setText("NOUVEAU");
            h.old.setText("");
            h.frame.setContentDescription(it.title + ", nouveau");
        }
        Img.load(h.img, it.image, (screenW - dp(40)) / 2);
        h.frame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                host.open(it);
            }
        });
    }

    static int darker(int col) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(col, hsv);
        hsv[2] *= 0.45f;
        hsv[1] = Math.min(1f, hsv[1] * 1.1f);
        return android.graphics.Color.HSVToColor(hsv);
    }

    // ------------------------------------------------------------ vidéo

    private static final class VideoVH {
        ImageView img;
        TextView title, meta;
        Icon star;
    }

    private View video(Row r, View v) {
        VideoVH h;
        if (v == null || !(v.getTag() instanceof VideoVH)) {
            h = new VideoVH();
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(16), dp(10), dp(16), dp(14));
            FrameLayout f = new FrameLayout(c);
            h.img = new ImageView(c);
            h.img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            h.img.setBackground(Theme.box(Theme.PANEL, dp(12)));
            h.img.setClipToOutline(true);
            int w = screenW - dp(32);
            f.addView(h.img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
            Icon play = new Icon(c, Icon.PLAY).set(Theme.TEXT, true);
            play.setBackground(Theme.box(Theme.LIVE_RED, dp(12)));
            FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(dp(64), dp(44), Gravity.CENTER);
            f.addView(play, pl);
            col.addView(f);
            LinearLayout line = new LinearLayout(c);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setPadding(0, dp(10), 0, 0);
            LinearLayout tx = new LinearLayout(c);
            tx.setOrientation(LinearLayout.VERTICAL);
            h.title = Theme.lines(Theme.bold(c, "", 16, Theme.TEXT), 2);
            tx.addView(h.title);
            h.meta = Theme.oneLine(Theme.text(c, "", 13, Theme.TEXT_2));
            tx.addView(h.meta);
            line.addView(tx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            h.star = new Icon(c, Icon.STAR);
            h.star.setContentDescription("Ajouter aux favoris");
            line.addView(h.star, new LinearLayout.LayoutParams(dp(48), dp(48)));
            col.addView(line);
            v = col;
            v.setTag(h);
        } else {
            h = (VideoVH) v.getTag();
        }
        final Data.Item it = r.a;
        h.title.setText(it.title);
        h.meta.setText(it.source + ", " + Theme.ago(it.time));
        Img.load(h.img, it.image, screenW);
        final Icon star = h.star;
        star.set(host.isFavorite(it) ? Theme.YELLOW : Theme.TEXT_2, host.isFavorite(it));
        star.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                host.favorite(it, star);
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                host.open(it);
            }
        });
        return v;
    }

    // ------------------------------------------------------------ astuce

    private View tip(Row r, View v) {
        LinearLayout box;
        if (v == null || !"tip".equals(v.getTag())) {
            box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setTag("tip");
            LinearLayout inner = new LinearLayout(c);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(dp(16), dp(14), dp(16), dp(16));
            inner.setBackground(Theme.box(Theme.PANEL, dp(12)));
            TextView t = Theme.headline(c, "", 19, Theme.TEXT);
            TextView b = Theme.text(c, "", 15, Theme.TEXT_2);
            b.setPadding(0, dp(6), 0, 0);
            inner.addView(t);
            inner.addView(b);
            LinearLayout.LayoutParams lp = Theme.full();
            lp.setMargins(dp(16), dp(6), dp(16), dp(6));
            box.addView(inner, lp);
            v = box;
        } else {
            box = (LinearLayout) v;
        }
        LinearLayout inner = (LinearLayout) box.getChildAt(0);
        ((TextView) inner.getChildAt(0)).setText(r.a.title.toUpperCase(Locale.FRANCE));
        ((TextView) inner.getChildAt(1)).setText(r.a.body);
        return v;
    }

    // ------------------------------------------------------------ info / vide / erreur

    private View info(final Row r, View v) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(24));
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = Theme.text(c, r.text, 15, Theme.TEXT_2);
        t.setGravity(Gravity.CENTER);
        col.addView(t);
        if (r.action) {
            TextView b = Theme.button(c, "Réessayer", false, new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    host.retry();
                }
            });
            col.addView(b, Theme.full(c, 14, 0));
        }
        t.setTypeface(Typeface.DEFAULT);
        return col;
    }
}
