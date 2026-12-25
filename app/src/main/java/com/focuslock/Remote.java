package com.focuslock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Talks to the Parent Key app through ntfy.sh. Only commands signed by the paired parent phone count. */
final class Remote {
    static boolean paired(Context c) { return Store.p(c).contains("parentKey"); }

    private static String url(String code) { return "https://ntfy.sh/focuslock-" + code; }

    private static List<String> read(String code, String since) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url(code) + "/json?poll=1&since=" + since).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        List<String> out = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                JSONObject o = new JSONObject(line);
                if ("message".equals(o.optString("event"))) out.add(o.optString("message"));
            }
        }
        return out;
    }

    private static PublicKey key(String b64) throws Exception {
        return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.decode(b64, Base64.NO_WRAP)));
    }

    /** Network call: run off the main thread. */
    static boolean pair(Context c, String code) {
        try {
            String found = null;
            for (String m : read(code, "1h")) if (m.startsWith("KEY|")) found = m.substring(4);
            if (found == null) return false;
            key(found);
            Store.p(c).edit().putString("parentKey", found).putString("code", code).commit();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Network call: run off the main thread. */
    static void poll(Context c) {
        SharedPreferences p = Store.p(c);
        if (!paired(c)) return;
        String code = p.getString("code", "");
        try {
            for (String m : read(code, "5m")) {
                String[] a = m.split("\\|");
                if (a.length != 5 || !a[0].equals("CMD")) continue;
                long ts = Long.parseLong(a[3]);
                if (ts <= p.getLong("lastTs", 0) || Math.abs(System.currentTimeMillis() - ts) > 300000) continue;
                Signature s = Signature.getInstance("SHA256withECDSA");
                s.initVerify(key(p.getString("parentKey", "")));
                s.update((a[1] + "|" + a[2] + "|" + a[3]).getBytes(StandardCharsets.UTF_8));
                if (!s.verify(Base64.decode(a[4], Base64.NO_WRAP))) continue;
                p.edit().putLong("lastTs", ts).commit();
                int minutes = Integer.parseInt(a[2]);
                if (a[1].equals("UNLOCK")) p.edit().putBoolean("running", false).commit();
                else if (a[1].equals("LOCK") && minutes >= 1 && minutes <= 240)
                    Store.start(c, minutes, 1, 1, p.getBoolean("strict", true));
                reply(code, "ACK|" + ts);
            }
        } catch (Exception ignored) {
            // No internet: the timer carries on by itself.
        }
    }

    private static void reply(String code, String message) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url(code)).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(8000);
        try (OutputStream o = c.getOutputStream()) { o.write(message.getBytes(StandardCharsets.UTF_8)); }
        c.getResponseCode();
    }
}
