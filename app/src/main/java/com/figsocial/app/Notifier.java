package com.figsocial.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.List;

final class Notifier {
    private Notifier() {
    }

    static void show(Context ctx, List<String> lines) {
        if (Build.VERSION.SDK_INT >= 33
                && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Push.channels(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, Push.ALERT_CHANNEL)
                : new Notification.Builder(ctx);
        b.setSmallIcon(R.drawable.ic_notify)
                .setContentTitle(lines.size() == 1 ? "FiG social" : lines.size() + " yeni bildirim")
                .setContentText(lines.get(0))
                .setContentIntent(pi)
                .setAutoCancel(true);
        if (lines.size() > 1) {
            Notification.InboxStyle style = new Notification.InboxStyle();
            for (int i = 0; i < lines.size() && i < 5; i++) style.addLine(lines.get(i));
            b.setStyle(style);
        }
        // Her grup ayri bildirim olsun, oncekinin uzerine yazilmasin.
        nm.notify((int) (System.currentTimeMillis() / 1000), b.build());
    }
}
