package com.figsocial.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

final class Push {
    static final String ALERT_CHANNEL = "figsocial_alerts";
    static final String SERVICE_CHANNEL = "figsocial_service";
    private static final int JOB_ID = 1;

    private Push() {
    }

    // Bildirim kanallari (uygulama ve servis ortak kullanir).
    static void channels(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(
                ALERT_CHANNEL, "Bildirimler", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(
                SERVICE_CHANNEL, "Arka plan bağlantısı", NotificationManager.IMPORTANCE_LOW));
    }

    // Kanallar, izin istegi, surekli servis ve yedek is.
    static void setup(Activity a) {
        try {
            channels(a);
            if (Build.VERSION.SDK_INT >= 33
                    && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
            }
        } catch (Exception ignored) {
            // Kurulum basarisiz olsa da uygulama acilmali.
        }
        try {
            Intent svc = new Intent(a, NotifyService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                a.startForegroundService(svc);
            } else {
                a.startService(svc);
            }
        } catch (Exception ignored) {
            // Servis baslatilamazsa yedek is devreye girer.
        }
        try {
            JobScheduler js = (JobScheduler) a.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js.getPendingJob(JOB_ID) == null) {
                js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(a, PollJob.class))
                        .setPeriodic(15 * 60 * 1000L)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPersisted(true)
                        .build());
            }
        } catch (Exception ignored) {
            // Yedek is kurulamazsa sorun degil.
        }
    }
}
