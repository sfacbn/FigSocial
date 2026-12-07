package com.figsocial.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Uygulama kapaliyken yaklasik 15 dakikada bir Supabase'e bakar:
// yeni mesaj, konuna yorum, yorumuna yanit ve yeni begeniler icin bildirim gonderir.
public class PollJob extends JobService {
    private static final String BASE = "https://qeemcoceviixuguhbkwa.supabase.co/rest/v1/";
    private static final String KEY = "sb_publishable_rdBuEs8UnSbxMlQV2ZoV7g_tWqABZ3_";

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            try {
                check();
            } catch (Exception ignored) {
                // Ag hatasi: bir sonraki turda yeniden denenir.
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    private void check() throws Exception {
        SharedPreferences sp = getSharedPreferences("fig", MODE_PRIVATE);
        String nick = sp.getString("nick", null);
        String token = sp.getString("token", null);
        if (nick == null || token == null || !nick.matches("user[0-9]{1,8}")) return;
        // Uygulama acik ve kullaniliyorsa sayfa kendi bildirimini gosterir.
        if (System.currentTimeMillis() - sp.getLong("aliveAt", 0) < 30000) return;

        long msgAfter = sp.getLong("msgAfter", 0);
        long cAfter = sp.getLong("cAfter", 0);
        int likesBase = sp.getInt("likes", -1);
        List<String> lines = new ArrayList<>();

        // 1) Ozel mesajlar
        JSONObject args = new JSONObject();
        args.put("p_nick", nick);
        args.put("p_token", token);
        args.put("p_after", msgAfter);
        JSONArray msgs = new JSONArray(http("POST", "rpc/get_messages", args.toString()));
        long newMsgAfter = msgAfter;
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.getJSONObject(i);
            newMsgAfter = Math.max(newMsgAfter, m.getLong("id"));
            String from = m.getString("from_nick");
            if (!from.equals(nick)) {
                lines.add(from + ": " + snippet(m.getString("body")));
            }
        }

        // 2) Benim konularim ve yorumlarim (yorum, yanit ve begeni icin gerekli)
        Set<Long> myPosts = ids("posts?select=id&nick=eq." + nick + "&order=id.desc&limit=300");
        Set<Long> myComments = ids("comments?select=id&nick=eq." + nick + "&order=id.desc&limit=300");

        // 3) Baskalarinin yeni yorumlari
        JSONArray cs = new JSONArray(http("GET",
                "comments?select=id,post_id,parent_id,nick,body&nick=neq." + nick
                        + "&id=gt." + cAfter + "&order=id&limit=100", null));
        long newCAfter = cAfter;
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.getJSONObject(i);
            newCAfter = Math.max(newCAfter, c.getLong("id"));
            long postId = c.getLong("post_id");
            long parent = c.isNull("parent_id") ? -1 : c.getLong("parent_id");
            String who = c.getString("nick");
            if (parent > 0 && myComments.contains(parent)) {
                lines.add(who + " yorumuna yanit verdi: " + snippet(c.getString("body")));
            } else if (myPosts.contains(postId)) {
                lines.add(who + " konuna yorum yapti: " + snippet(c.getString("body")));
            }
        }

        // 4) Begeniler: baskalarinin verdigi toplam begeni sayisi artarsa haber ver
        int total = 0;
        if (!myPosts.isEmpty()) {
            total += count("post_votes?select=post_id&val=eq.1&voter=neq." + nick
                    + "&post_id=in.(" + join(myPosts) + ")&limit=1000");
        }
        if (!myComments.isEmpty()) {
            total += count("comment_votes?select=comment_id&val=eq.1&voter=neq." + nick
                    + "&comment_id=in.(" + join(myComments) + ")&limit=1000");
        }
        if (likesBase >= 0 && total > likesBase) {
            lines.add((total - likesBase) + " yeni begeni aldin");
        }

        sp.edit().putLong("msgAfter", newMsgAfter).putLong("cAfter", newCAfter).putInt("likes", total).apply();
        if (!lines.isEmpty()) notifyUser(lines);
    }

    private void notifyUser(List<String> lines) {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, Push.CHANNEL)
                : new Notification.Builder(this);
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
        nm.notify(1, b.build());
    }

    private static String snippet(String s) {
        s = s.replace('\n', ' ');
        return s.length() > 80 ? s.substring(0, 80) + "..." : s;
    }

    private static String join(Set<Long> ids) {
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        return sb.toString();
    }

    private Set<Long> ids(String path) throws Exception {
        JSONArray a = new JSONArray(http("GET", path, null));
        Set<Long> out = new HashSet<>();
        for (int i = 0; i < a.length(); i++) out.add(a.getJSONObject(i).getLong("id"));
        return out;
    }

    private int count(String path) throws Exception {
        return new JSONArray(http("GET", path, null)).length();
    }

    private String http(String method, String path, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            c.setRequestProperty("apikey", KEY);
            c.setRequestProperty("Content-Type", "application/json");
            if (body != null) {
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) {
                    o.write(body.getBytes("UTF-8"));
                }
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = read(in);
            if (code >= 400) throw new IOException(code + " " + text);
            return text;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream i = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = i.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }
}
