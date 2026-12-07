package com.clgygames.newsfnt;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** HTTP minimal avec cache disque (pour afficher quelque chose hors ligne). */
final class Net {
    static final String UA = "NewsFnt/1.0 (Android)";

    private Net() {}

    static byte[] bytes(String url, Map<String, String> headers, String method, byte[] body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "fr-FR,fr;q=0.9");
        if (headers != null) for (Map.Entry<String, String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue());
        if (method != null) c.setRequestMethod(method);
        if (body != null) {
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) {
                o.write(body);
            }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        byte[] data = read(in);
        c.disconnect();
        if (code >= 400) throw new HttpError(code, new String(data, StandardCharsets.UTF_8));
        return data;
    }

    static String get(String url) throws Exception {
        return new String(bytes(url, null, null, null), StandardCharsets.UTF_8);
    }

    /** GET avec repli sur la dernière copie connue en cas d'échec réseau. */
    static String cached(Context ctx, String key, String url) throws Exception {
        File f = new File(ctx.getCacheDir(), "feed_" + key);
        try {
            String s = get(url);
            try (FileOutputStream o = new FileOutputStream(f)) {
                o.write(s.getBytes(StandardCharsets.UTF_8));
            }
            return s;
        } catch (Exception e) {
            if (f.exists()) {
                try (FileInputStream in = new FileInputStream(f)) {
                    return new String(read(in), StandardCharsets.UTF_8);
                }
            }
            throw e;
        }
    }

    static byte[] read(InputStream in) throws Exception {
        if (in == null) return new byte[0];
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toByteArray();
    }

    static final class HttpError extends Exception {
        final int code;
        final String body;

        HttpError(int code, String body) {
            super("HTTP " + code);
            this.code = code;
            this.body = body;
        }
    }
}
