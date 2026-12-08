package com.figsocial.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

// Uygulama kapaliyken de calisan on plan servisi: 15 saniyede bir sunucuya bakar.
// Android bu tur servisler icin kalici bir bildirim gosterir.
public class NotifyService extends Service {
    private static final int FOREGROUND_ID = 2;
    private static final long EVERY_MS = 15000;
    private volatile boolean running;
    private Thread worker;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Push.channels(this);
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 1, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, Push.SERVICE_CHANNEL)
                : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle("FiG social")
                .setContentText("Yeni mesaj ve yorumlar için bakılıyor")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(FOREGROUND_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(FOREGROUND_ID, n);
        }

        if (worker == null) {
            running = true;
            worker = new Thread(() -> {
                while (running) {
                    try {
                        Checker.run(this, 15000);
                    } catch (Exception ignored) {
                        // Ag hatasi: bir sonraki turda yeniden denenir.
                    }
                    try {
                        Thread.sleep(EVERY_MS);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            worker.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        worker = null;
        super.onDestroy();
    }
}
