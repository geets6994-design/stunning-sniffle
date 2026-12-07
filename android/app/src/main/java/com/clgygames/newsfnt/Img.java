package com.clgygames.newsfnt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Chargeur d'images : mémoire + disque, redimensionné à la largeur voulue. */
final class Img {
    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(
            (int) Math.min(Runtime.getRuntime().maxMemory() / 6, 64L * 1024 * 1024)) {
        @Override
        protected int sizeOf(String k, Bitmap b) {
            return b.getByteCount();
        }
    };

    private Img() {}

    static void load(final ImageView v, final String url, final int targetW) {
        v.setTag(url);
        v.setImageDrawable(null);
        if (url == null || url.isEmpty()) return;
        final String key = url + "#" + targetW;
        Bitmap hit = MEM.get(key);
        if (hit != null) {
            v.setImageBitmap(hit);
            return;
        }
        final Context ctx = v.getContext().getApplicationContext();
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap b = fetch(ctx, url, targetW);
                if (b == null) return;
                MEM.put(key, b);
                UI.post(new Runnable() {
                    @Override
                    public void run() {
                        if (url.equals(v.getTag())) {
                            v.setAlpha(0f);
                            v.setImageBitmap(b);
                            v.animate().alpha(1f).setDuration(180).start();
                        }
                    }
                });
            }
        });
    }

    private static Bitmap fetch(Context ctx, String url, int targetW) {
        try {
            File dir = new File(ctx.getCacheDir(), "img");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, Integer.toHexString(url.hashCode()) + "_" + url.length());
            byte[] data;
            if (f.exists() && f.length() > 0) {
                data = Net.read(new java.io.FileInputStream(f));
            } else {
                data = Net.bytes(url, null, null, null);
                try (FileOutputStream o = new FileOutputStream(f)) {
                    o.write(data);
                }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            int sample = 1;
            while (targetW > 0 && o.outWidth / (sample * 2) >= targetW) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = "image/jpeg".equals(o.outMimeType) ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            return null;
        }
    }
}
