package com.clgygames.newsfnt;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.List;

/** Surveille les nouveautés en arrière-plan (toutes les 30 min) et prévient seulement s'il y a du neuf. */
public class Watcher extends JobService {
    static final String CHANNEL = "direct";
    private static final int JOB_ID = 4242;

    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js == null) return;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_ID) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, Watcher.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(30 * 60 * 1000L)
                .setPersisted(true)
                .build();
        try {
            js.schedule(job);
        } catch (Exception ignored) {
        }
    }

    static void channel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "En direct", NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription("Nouvelles news, boutique du jour, état des serveurs");
        nm.createNotificationChannel(ch);
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    check(getApplicationContext());
                } catch (Throwable ignored) {
                }
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    static void check(Context c) throws Exception {
        Account acc = new Account(c);
        if (!acc.signedIn()) return;
        SharedPreferences w = c.getSharedPreferences("watch", MODE_PRIVATE);
        channel(c);

        if (acc.setting("notifNews", true)) {
            String[] hash = new String[1];
            List<Data.Item> news = Data.epicNews(c, hash);
            String old = w.getString("newsHash", "");
            if (hash[0] != null && !hash[0].isEmpty() && !hash[0].equals(old)) {
                w.edit().putString("newsHash", hash[0]).apply();
                if (!old.isEmpty() && !news.isEmpty()) {
                    notify(c, 1, "Nouvelle news Fortnite", news.get(0).title);
                }
            }
        }

        if (acc.setting("notifShop", true)) {
            long day = System.currentTimeMillis() / 86400000L;
            if (w.getLong("shopDay", -1) != day) {
                Data.Shop s = Data.shop(c);
                if (!s.items.isEmpty() && !s.hash.equals(w.getString("shopHash", ""))) {
                    boolean first = w.getString("shopHash", "").isEmpty();
                    w.edit().putLong("shopDay", day).putString("shopHash", s.hash).apply();
                    if (!first) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < Math.min(3, s.items.size()); i++) {
                            if (i > 0) sb.append(", ");
                            sb.append(s.items.get(i).title);
                        }
                        notify(c, 2, "La boutique du jour est arrivée", sb + " et " + Math.max(0, s.items.size() - 3) + " autres");
                    }
                }
            }
        }

        if (acc.setting("notifServers", true)) {
            Data.Status st = Data.status(c);
            int last = w.getInt("statusLevel", 0);
            if (st.level >= 0 && st.level != last) {
                w.edit().putInt("statusLevel", st.level).apply();
                if (st.level > 0) notify(c, 3, st.label, st.incident.isEmpty() ? "Touche pour voir le direct." : st.incident);
                else if (last > 0) notify(c, 3, "Les serveurs sont revenus", "Tout fonctionne à nouveau.");
            }
        }
    }

    static void notify(Context c, int id, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || !nm.areNotificationsEnabled()) return;
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setColor(Theme.YELLOW)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        nm.notify(id, n);
    }
}
