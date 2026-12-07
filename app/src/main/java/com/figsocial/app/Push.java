package com.figsocial.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

final class Push {
    static final String CHANNEL = "figsocial_main";
    private static final int JOB_ID = 1;

    private Push() {
    }

    // Bildirim kanali, izin istegi ve 15 dakikada bir calisan arka plan kontrolu.
    static void setup(Activity a) {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
                nm.createNotificationChannel(new NotificationChannel(
                        CHANNEL, "Bildirimler", NotificationManager.IMPORTANCE_DEFAULT));
            }
            if (Build.VERSION.SDK_INT >= 33
                    && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
            }
            JobScheduler js = (JobScheduler) a.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js.getPendingJob(JOB_ID) == null) {
                js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(a, PollJob.class))
                        .setPeriodic(15 * 60 * 1000L)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPersisted(true)
                        .build());
            }
        } catch (Exception ignored) {
            // Bildirim kurulumu basarisiz olsa da uygulama acilmali.
        }
    }
}
