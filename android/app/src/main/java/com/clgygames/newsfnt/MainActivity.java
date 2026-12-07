package com.clgygames.newsfnt;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements Rows.Host {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private Account acc;

    // Coque
    private FrameLayout root, content, overlay;
    private Ticker ticker;
    private TextView levelChip;
    private final LinearLayout[] tabViews = new LinearLayout[5];
    private final Icon[] tabIcons = new Icon[5];
    private final TextView[] tabLabels = new TextView[5];
    private int tab;
    private boolean reduceMotion;

    // Données
    private List<Data.Item> epic = new ArrayList<>(), articles = new ArrayList<>(), videos = new ArrayList<>(),
            guides = new ArrayList<>(), cosmetics = new ArrayList<>();
    private Data.Shop shop = new Data.Shop();
    private Data.Status status = new Data.Status();
    private boolean loading, loadedOnce, failed;
    private long lastLoad;
    private boolean shopShowsNew;
    private boolean detailOpen;

    // Compte à rebours (mis à jour chaque seconde)
    private final List<TextView> countdowns = new ArrayList<>();
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            String s = countdown();
            for (TextView t : countdowns) t.setText(s);
            ui.postDelayed(this, 1000);
        }
    };

    // ================================================================= cycle de vie

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        acc = new Account(this);
        try {
            reduceMotion = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Exception ignored) {
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(Theme.NIGHT);
        setContentView(root);
        Watcher.channel(this);
        if (acc.signedIn()) showApp();
        else showLogin();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.removeCallbacks(clock);
        ui.post(clock);
        if (acc.signedIn() && content != null && System.currentTimeMillis() - lastLoad > 5 * 60 * 1000L) load();
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(clock);
    }

    @Override
    public void onBackPressed() {
        if (detailOpen) {
            closeOverlay();
        } else if (content != null && tab != 0) {
            showTab(0);
        } else {
            super.onBackPressed();
        }
    }

    private int dp(float v) {
        return Theme.dp(this, v);
    }

    private void bg(Runnable r) {
        new Thread(r).start();
    }

    // ================================================================= connexion

    private void showLogin() {
        root.removeAllViews();
        content = null;
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Theme.PANEL, Theme.NIGHT, Theme.NIGHT}));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        col.setPadding(dp(24), dp(48), dp(24), dp(32));
        sv.addView(col);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.addView(Theme.headline(this, "News", 64, Theme.YELLOW));
        brand.addView(Theme.headline(this, "Fnt", 64, Theme.TEXT));
        col.addView(brand);
        TextView tag = Theme.tag(this, "EN DIRECT", Theme.LIVE_RED, Theme.TEXT);
        tag.setTypeface(Theme.display(this));
        tag.setTextSize(15);
        LinearLayout.LayoutParams tl = Theme.wrap();
        tl.setMargins(0, dp(10), 0, dp(14));
        col.addView(tag, tl);
        col.addView(Theme.text(this, "Toutes les news Fortnite en français : mises à jour, boutique du jour, vidéos et astuces, avec une alerte dès qu'il y a du neuf.", 17, Theme.TEXT_2));

        final boolean[] creating = {true};
        final TextView title = Theme.headline(this, "Crée ton compte", 26, Theme.TEXT);
        col.addView(title, Theme.full(this, 32, 12));

        final EditText user = field("Pseudo", false);
        col.addView(user, Theme.full(this, 0, 10));
        final EditText pass = field("Mot de passe (6 caractères min.)", true);
        col.addView(pass, Theme.full(this, 0, 6));
        final TextView err = Theme.bold(this, "", 14, Theme.LIVE_RED);
        err.setVisibility(View.GONE);
        col.addView(err, Theme.full(this, 4, 4));

        final TextView go = Theme.button(this, "Créer mon compte", true, null);
        col.addView(go, Theme.full(this, 10, 10));
        final TextView note = Theme.text(this, "Pas d'e-mail, pas de récupération : note bien ton mot de passe. Tu restes connecté ensuite.", 13, Theme.TEXT_2);
        col.addView(note);
        final TextView sw = Theme.button(this, "J'ai déjà un compte", false, null);
        col.addView(sw, Theme.full(this, 18, 0));

        sw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                creating[0] = !creating[0];
                title.setText((creating[0] ? "Crée ton compte" : "Content de te revoir").toUpperCase(Locale.FRANCE));
                go.setText((creating[0] ? "Créer mon compte" : "Me connecter").toUpperCase(Locale.FRANCE));
                sw.setText((creating[0] ? "J'ai déjà un compte" : "Créer un compte").toUpperCase(Locale.FRANCE));
                err.setVisibility(View.GONE);
            }
        });
        final Runnable submit = new Runnable() {
            @Override
            public void run() {
                final String u = user.getText().toString().trim();
                final String p = pass.getText().toString();
                if (u.length() < 3) {
                    showErr(err, "Choisis un pseudo d'au moins 3 caractères.");
                    return;
                }
                if (p.length() < 6) {
                    showErr(err, "Le mot de passe doit faire au moins 6 caractères.");
                    return;
                }
                go.setEnabled(false);
                go.setAlpha(.6f);
                go.setText(creating[0] ? "CRÉATION…" : "CONNEXION…");
                bg(new Runnable() {
                    @Override
                    public void run() {
                        String e = null;
                        try {
                            if (creating[0]) acc.register(u, p);
                            else acc.login(u, p);
                        } catch (Account.Error ex) {
                            e = ex.getMessage();
                        }
                        final String fe = e;
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (fe == null) {
                                    askNotifications();
                                    showApp();
                                } else {
                                    go.setEnabled(true);
                                    go.setAlpha(1f);
                                    go.setText((creating[0] ? "Créer mon compte" : "Me connecter").toUpperCase(Locale.FRANCE));
                                    showErr(err, fe);
                                }
                            }
                        });
                    }
                });
            }
        };
        go.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submit.run();
            }
        });
        pass.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int id, android.view.KeyEvent e) {
                submit.run();
                return true;
            }
        });
        root.addView(sv);
    }

    private void showErr(TextView err, String m) {
        err.setText(m);
        err.setVisibility(View.VISIBLE);
    }

    private EditText field(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(0xFF9C8FCB);
        e.setTextColor(Theme.TEXT);
        e.setTextSize(17);
        e.setSingleLine(true);
        e.setMinHeight(dp(54));
        e.setPadding(dp(16), 0, dp(16), 0);
        e.setBackground(Theme.stroke(Theme.NIGHT_2, dp(10), Theme.PANEL_HI, dp(2)));
        e.setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(password ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
        return e;
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    // ================================================================= coque de l'appli

    private void showApp() {
        root.removeAllViews();
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);

        // Barre du haut
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16), dp(6), dp(4), dp(6));
        top.setBackgroundColor(Theme.NIGHT);
        top.addView(Theme.headline(this, "News", 30, Theme.YELLOW));
        top.addView(Theme.headline(this, "Fnt", 30, Theme.TEXT));
        View space = new View(this);
        top.addView(space, new LinearLayout.LayoutParams(0, 1, 1f));
        levelChip = Theme.headline(this, "", 15, Theme.ON_YELLOW);
        levelChip.setPadding(dp(10), dp(5), dp(10), dp(5));
        levelChip.setBackground(Theme.box(Theme.YELLOW, dp(6)));
        levelChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(4);
            }
        });
        top.addView(levelChip);
        Icon refresh = new Icon(this, Icon.REFRESH).set(Theme.TEXT, false);
        refresh.setContentDescription("Actualiser");
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.animate().rotationBy(360).setDuration(reduceMotion ? 0 : 500).start();
                load();
            }
        });
        top.addView(refresh, new LinearLayout.LayoutParams(dp(48), dp(48)));
        shell.addView(top);

        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        ticker = new Ticker(this);
        shell.addView(ticker);

        // Navigation du bas
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Theme.NIGHT_2);
        String[] names = {"À la une", "Boutique", "Vidéos", "Astuces", "Profil"};
        int[] icons = {Icon.NEWS, Icon.SHOP, Icon.PLAY, Icon.TIP, Icon.USER};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(8), 0, dp(8));
            t.setContentDescription(names[i]);
            Icon ic = new Icon(this, icons[i]);
            t.addView(ic, new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView l = Theme.bold(this, names[i], 12, Theme.TEXT_2);
            l.setPadding(0, dp(3), 0, 0);
            t.addView(l);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showTab(idx);
                }
            });
            tabViews[i] = t;
            tabIcons[i] = ic;
            tabLabels[i] = l;
            nav.addView(t, new LinearLayout.LayoutParams(0, dp(64), 1f));
        }
        shell.addView(nav);
        root.addView(shell);

        overlay = new FrameLayout(this);
        root.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        updateLevel();
        Watcher.schedule(this);
        showTab(0);
        load();
        dailyXp();
    }

    private void updateLevel() {
        if (levelChip != null) levelChip.setText("NIV " + Theme.level(acc.xp()));
    }

    private void showTab(int i) {
        tab = i;
        for (int k = 0; k < 5; k++) {
            boolean on = k == i;
            tabIcons[k].set(on ? Theme.YELLOW : Theme.TEXT_2, on);
            tabLabels[k].setTextColor(on ? Theme.YELLOW : Theme.TEXT_2);
        }
        content.removeAllViews();
        countdowns.clear();
        switch (i) {
            case 0: content.addView(feedList()); break;
            case 1: content.addView(shopList()); break;
            case 2: content.addView(videoList()); break;
            case 3: content.addView(tipsList()); break;
            default: content.addView(profile()); break;
        }
        if (!reduceMotion) {
            content.setAlpha(0f);
            content.setTranslationY(dp(8));
            content.animate().alpha(1f).translationY(0).setDuration(180).start();
        }
    }

    private void rerender() {
        if (content != null) {
            int keep = tab;
            content.removeAllViews();
            countdowns.clear();
            switch (keep) {
                case 0: content.addView(feedList()); break;
                case 1: content.addView(shopList()); break;
                case 2: content.addView(videoList()); break;
                case 3: content.addView(tipsList()); break;
                default: content.addView(profile()); break;
            }
        }
        updateTicker();
    }

    // ================================================================= chargement

    private void load() {
        if (loading) return;
        loading = true;
        bg(new Runnable() {
            @Override
            public void run() {
                final List<Data.Item> e = safe(new Src() { public List<Data.Item> get() throws Exception { return Data.epicNews(MainActivity.this, null); } });
                final List<Data.Item> a = safe(new Src() { public List<Data.Item> get() throws Exception { return Data.articles(MainActivity.this, "fortnite", "gn"); } });
                final Data.Status st = Data.status(MainActivity.this);
                postData(new Runnable() {
                    @Override
                    public void run() {
                        if (e != null) epic = e;
                        if (a != null) articles = a;
                        status = st;
                        failed = e == null && a == null;
                    }
                });
                final List<Data.Item> v = safe(new Src() { public List<Data.Item> get() throws Exception { return Data.videos(MainActivity.this); } });
                final List<Data.Item> g = safe(new Src() { public List<Data.Item> get() throws Exception { return Data.articles(MainActivity.this, "fortnite astuces OR guide OR quêtes", "gn_tips"); } });
                Data.Shop s = null;
                try {
                    s = Data.shop(MainActivity.this);
                } catch (Exception ignored) {
                }
                final Data.Shop fs = s;
                final List<Data.Item> n = safe(new Src() { public List<Data.Item> get() throws Exception { return Data.newCosmetics(MainActivity.this); } });
                postData(new Runnable() {
                    @Override
                    public void run() {
                        if (v != null) videos = v;
                        if (g != null) guides = g;
                        if (fs != null) shop = fs;
                        if (n != null) cosmetics = n;
                        loading = false;
                        loadedOnce = true;
                        lastLoad = System.currentTimeMillis();
                    }
                });
            }
        });
    }

    private interface Src {
        List<Data.Item> get() throws Exception;
    }

    private static List<Data.Item> safe(Src s) {
        try {
            return s.get();
        } catch (Exception e) {
            return null;
        }
    }

    private void postData(final Runnable apply) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                apply.run();
                if (content != null && !detailOpen) rerender();
                else updateTicker();
            }
        });
    }

    private void updateTicker() {
        if (ticker == null) return;
        List<String> t = new ArrayList<>();
        t.add(status.label);
        t.add("Nouvelle boutique dans " + countdownShort());
        if (!epic.isEmpty()) t.add(epic.get(0).title);
        for (int i = 0; i < Math.min(3, articles.size()); i++) t.add(articles.get(i).title);
        if (!status.incident.isEmpty()) t.add(1, "Incident : " + status.incident);
        if (!videos.isEmpty()) t.add("Nouvelle vidéo : " + videos.get(0).title);
        ticker.setItems(t);
    }

    private static String countdown() {
        long s = Data.msToShopReset() / 1000;
        return String.format(Locale.FRANCE, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
    }

    private static String countdownShort() {
        long s = Data.msToShopReset() / 1000;
        return String.format(Locale.FRANCE, "%d h %02d", s / 3600, (s / 60) % 60);
    }

    // ================================================================= À LA UNE

    private ListView list() {
        ListView l = new ListView(this);
        l.setDivider(null);
        l.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        l.setClipToPadding(false);
        l.setPadding(0, 0, 0, dp(16));
        l.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        return l;
    }

    private View feedList() {
        ListView l = list();
        Rows rows = new Rows(this, this);
        l.addHeaderView(feedHeader(), null, false);
        List<Rows.Row> r = new ArrayList<>();
        List<Data.Item> fil = new ArrayList<>(articles);
        for (int i = 1; i < epic.size(); i++) fil.add(epic.get(i));
        for (int i = 0; i < Math.min(3, videos.size()); i++) fil.add(videos.get(i));
        java.util.Collections.sort(fil, Data.BY_TIME);
        r.add(Rows.Row.section("Le fil"));
        if (fil.isEmpty()) {
            r.add(loadedOnce || failed ? Rows.Row.info(failed ? "Impossible de charger les news. Vérifie ta connexion." : "Rien de neuf pour l'instant.", true)
                    : Rows.Row.info("Chargement du direct…", false));
        }
        for (int i = 0; i < Math.min(60, fil.size()); i++) r.add(Rows.Row.item(Rows.FEED, fil.get(i)));
        rows.set(r);
        l.setAdapter(rows);
        return l;
    }

    private View feedHeader() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int w = getResources().getDisplayMetrics().widthPixels;

        // Manchette
        if (!epic.isEmpty()) {
            final Data.Item h = epic.get(0);
            FrameLayout hero = new FrameLayout(this);
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackgroundColor(Theme.PANEL);
            hero.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
            Img.load(img, h.image, w);
            View shade = new View(this);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x0014072E, 0x9914072E, 0xFF14072E}));
            hero.addView(shade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, w * 9 / 16));
            LinearLayout cap = new LinearLayout(this);
            cap.setOrientation(LinearLayout.VERTICAL);
            cap.setPadding(dp(16), 0, dp(16), dp(4));
            TextView t1 = Theme.tag(this, "OFFICIEL  " + Theme.ago(h.time).toUpperCase(Locale.FRANCE), Theme.SKY, Theme.ON_YELLOW);
            cap.addView(t1, Theme.wrap());
            TextView ht = Theme.lines(Theme.headline(this, h.title, 32, Theme.TEXT), 3);
            ht.setPadding(0, dp(8), 0, 0);
            cap.addView(ht);
            FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            hero.addView(cap, cl);
            hero.setContentDescription("À la une : " + h.title);
            hero.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(h);
                }
            });
            col.addView(hero);
            TextView body = Theme.lines(Theme.text(this, h.body, 15, Theme.TEXT_2), 3);
            body.setPadding(dp(16), dp(8), dp(16), 0);
            col.addView(body);
        } else {
            TextView t = Theme.headline(this, loadedOnce ? "Pas de news officielle" : "Chargement…", 28, Theme.TEXT_2);
            t.setPadding(dp(16), dp(24), dp(16), dp(8));
            col.addView(t);
        }

        // Le « score » : boutique + serveurs
        LinearLayout score = new LinearLayout(this);
        score.setOrientation(LinearLayout.HORIZONTAL);
        score.setPadding(dp(16), dp(16), dp(16), 0);
        LinearLayout a = scoreBox("Boutique", countdown(), Theme.YELLOW);
        countdowns.add((TextView) a.getChildAt(1));
        a.setContentDescription("Temps avant la nouvelle boutique");
        a.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(1);
            }
        });
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        la.rightMargin = dp(8);
        score.addView(a, la);
        int sc = status.level == 0 ? Theme.OK_GREEN : status.level < 0 ? Theme.TEXT_2 : Theme.LIVE_RED;
        String sl = status.level == 0 ? "En ligne" : status.level == 1 ? "Perturbés" : status.level == 2 ? "En panne" : status.level == 3 ? "Maintenance" : "Inconnu";
        LinearLayout s = scoreBox("Serveurs", sl, sc);
        s.setContentDescription("Serveurs : " + sl);
        score.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(score);
        return col;
    }

    private LinearLayout scoreBox(String label, String value, int color) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(14), dp(10), dp(14), dp(12));
        b.setBackground(Theme.stroke(Theme.NIGHT_2, dp(10), color, dp(2)));
        b.addView(Theme.bold(this, label, 13, Theme.TEXT_2));
        TextView v = Theme.headline(this, value, 26, color);
        v.setFontFeatureSettings("tnum");
        b.addView(v);
        return b;
    }

    // ================================================================= BOUTIQUE

    private View shopList() {
        ListView l = list();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(16), dp(16), dp(16), dp(4));
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.BOTTOM);
        line.addView(Theme.headline(this, "Boutique du jour", 30, Theme.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout cd = new LinearLayout(this);
        cd.setOrientation(LinearLayout.VERTICAL);
        cd.setGravity(Gravity.END);
        cd.addView(Theme.text(this, "Change dans", 12, Theme.TEXT_2));
        TextView t = Theme.headline(this, countdown(), 24, Theme.YELLOW);
        t.setFontFeatureSettings("tnum");
        countdowns.add(t);
        cd.addView(t);
        line.addView(cd);
        head.addView(line);

        // Bascule Boutique / Nouveautés
        LinearLayout seg = new LinearLayout(this);
        seg.setBackground(Theme.box(Theme.NIGHT_2, dp(10)));
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] labels = {"En vente (" + shop.items.size() + ")", "Nouveautés (" + cosmetics.size() + ")"};
        for (int i = 0; i < 2; i++) {
            final boolean isNew = i == 1;
            boolean on = shopShowsNew == isNew;
            TextView b = Theme.headline(this, labels[i], 16, on ? Theme.ON_YELLOW : Theme.TEXT_2);
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(44));
            b.setBackground(on ? Theme.box(Theme.YELLOW, dp(8)) : null);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shopShowsNew = isNew;
                    showTab(1);
                }
            });
            seg.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        head.addView(seg, Theme.full(this, 14, 4));
        l.addHeaderView(head, null, false);

        Rows rows = new Rows(this, this);
        List<Rows.Row> r = new ArrayList<>();
        List<Data.Item> src = shopShowsNew ? cosmetics : shop.items;
        if (src.isEmpty()) {
            r.add(loadedOnce ? Rows.Row.info(shopShowsNew ? "Aucune nouveauté détectée pour l'instant." : "La boutique ne répond pas. Réessaie.", !shopShowsNew)
                    : Rows.Row.info("Chargement de la boutique…", false));
        }
        String section = null;
        for (int i = 0; i < src.size(); ) {
            Data.Item a = src.get(i);
            if (!shopShowsNew && !a.section.equals(section) && !a.section.isEmpty()) {
                section = a.section;
                r.add(Rows.Row.section(section));
            }
            Rows.Row row = new Rows.Row(Rows.SHOP_PAIR);
            row.a = a;
            i++;
            if (i < src.size() && (shopShowsNew || src.get(i).section.equals(a.section))) {
                row.b = src.get(i);
                i++;
            }
            r.add(row);
        }
        rows.set(r);
        l.setAdapter(rows);
        return l;
    }

    // ================================================================= VIDÉOS

    private View videoList() {
        ListView l = list();
        TextView h = Theme.headline(this, "Vidéos", 30, Theme.TEXT);
        h.setPadding(dp(16), dp(16), dp(16), dp(2));
        l.addHeaderView(h, null, false);
        TextView sub = Theme.text(this, "Bandes-annonces et vidéos officielles, les plus récentes en premier.", 14, Theme.TEXT_2);
        sub.setPadding(dp(16), 0, dp(16), dp(6));
        l.addHeaderView(sub, null, false);
        Rows rows = new Rows(this, this);
        List<Rows.Row> r = new ArrayList<>();
        if (videos.isEmpty()) r.add(loadedOnce ? Rows.Row.info("Les vidéos ne répondent pas pour l'instant.", true) : Rows.Row.info("Chargement des vidéos…", false));
        for (Data.Item v : videos) r.add(Rows.Row.item(Rows.VIDEO, v));
        rows.set(r);
        l.setAdapter(rows);
        return l;
    }

    // ================================================================= ASTUCES

    private View tipsList() {
        ListView l = list();
        TextView h = Theme.headline(this, "Astuces", 30, Theme.TEXT);
        h.setPadding(dp(16), dp(16), dp(16), dp(2));
        l.addHeaderView(h, null, false);
        TextView sub = Theme.text(this, "Des conseils pour gagner plus de parties, puis les derniers guides publiés.", 14, Theme.TEXT_2);
        sub.setPadding(dp(16), 0, dp(16), dp(6));
        l.addHeaderView(sub, null, false);
        Rows rows = new Rows(this, this);
        List<Rows.Row> r = new ArrayList<>();
        List<Data.Item> tips = Data.tips();
        int start = (int) ((System.currentTimeMillis() / 86400000L) % tips.size());
        for (int i = 0; i < tips.size(); i++) r.add(Rows.Row.item(Rows.TIP, tips.get((start + i) % tips.size())));
        r.add(Rows.Row.section("Guides et quêtes"));
        if (guides.isEmpty()) r.add(loadedOnce ? Rows.Row.info("Aucun guide récent trouvé.", true) : Rows.Row.info("Chargement des guides…", false));
        for (int i = 0; i < Math.min(40, guides.size()); i++) r.add(Rows.Row.item(Rows.FEED, guides.get(i)));
        rows.set(r);
        l.setAdapter(rows);
        return l;
    }

    // ================================================================= PROFIL

    private View profile() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(32));
        sv.addView(col);

        int xp = acc.xp();
        int lvl = Theme.level(xp);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(18));
        card.setBackground(Theme.vertical(Theme.PANEL_HI, Theme.PANEL, dp(14)));
        card.addView(Theme.oneLine(Theme.headline(this, acc.username(), 34, Theme.TEXT)));
        card.addView(Theme.headline(this, "Niveau " + lvl, 22, Theme.YELLOW));
        Bar bar = new Bar(xp % 100 / 100f);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        bl.setMargins(0, dp(12), 0, dp(6));
        card.addView(bar, bl);
        card.addView(Theme.text(this, (xp % 100) + " / 100 XP avant le niveau " + (lvl + 1) + "  (total " + xp + " XP)", 14, Theme.TEXT_2));
        LinearLayout streak = new LinearLayout(this);
        streak.setGravity(Gravity.CENTER_VERTICAL);
        streak.setPadding(0, dp(12), 0, 0);
        streak.addView(new Icon(this, Icon.FLAME).set(acc.streak() > 0 ? 0xFFFF8A3D : Theme.TEXT_2, true), new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView st = Theme.bold(this, "Série : " + acc.streak() + (acc.streak() > 1 ? " jours de suite" : " jour"), 15, Theme.TEXT);
        st.setPadding(dp(8), 0, 0, 0);
        streak.addView(st);
        card.addView(streak);
        col.addView(card);

        col.addView(section("Gagner de l'XP"));
        col.addView(Theme.text(this, "Connexion du jour : 20 XP\nLire une news ou un article : 10 XP\nRegarder une vidéo : 10 XP\nAjouter un favori : 5 XP\nMaximum 600 XP par jour.", 15, Theme.TEXT_2));

        col.addView(section("Mes favoris"));
        JSONArray fav = acc.favorites();
        if (fav.length() == 0) col.addView(Theme.text(this, "Touche l'étoile d'une news ou d'une vidéo pour la garder ici. Tes favoris te suivent sur tous tes téléphones.", 15, Theme.TEXT_2));
        for (int i = 0; i < Math.min(30, fav.length()); i++) {
            JSONObject o = fav.optJSONObject(i);
            if (o == null) continue;
            final Data.Item it = Data.Item.fromJson(o);
            TextView row = Theme.lines(Theme.bold(this, it.title, 16, Theme.TEXT), 2);
            row.setMinHeight(dp(48));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(it);
                }
            });
            col.addView(row);
        }

        col.addView(section("Classement"));
        final LinearLayout board = new LinearLayout(this);
        board.setOrientation(LinearLayout.VERTICAL);
        board.addView(Theme.text(this, "Chargement du classement…", 15, Theme.TEXT_2));
        col.addView(board);
        loadBoard(board);

        col.addView(section("Alertes en direct"));
        col.addView(toggle("Nouvelles news officielles", "notifNews"));
        col.addView(toggle("Nouvelle boutique chaque jour", "notifShop"));
        col.addView(toggle("Pannes et maintenances", "notifServers"));

        TextView out = Theme.button(this, "Se déconnecter", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                acc.logout();
                showLogin();
            }
        });
        col.addView(out, Theme.full(this, 28, 16));
        String repo = BuildConfig.REPO;
        if (!repo.isEmpty()) {
            TextView up = Theme.button(this, "Chercher une mise à jour", false, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openUrl("https://github.com/" + BuildConfig.REPO + "/releases/latest");
                }
            });
            col.addView(up, Theme.full(this, 0, 16));
        }
        col.addView(Theme.text(this, "NewsFnt " + BuildConfig.VERSION_NAME + ". Appli de fan, non affiliée à Epic Games. Fortnite est une marque d'Epic Games. Sources : fortnite-api.com, Google Actualités, YouTube, statut Epic Games.", 12, Theme.TEXT_2));
        return sv;
    }

    private TextView section(String s) {
        TextView t = Theme.headline(this, s, 24, Theme.YELLOW);
        t.setPadding(0, dp(28), 0, dp(10));
        return t;
    }

    private View toggle(String label, final String key) {
        final Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(Theme.TEXT);
        s.setTextSize(16);
        s.setMinHeight(dp(52));
        s.setChecked(acc.setting(key, true));
        s.setThumbTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Theme.YELLOW, 0xFFB9B0D9}));
        s.setTrackTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x99FFE141, 0x55FFFFFF}));
        s.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton b, final boolean on) {
                if (on) askNotifications();
                bg(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            acc.setSetting(key, on);
                        } catch (Account.Error ignored) {
                        }
                    }
                });
            }
        });
        return s;
    }

    private void loadBoard(final LinearLayout board) {
        bg(new Runnable() {
            @Override
            public void run() {
                JSONArray a = null;
                String err = null;
                try {
                    a = acc.leaderboard();
                } catch (Account.Error e) {
                    err = e.getMessage();
                }
                final JSONArray fa = a;
                final String fe = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        board.removeAllViews();
                        if (fa == null) {
                            board.addView(Theme.text(MainActivity.this, fe, 15, Theme.TEXT_2));
                            return;
                        }
                        String me = acc.username();
                        for (int i = 0; i < fa.length(); i++) {
                            JSONObject o = fa.optJSONObject(i);
                            if (o == null) continue;
                            boolean mine = o.optString("username").equalsIgnoreCase(me);
                            LinearLayout r = new LinearLayout(MainActivity.this);
                            r.setGravity(Gravity.CENTER_VERTICAL);
                            r.setMinimumHeight(dp(44));
                            r.setPadding(dp(10), 0, dp(10), 0);
                            if (mine) r.setBackground(Theme.box(0x33FFE141, dp(8)));
                            TextView pos = Theme.headline(MainActivity.this, String.valueOf(i + 1), 18, i < 3 ? Theme.YELLOW : Theme.TEXT_2);
                            pos.setFontFeatureSettings("tnum");
                            r.addView(pos, new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
                            r.addView(Theme.oneLine(Theme.bold(MainActivity.this, o.optString("username"), 16, Theme.TEXT)),
                                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            TextView x = Theme.text(MainActivity.this, "Niv " + Theme.level(o.optInt("xp")) + "  " + o.optInt("xp") + " XP", 14, Theme.TEXT_2);
                            x.setFontFeatureSettings("tnum");
                            r.addView(x);
                            board.addView(r);
                        }
                    }
                });
            }
        });
    }

    /** Barre d'XP en points de « passe » jaunes. */
    private final class Bar extends View {
        private final float v;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Bar(float v) {
            super(MainActivity.this);
            this.v = v;
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth();
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(Theme.YELLOW);
            if (v > 0) c.drawRoundRect(0, 0, Math.max(h, w * v), h, h / 2, h / 2, p);
        }
    }

    // ================================================================= ouvrir un élément

    @Override
    public void open(Data.Item it) {
        if (it.kind == Data.ARTICLE || it.kind == Data.VIDEO) {
            openUrl(it.url);
            gainXp(10);
            return;
        }
        detail(it);
        if (it.kind == Data.EPIC) gainXp(10);
    }

    private void openUrl(String url) {
        if (url == null || url.isEmpty()) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toastPill("Aucune appli pour ouvrir ce lien", Theme.TEXT);
        }
    }

    private void detail(final Data.Item it) {
        overlay.removeAllViews();
        detailOpen = true;
        final FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0xCC0A0318);
        scrim.setClickable(true);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeOverlay();
            }
        });
        ScrollView sv = new ScrollView(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClickable(true);
        sheet.setBackground(Theme.box(Theme.NIGHT_2, dp(20)));
        sheet.setPadding(0, 0, 0, dp(20));
        sheet.setClipToOutline(true);
        int w = getResources().getDisplayMetrics().widthPixels;

        if (!it.image.isEmpty()) {
            ImageView img = new ImageView(this);
            boolean square = it.kind == Data.SHOP || it.kind == Data.COSMETIC;
            img.setScaleType(square ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            img.setBackground(square ? Theme.vertical(it.color, Rows.darker(it.color), 0) : null);
            sheet.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, square ? w * 3 / 4 : w * 9 / 16));
            Img.load(img, it.image, w);
        }
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setPadding(dp(20), dp(16), dp(20), 0);
        String kind = it.kind == Data.EPIC ? "OFFICIEL" : it.kind == Data.SHOP ? "BOUTIQUE" : it.kind == Data.COSMETIC ? "NOUVEAUTÉ" : it.kind == Data.TIP ? "ASTUCE" : "";
        if (!kind.isEmpty()) pad.addView(Theme.tag(this, kind, it.kind == Data.EPIC ? Theme.SKY : Theme.YELLOW, Theme.ON_YELLOW), Theme.wrap());
        TextView t = Theme.headline(this, it.title, 30, Theme.TEXT);
        t.setPadding(0, dp(10), 0, dp(8));
        pad.addView(t);
        if (it.kind == Data.SHOP) {
            TextView price = Theme.headline(this, java.text.NumberFormat.getIntegerInstance(Locale.FRANCE).format(it.price) + " V-bucks", 24, Theme.YELLOW);
            pad.addView(price);
            if (!it.section.isEmpty()) pad.addView(Theme.text(this, "Rayon : " + it.section, 14, Theme.TEXT_2));
        }
        if (!it.rarity.isEmpty()) pad.addView(Theme.text(this, it.rarity, 14, Theme.TEXT_2));
        if (!it.body.isEmpty()) {
            TextView b = Theme.text(this, it.body, 16, Theme.TEXT);
            b.setPadding(0, dp(8), 0, 0);
            pad.addView(b);
        }
        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(0, dp(20), 0, 0);
        final boolean[] fav = {acc.isFavorite(it.key())};
        final TextView favB = Theme.button(this, fav[0] ? "Dans mes favoris" : "Ajouter aux favoris", true, null);
        favB.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                favorite(it, null);
                fav[0] = !fav[0];
                favB.setText((fav[0] ? "Dans mes favoris" : "Ajouter aux favoris").toUpperCase(Locale.FRANCE));
            }
        });
        actions.addView(favB, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView share = Theme.button(this, "Partager", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, it.title + (it.url.isEmpty() ? "" : "\n" + it.url) + "\nVu sur NewsFnt");
                try {
                    startActivity(Intent.createChooser(s, "Partager"));
                } catch (Exception ignored) {
                }
            }
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.leftMargin = dp(10);
        actions.addView(share, sl);
        pad.addView(actions);
        pad.addView(Theme.button(this, "Fermer", false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeOverlay();
            }
        }), Theme.full(this, 10, 0));
        sheet.addView(pad);
        sv.addView(sheet);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(dp(8), dp(40), dp(8), dp(8));
        scrim.addView(sv, lp);
        overlay.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (!reduceMotion) {
            scrim.setAlpha(0f);
            scrim.animate().alpha(1f).setDuration(160).start();
            sv.setTranslationY(dp(60));
            sv.animate().translationY(0).setDuration(240).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        }
    }

    private void closeOverlay() {
        detailOpen = false;
        overlay.removeAllViews();
        rerender();
    }

    // ================================================================= favoris + XP

    @Override
    public void favorite(final Data.Item it, final Icon star) {
        final boolean willAdd = !acc.isFavorite(it.key());
        if (star != null) star.set(willAdd ? Theme.YELLOW : Theme.TEXT_2, willAdd);
        bg(new Runnable() {
            @Override
            public void run() {
                String err = null;
                try {
                    acc.toggleFavorite(it);
                } catch (Account.Error e) {
                    err = e.getMessage();
                }
                final String fe = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (fe != null) {
                            toastPill(fe, Theme.TEXT);
                            if (star != null) star.set(acc.isFavorite(it.key()) ? Theme.YELLOW : Theme.TEXT_2, acc.isFavorite(it.key()));
                        } else if (willAdd) {
                            gainXp(5);
                        }
                    }
                });
            }
        });
    }

    @Override
    public boolean isFavorite(Data.Item it) {
        return acc.isFavorite(it.key());
    }

    @Override
    public void retry() {
        load();
    }

    private void dailyXp() {
        long day = System.currentTimeMillis() / 86400000L;
        if (acc.prefs.getLong("dailyXp", -1) == day) {
            bg(new Runnable() {
                @Override
                public void run() {
                    try {
                        acc.refresh();
                    } catch (Account.Error e) {
                        if (!acc.signedIn()) ui.post(new Runnable() {
                            @Override
                            public void run() {
                                showLogin();
                            }
                        });
                    }
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            updateLevel();
                        }
                    });
                }
            });
            return;
        }
        acc.prefs.edit().putLong("dailyXp", day).apply();
        gainXp(20);
    }

    private void gainXp(final int amount) {
        bg(new Runnable() {
            @Override
            public void run() {
                int g = 0;
                final int before = Theme.level(acc.xp());
                try {
                    g = acc.addXp(amount);
                } catch (Account.Error ignored) {
                }
                final int gain = g;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!acc.signedIn()) {
                            showLogin();
                            return;
                        }
                        updateLevel();
                        if (gain <= 0) return;
                        int after = Theme.level(acc.xp());
                        if (after > before) toastPill("Niveau " + after + " !", Theme.YELLOW);
                        else toastPill("+" + gain + " XP", Theme.YELLOW);
                    }
                });
            }
        });
    }

    /** Petite pastille qui tombe du haut, comme un « +XP » en jeu. */
    private void toastPill(String text, int color) {
        if (overlay == null) return;
        final TextView p = Theme.headline(this, text, 20, color == Theme.YELLOW ? Theme.ON_YELLOW : Theme.NIGHT);
        p.setBackground(Theme.box(color, dp(10)));
        p.setPadding(dp(16), dp(8), dp(16), dp(8));
        p.setElevation(dp(6));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = dp(64);
        overlay.addView(p, lp);
        if (reduceMotion) {
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    overlay.removeView(p);
                }
            }, 1600);
            return;
        }
        p.setAlpha(0f);
        p.setTranslationY(-dp(24));
        p.setScaleX(.8f);
        p.setScaleY(.8f);
        p.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(new android.view.animation.OvershootInterpolator(2f))
                .withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        p.animate().alpha(0f).translationY(-dp(16)).setStartDelay(900).setDuration(240)
                                .withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        overlay.removeView(p);
                                    }
                                }).start();
                    }
                }).start();
    }
}
