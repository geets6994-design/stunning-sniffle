package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Color;
import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Toutes les sources gratuites, sans clé : fortnite-api.com, Google Actualités, YouTube, statut Epic. */
final class Data {
    static final String API = "https://fortnite-api.com";
    static final String YT_OFFICIAL = "UClG8odDC8TS6Zpqk9CGVQiQ";

    static final int EPIC = 0, ARTICLE = 1, VIDEO = 2, SHOP = 3, COSMETIC = 4, TIP = 5;

    static final class Item {
        int kind;
        String id = "", title = "", body = "", image = "", url = "", source = "", section = "", rarity = "", tab = "";
        long time;
        int color = Theme.PANEL_HI;
        int price, regularPrice;

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("k", kind).put("id", id).put("t", title).put("b", body).put("i", image)
                        .put("u", url).put("s", source).put("tm", time).put("c", color);
            } catch (Exception ignored) {
            }
            return o;
        }

        static Item fromJson(JSONObject o) {
            Item it = new Item();
            it.kind = o.optInt("k");
            it.id = o.optString("id");
            it.title = o.optString("t");
            it.body = o.optString("b");
            it.image = o.optString("i");
            it.url = o.optString("u");
            it.source = o.optString("s");
            it.time = o.optLong("tm");
            it.color = o.optInt("c", Theme.PANEL_HI);
            return it;
        }

        String key() {
            return kind + ":" + (id.isEmpty() ? url : id);
        }
    }

    static final class Status {
        String label = "Serveurs : statut inconnu";
        int level; // 0 ok, 1 perturbé, 2 panne, 3 maintenance, -1 inconnu
        String incident = "";
    }

    static final class Shop {
        List<Item> items = new ArrayList<>();
        String hash = "";
        String date = "";
    }

    private Data() {}

    // ------------------------------------------------------------------ news officielles

    static List<Item> epicNews(Context ctx, String[] hashOut) throws Exception {
        JSONObject root = new JSONObject(Net.cached(ctx, "news", API + "/v2/news/br?language=fr"));
        JSONObject d = root.optJSONObject("data");
        List<Item> out = new ArrayList<>();
        if (d == null) return out;
        if (hashOut != null && hashOut.length > 0) hashOut[0] = d.optString("hash");
        long t = parseIso(d.optString("date"));
        JSONArray m = d.optJSONArray("motds");
        if (m == null) return out;
        for (int i = 0; i < m.length(); i++) {
            JSONObject o = m.getJSONObject(i);
            if (o.optBoolean("hidden")) continue;
            Item it = new Item();
            it.kind = EPIC;
            it.id = o.optString("id");
            it.title = o.optString("title");
            it.tab = o.optString("tabTitle");
            it.body = o.optString("body");
            it.image = o.optString("image", o.optString("tileImage"));
            it.source = "Officiel";
            it.time = t;
            it.color = Theme.SKY;
            out.add(it);
        }
        return out;
    }

    // ------------------------------------------------------------------ articles (Google Actualités)

    static List<Item> articles(Context ctx, String query, String cacheKey) throws Exception {
        String url = "https://news.google.com/rss/search?q=" + URLEncoder.encode(query, "UTF-8")
                + "&hl=fr&gl=FR&ceid=FR:fr";
        String xml = Net.cached(ctx, cacheKey, url);
        List<Item> out = new ArrayList<>();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(new StringReader(xml));
        Item cur = null;
        String tag = null;
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                tag = p.getName();
                if ("item".equals(tag)) {
                    cur = new Item();
                    cur.kind = ARTICLE;
                    cur.color = Theme.YELLOW;
                }
            } else if (ev == XmlPullParser.TEXT && cur != null && tag != null) {
                String v = p.getText().trim();
                if (!v.isEmpty()) {
                    switch (tag) {
                        case "title": cur.title += v; break;
                        case "link": cur.url = v; break;
                        case "pubDate": cur.time = parseRfc(v); break;
                        case "source": cur.source += v; break;
                        case "guid": cur.id = v; break;
                        default: break;
                    }
                }
            } else if (ev == XmlPullParser.END_TAG) {
                if ("item".equals(p.getName()) && cur != null) {
                    if (!cur.source.isEmpty() && cur.title.endsWith(" - " + cur.source)) {
                        cur.title = cur.title.substring(0, cur.title.length() - cur.source.length() - 3);
                    }
                    if (!cur.title.isEmpty() && !cur.url.isEmpty()) out.add(cur);
                    cur = null;
                }
                tag = null;
            }
            ev = p.next();
        }
        Collections.sort(out, BY_TIME);
        return out;
    }

    // ------------------------------------------------------------------ vidéos (flux YouTube)

    static List<Item> videos(Context ctx) throws Exception {
        String xml = Net.cached(ctx, "yt", "https://www.youtube.com/feeds/videos.xml?channel_id=" + YT_OFFICIAL);
        List<Item> out = new ArrayList<>();
        XmlPullParser p = Xml.newPullParser();
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        p.setInput(new StringReader(xml));
        Item cur = null;
        String tag = null;
        boolean inAuthor = false;
        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                tag = p.getName();
                if ("entry".equals(tag)) {
                    cur = new Item();
                    cur.kind = VIDEO;
                    cur.color = Theme.LIVE_RED;
                } else if ("author".equals(tag)) {
                    inAuthor = true;
                } else if (cur != null && "media:thumbnail".equals(tag)) {
                    String u = p.getAttributeValue(null, "url");
                    if (u != null) cur.image = u;
                }
            } else if (ev == XmlPullParser.TEXT && cur != null && tag != null) {
                String v = p.getText().trim();
                if (!v.isEmpty()) {
                    switch (tag) {
                        case "yt:videoId":
                            cur.id = v;
                            cur.url = "https://www.youtube.com/watch?v=" + v;
                            break;
                        case "title": if (cur.title.isEmpty()) cur.title = v; break;
                        case "published": cur.time = parseIso(v); break;
                        case "name": if (inAuthor) cur.source = v; break;
                        case "media:description": if (cur.body.isEmpty()) cur.body = v; break;
                        default: break;
                    }
                }
            } else if (ev == XmlPullParser.END_TAG) {
                if ("author".equals(p.getName())) inAuthor = false;
                if ("entry".equals(p.getName()) && cur != null) {
                    if (cur.image.isEmpty() && !cur.id.isEmpty()) cur.image = "https://i.ytimg.com/vi/" + cur.id + "/hqdefault.jpg";
                    if (!cur.id.isEmpty()) out.add(cur);
                    cur = null;
                }
                tag = null;
            }
            ev = p.next();
        }
        Collections.sort(out, BY_TIME);
        return out;
    }

    // ------------------------------------------------------------------ boutique

    static Shop shop(Context ctx) throws Exception {
        JSONObject root = new JSONObject(Net.cached(ctx, "shop", API + "/v2/shop?language=fr"));
        JSONObject d = root.optJSONObject("data");
        Shop s = new Shop();
        if (d == null) return s;
        s.hash = d.optString("hash");
        s.date = d.optString("date");
        JSONArray entries = d.optJSONArray("entries");
        if (entries == null) return s;
        final List<int[]> order = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.getJSONObject(i);
            Item it = new Item();
            it.kind = SHOP;
            it.price = e.optInt("finalPrice");
            it.regularPrice = e.optInt("regularPrice");
            JSONObject layout = e.optJSONObject("layout");
            it.section = layout != null ? layout.optString("name") : "";
            int layoutIndex = layout != null ? layout.optInt("index", 999) : 999;

            JSONObject bundle = e.optJSONObject("bundle");
            JSONArray br = e.optJSONArray("brItems");
            JSONArray tracks = e.optJSONArray("tracks");
            JSONObject first = br != null && br.length() > 0 ? br.getJSONObject(0) : null;

            if (bundle != null) {
                it.title = bundle.optString("name");
                it.image = bundle.optString("image");
            }
            if (it.title.isEmpty() && first != null) it.title = first.optString("name");
            if (it.title.isEmpty() && tracks != null && tracks.length() > 0) {
                JSONObject t = tracks.getJSONObject(0);
                it.title = t.optString("title");
                it.body = t.optString("artist");
                it.image = t.optString("albumArt");
                it.rarity = "Piste musicale";
            }
            JSONObject nda = e.optJSONObject("newDisplayAsset");
            if (nda != null) {
                JSONArray ri = nda.optJSONArray("renderImages");
                if (ri != null && ri.length() > 0) {
                    String u = ri.getJSONObject(0).optString("image");
                    if (!u.isEmpty()) it.image = u;
                }
            }
            if (first != null) {
                JSONObject imgs = first.optJSONObject("images");
                if (it.image.isEmpty() && imgs != null) it.image = imgs.optString("featured", imgs.optString("icon"));
                if (it.image.isEmpty() && imgs != null) it.image = imgs.optString("icon");
                JSONObject series = first.optJSONObject("series");
                JSONObject rar = first.optJSONObject("rarity");
                if (series != null) {
                    it.rarity = series.optString("value");
                    it.color = Theme.rarity(series.optString("backendValue").replace("CosmeticSet", "").replace("Series", ""));
                    JSONArray cols = series.optJSONArray("colors");
                    if (cols != null && cols.length() > 0) it.color = hexColor(cols.optString(0), it.color);
                } else if (rar != null) {
                    it.rarity = rar.optString("displayValue");
                    it.color = Theme.rarity(rar.optString("value"));
                }
                JSONObject type = first.optJSONObject("type");
                if (type != null && it.body.isEmpty()) it.body = type.optString("displayValue");
            }
            if (it.title.isEmpty() || it.image.isEmpty()) continue;
            if (!seen.add(it.title + it.price)) continue;
            it.id = e.optString("offerId", it.title);
            s.items.add(it);
            order.add(new int[]{layoutIndex, e.optInt("sortPriority"), s.items.size() - 1});
        }
        // tri : par section de la boutique, puis priorité
        final List<Item> items = s.items;
        Collections.sort(order, new Comparator<int[]>() {
            @Override
            public int compare(int[] a, int[] b) {
                if (a[0] != b[0]) return Integer.compare(a[0], b[0]);
                return Integer.compare(b[1], a[1]);
            }
        });
        List<Item> sorted = new ArrayList<>();
        for (int[] o : order) sorted.add(items.get(o[2]));
        s.items = sorted;
        return s;
    }

    /** Recherche de skins dans tous les cosmétiques du jeu. */
    static List<Item> searchCosmetics(String q) throws Exception {
        String url = API + "/v2/cosmetics/br/search/all?language=fr&searchLanguage=fr&matchMethod=contains&name="
                + URLEncoder.encode(q, "UTF-8");
        List<Item> out = new ArrayList<>();
        JSONObject root;
        try {
            root = new JSONObject(Net.get(url));
        } catch (Net.HttpError e) {
            return out; // 404 = aucun résultat
        }
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) return out;
        return parseCosmetics(arr, 0, 80);
    }

    static List<Item> newCosmetics(Context ctx) throws Exception {
        JSONObject root = new JSONObject(Net.cached(ctx, "new", API + "/v2/cosmetics/new?language=fr"));
        List<Item> out = new ArrayList<>();
        JSONObject d = root.optJSONObject("data");
        if (d == null) return out;
        JSONObject items = d.optJSONObject("items");
        JSONArray br = items != null ? items.optJSONArray("br") : null;
        if (br == null) return out;
        return parseCosmetics(br, parseIso(d.optString("date")), 60);
    }

    private static List<Item> parseCosmetics(JSONArray br, long t, int max) throws Exception {
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < br.length() && out.size() < max; i++) {
            JSONObject o = br.getJSONObject(i);
            JSONObject imgs = o.optJSONObject("images");
            String img = imgs == null ? "" : imgs.optString("icon", imgs.optString("smallIcon"));
            if (img.isEmpty() && imgs != null) img = imgs.optString("smallIcon");
            if (img.isEmpty()) continue;
            Item it = new Item();
            it.kind = COSMETIC;
            it.id = o.optString("id");
            it.title = o.optString("name");
            it.body = o.optString("description");
            it.image = img;
            it.time = t;
            JSONObject rar = o.optJSONObject("rarity");
            JSONObject type = o.optJSONObject("type");
            it.rarity = (type != null ? type.optString("displayValue") : "");
            it.color = Theme.rarity(rar != null ? rar.optString("value") : "");
            out.add(it);
        }
        return out;
    }

    // ------------------------------------------------------------------ statut serveurs

    static Status status(Context ctx) {
        Status st = new Status();
        st.level = -1;
        try {
            JSONObject root = new JSONObject(Net.cached(ctx, "status", "https://status.epicgames.com/api/v2/summary.json"));
            JSONArray comps = root.optJSONArray("components");
            String groupId = null;
            if (comps != null) {
                for (int i = 0; i < comps.length(); i++) {
                    JSONObject c = comps.getJSONObject(i);
                    if (c.optBoolean("group") && c.optString("name").toLowerCase(Locale.ROOT).contains("fortnite")) {
                        groupId = c.optString("id");
                        break;
                    }
                }
                int worst = 0;
                boolean any = false;
                for (int i = 0; i < comps.length(); i++) {
                    JSONObject c = comps.getJSONObject(i);
                    boolean mine = groupId != null ? groupId.equals(c.optString("group_id"))
                            : c.optString("name").toLowerCase(Locale.ROOT).contains("fortnite");
                    if (!mine) continue;
                    any = true;
                    worst = Math.max(worst, rank(c.optString("status")));
                }
                if (!any) {
                    JSONObject s = root.optJSONObject("status");
                    String ind = s != null ? s.optString("indicator") : "";
                    worst = "none".equals(ind) ? 0 : "maintenance".equals(ind) ? 3 : "critical".equals(ind) || "major".equals(ind) ? 2 : 1;
                }
                st.level = worst;
            }
            JSONArray inc = root.optJSONArray("incidents");
            if (inc != null && inc.length() > 0) st.incident = inc.getJSONObject(0).optString("name");
            switch (st.level) {
                case 0: st.label = "Serveurs Fortnite : tout fonctionne"; break;
                case 1: st.label = "Serveurs perturbés"; break;
                case 2: st.label = "Panne des serveurs en cours"; break;
                case 3: st.label = "Maintenance des serveurs"; break;
                default: break;
            }
        } catch (Exception ignored) {
        }
        return st;
    }

    private static int rank(String s) {
        switch (s) {
            case "operational": return 0;
            case "degraded_performance": return 1;
            case "partial_outage":
            case "major_outage": return 2;
            case "under_maintenance": return 3;
            default: return 0;
        }
    }

    // ------------------------------------------------------------------ astuces (contenu maison)

    static List<Item> tips() {
        String[][] t = {
                {"Entre dans la zone par les bords", "Plutôt que traverser le centre, longe la tempête : personne ne peut t'attaquer dans le dos et tu repères les joueurs devant toi."},
                {"Pose ta visée avant de sortir", "Pré-vise l'angle où l'ennemi va apparaître avant de quitter ton couvert : tu tires le premier."},
                {"Soigne-toi derrière un mur, pas en plein champ", "Même en Zéro Construction, un rocher ou un véhicule suffit. Un soin coupé, c'est des PV perdus."},
                {"Atterris loin du trajet du bus", "Les zones au bout de la trajectoire sont plus calmes : tu récupères du butin sans te battre dès la 1re minute."},
                {"Écoute avant de bouger", "Active la visualisation des effets sonores dans les réglages d'accessibilité : pas, coffres et tirs s'affichent à l'écran."},
                {"Garde une arme de près et une de loin", "Un fusil à pompe ou une mitraillette pour le corps à corps, un fusil d'assaut ou de précision pour la distance."},
                {"Recharge en sécurité", "Après un combat, recharge et soigne avant de piller : un troisième joueur arrive souvent au bruit."},
                {"Utilise la hauteur", "Le joueur en hauteur voit plus loin et prend moins de dégâts. Prends les collines et les toits."},
                {"Ne cours pas en ligne droite", "Zigzague et saute quand tu traverses un terrain découvert : tu es bien plus dur à toucher."},
                {"Vise la tête", "Un tir à la tête fait souvent le double de dégâts. Entraîne-toi en mode Créatif sur une carte de visée."},
                {"Fais tes quêtes en même temps", "Lis tes quêtes avant la partie et choisis ton point d'atterrissage pour en valider plusieurs d'un coup."},
                {"Règle ta sensibilité une fois pour toutes", "Changer souvent de sensibilité casse ta mémoire musculaire. Trouve-la en Créatif puis n'y touche plus."},
        };
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < t.length; i++) {
            Item it = new Item();
            it.kind = TIP;
            it.id = "tip" + i;
            it.title = t[i][0];
            it.body = t[i][1];
            it.source = "Astuce NewsFnt";
            it.color = Theme.OK_GREEN;
            out.add(it);
        }
        return out;
    }

    // ------------------------------------------------------------------ outils

    static final Comparator<Item> BY_TIME = new Comparator<Item>() {
        @Override
        public int compare(Item a, Item b) {
            return Long.compare(b.time, a.time);
        }
    };

    static long parseIso(String s) {
        if (s == null || s.isEmpty()) return 0;
        try {
            return OffsetDateTime.parse(s).toInstant().toEpochMilli();
        } catch (Exception e) {
            try {
                return Instant.parse(s).toEpochMilli();
            } catch (Exception e2) {
                return 0;
            }
        }
    }

    static long parseRfc(String s) {
        try {
            return ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
        } catch (Exception e) {
            return 0;
        }
    }

    static int hexColor(String hex, int fallback) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            if (h.length() == 8) h = h.substring(0, 6); // RRGGBBAA
            return Color.parseColor("#" + h);
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Millisecondes avant le prochain changement de boutique (00:00 UTC). */
    static long msToShopReset() {
        long now = System.currentTimeMillis();
        long day = 86400000L;
        return day - (now % day);
    }
}
