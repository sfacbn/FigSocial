package com.figsocial.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

// Sunucuya tek istekle sorar: yeni mesaj, konuna yorum, yorumuna yanit, yeni begeni var mi?
// Hem surekli calisan servis hem de yedek is (PollJob) bunu kullanir.
final class Checker {
    private Checker() {
    }

    static synchronized void run(Context ctx, long skipIfAliveMs) throws Exception {
        SharedPreferences sp = ctx.getSharedPreferences("fig", Context.MODE_PRIVATE);
        String nick = sp.getString("nick", null);
        String token = sp.getString("token", null);
        if (nick == null || token == null || !nick.matches("user[0-9]{1,8}")) return;
        // Uygulama acik ve kullaniliyorsa sayfa kendi uyarisini gosterir.
        if (System.currentTimeMillis() - sp.getLong("aliveAt", 0) < skipIfAliveMs) return;

        JSONObject args = new JSONObject();
        args.put("p_nick", nick);
        args.put("p_token", token);
        args.put("p_msg_after", sp.getLong("msgAfter", 0));
        args.put("p_comment_after", sp.getLong("cAfter", 0));
        String raw = Http.post("rpc/get_activity", args.toString()).trim();
        if (raw.isEmpty() || raw.equals("null")) return;
        JSONObject o = new JSONObject(raw);

        List<String> lines = new ArrayList<>();
        JSONArray msgs = o.getJSONArray("msgs");
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.getJSONObject(i);
            lines.add(m.getString("from") + ": " + snippet(m.getString("body")));
        }
        JSONArray cs = o.getJSONArray("comments");
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.getJSONObject(i);
            String who = c.getString("who");
            String text = snippet(c.getString("body"));
            if (c.optBoolean("reply", false)) {
                lines.add(who + " yorumuna yanıt verdi: " + text);
            } else {
                lines.add(who + " konuna yorum yaptı: " + text);
            }
        }
        int likes = o.getInt("likes");
        int base = sp.getInt("likes", -1);
        if (base >= 0 && likes > base) {
            lines.add((likes - base) + " yeni beğeni aldın");
        }

        sp.edit()
                .putLong("msgAfter", o.getLong("max_msg"))
                .putLong("cAfter", o.getLong("max_comment"))
                .putInt("likes", likes)
                .apply();
        if (!lines.isEmpty()) Notifier.show(ctx, lines);
    }

    private static String snippet(String s) {
        s = s.replace('\n', ' ');
        return s.length() > 80 ? s.substring(0, 80) + "..." : s;
    }
}
