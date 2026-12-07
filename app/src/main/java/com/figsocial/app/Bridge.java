package com.figsocial.app;

import android.content.Context;
import android.webkit.JavascriptInterface;

// Sayfadan (index.html) Android tarafina giden kucuk kopru.
// Arka plan kontrolu, hangi mesaj/yorumu gordugunu ve kim oldugunu buradan ogrenir.
final class Bridge {
    private final Context ctx;

    Bridge(Context c) {
        ctx = c.getApplicationContext();
    }

    @JavascriptInterface
    public void sync(String nick, String token, long msgAfter, long commentAfter, int likes) {
        if (nick == null || token == null) return;
        ctx.getSharedPreferences("fig", Context.MODE_PRIVATE).edit()
                .putString("nick", nick)
                .putString("token", token)
                .putLong("msgAfter", msgAfter)
                .putLong("cAfter", commentAfter)
                .putInt("likes", likes)
                .apply();
    }

    // Uygulama acikken sayfa birkac saniyede bir bunu cagirir; arka plan kontrolu bu sirada bildirim gondermez.
    @JavascriptInterface
    public void alive() {
        ctx.getSharedPreferences("fig", Context.MODE_PRIVATE).edit()
                .putLong("aliveAt", System.currentTimeMillis())
                .apply();
    }
}
