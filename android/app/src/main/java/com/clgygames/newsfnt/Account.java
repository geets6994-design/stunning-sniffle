package com.clgygames.newsfnt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Compte NewsFnt : pseudo + mot de passe, stocké sur Supabase.
 * Le jeton reste dans l'appli (sauvegarde Android incluse) : on reste connecté.
 */
final class Account {
    private static final String URL = "https://yjbhqeiteqxhiaubluun.supabase.co/rest/v1/rpc/";
    private static final String KEY = "sb_publishable_xy8qI-zlrMIgUn2T_-D3TQ_cSR0n0e3";

    final SharedPreferences prefs;

    Account(Context c) {
        prefs = c.getApplicationContext().getSharedPreferences("newsfnt", Context.MODE_PRIVATE);
    }

    static final class Error extends Exception {
        Error(String m) {
            super(m);
        }
    }

    boolean signedIn() {
        return !prefs.getString("token", "").isEmpty();
    }

    String username() {
        return profile().optString("username", "");
    }

    int xp() {
        return profile().optInt("xp", 0);
    }

    int streak() {
        return profile().optInt("streak", 0);
    }

    JSONObject profile() {
        try {
            return new JSONObject(prefs.getString("profile", "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    JSONObject settings() {
        JSONObject s = profile().optJSONObject("settings");
        return s != null ? s : new JSONObject();
    }

    boolean setting(String k, boolean def) {
        return settings().optBoolean(k, def);
    }

    JSONArray favorites() {
        JSONArray a = profile().optJSONArray("favorites");
        return a != null ? a : new JSONArray();
    }

    boolean isFavorite(String key) {
        JSONArray a = favorites();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && key.equals(o.optString("key"))) return true;
        }
        return false;
    }

    private void store(JSONObject res) {
        SharedPreferences.Editor e = prefs.edit();
        if (res.has("token")) e.putString("token", res.optString("token"));
        JSONObject p = res.has("profile") ? res.optJSONObject("profile") : res;
        if (p != null) e.putString("profile", p.toString());
        e.apply();
    }

    // ---------------------------------------------------------------- appels réseau (hors thread UI)

    void register(String user, String pass) throws Error {
        store(call("nf_register", obj("p_username", user, "p_password", pass)));
    }

    void login(String user, String pass) throws Error {
        store(call("nf_login", obj("p_username", user, "p_password", pass)));
    }

    void refresh() throws Error {
        store(call("nf_me", obj("p_token", token())));
    }

    int addXp(int amount) throws Error {
        JSONObject r = call("nf_add_xp", obj("p_token", token(), "p_amount", amount));
        int gain = r.optInt("gain");
        r.remove("gain");
        store(r);
        return gain;
    }

    /** Ajoute / retire un favori, localement tout de suite puis sur le serveur. */
    boolean toggleFavorite(Data.Item it) throws Error {
        JSONArray a = favorites();
        JSONArray next = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && it.key().equals(o.optString("key"))) removed = true;
            else if (o != null) next.put(o);
        }
        if (!removed) {
            JSONObject o = it.toJson();
            try {
                o.put("key", it.key());
            } catch (Exception ignored) {
            }
            JSONArray withNew = new JSONArray();
            withNew.put(o);
            for (int i = 0; i < next.length() && i < 199; i++) withNew.put(next.opt(i));
            next = withNew;
        }
        JSONObject p = profile();
        try {
            p.put("favorites", next);
        } catch (Exception ignored) {
        }
        prefs.edit().putString("profile", p.toString()).apply();
        store(call("nf_save", obj("p_token", token(), "p_favorites", next, "p_settings", settings())));
        return !removed;
    }

    void setSetting(String k, boolean v) throws Error {
        JSONObject s = settings();
        JSONObject p = profile();
        try {
            s.put(k, v);
            p.put("settings", s);
        } catch (Exception ignored) {
        }
        prefs.edit().putString("profile", p.toString()).apply();
        store(call("nf_save", obj("p_token", token(), "p_favorites", favorites(), "p_settings", s)));
    }

    JSONArray leaderboard() throws Error {
        try {
            byte[] b = Net.bytes(URL + "nf_leaderboard", headers(), "POST", "{}".getBytes(StandardCharsets.UTF_8));
            return new JSONArray(new String(b, StandardCharsets.UTF_8));
        } catch (Net.HttpError e) {
            throw new Error(message(e.body));
        } catch (Exception e) {
            throw new Error("Pas de connexion. Réessaie dans un instant.");
        }
    }

    void logout() {
        final String t = token();
        prefs.edit().remove("token").remove("profile").apply();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    call("nf_logout", obj("p_token", t));
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private String token() {
        return prefs.getString("token", "");
    }

    // ---------------------------------------------------------------- bas niveau

    private static Map<String, String> headers() {
        Map<String, String> h = new HashMap<>();
        h.put("apikey", KEY);
        h.put("Content-Type", "application/json");
        h.put("Accept", "application/json");
        return h;
    }

    private JSONObject call(String fn, JSONObject body) throws Error {
        try {
            byte[] b = Net.bytes(URL + fn, headers(), "POST", body.toString().getBytes(StandardCharsets.UTF_8));
            String s = new String(b, StandardCharsets.UTF_8).trim();
            if (s.isEmpty() || s.equals("null")) return new JSONObject();
            return new JSONObject(s);
        } catch (Net.HttpError e) {
            String m = message(e.body);
            if (m.startsWith("Ta session")) prefs.edit().remove("token").apply();
            throw new Error(m);
        } catch (Exception e) {
            throw new Error("Pas de connexion. Vérifie ton réseau et réessaie.");
        }
    }

    private static String message(String body) {
        String code = "";
        try {
            code = new JSONObject(body).optString("message");
        } catch (Exception ignored) {
        }
        switch (code) {
            case "PSEUDO_INVALIDE": return "Pseudo : 3 à 16 caractères, lettres, chiffres, point, tiret ou _.";
            case "MDP_TROP_COURT": return "Mot de passe : au moins 6 caractères.";
            case "PSEUDO_PRIS": return "Ce pseudo est déjà pris. Essaie une variante.";
            case "IDENTIFIANTS_INCORRECTS": return "Pseudo ou mot de passe incorrect.";
            case "SESSION_EXPIREE": return "Ta session a expiré. Reconnecte-toi.";
            case "DONNEES_TROP_GROSSES": return "Trop de favoris : retires-en quelques-uns.";
            default: return "Le serveur ne répond pas. Réessaie dans un instant.";
        }
    }

    private static JSONObject obj(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]);
        } catch (Exception ignored) {
        }
        return o;
    }
}
