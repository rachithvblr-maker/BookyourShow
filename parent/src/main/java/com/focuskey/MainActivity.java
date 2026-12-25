package com.focuskey;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.util.Base64;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;

public class MainActivity extends Activity {
    private LinearLayout root;
    private TextView status;
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("key", MODE_PRIVATE);
        try { makeKeys(); } catch (Exception e) { throw new RuntimeException(e); }

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int d = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(d, d * 2, d, d);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.addView(root);
        setContentView(scroll);

        text("Parent Key", 32);
        text("Pairing code (type it in the student's FocusLock):", 16);
        text(prefs.getString("code", ""), 30);
        button("Send pairing key", () -> send("KEY|" + prefs.getString("pub", ""), false));
        button("UNLOCK", () -> command("UNLOCK", 0));
        text("Lock for how many minutes? (1 to 240)", 16);
        EditText mins = new EditText(this);
        mins.setInputType(InputType.TYPE_CLASS_NUMBER);
        mins.setTextColor(Color.WHITE);
        mins.setText("60");
        root.addView(mins);
        button("LOCK", () -> {
            int m;
            try { m = Integer.parseInt(mins.getText().toString().trim()); } catch (NumberFormatException e) { m = 0; }
            if (m < 1 || m > 240) status.setText("Enter 1 to 240 minutes");
            else command("LOCK", m);
        });
        status = text("", 18);
    }

    private TextView text(String s, int size) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(Color.WHITE);
        v.setPadding(0, 16, 0, 16);
        root.addView(v);
        return v;
    }

    private void button(String s, Runnable r) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(20);
        b.setOnClickListener(v -> r.run());
        root.addView(b);
    }

    private void makeKeys() throws Exception {
        if (prefs.contains("priv")) return;
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(256);
        KeyPair k = g.generateKeyPair();
        String abc = "abcdefghjkmnpqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 10; i++) code.append(abc.charAt(r.nextInt(abc.length())));
        prefs.edit().putString("code", code.toString())
                .putString("pub", Base64.encodeToString(k.getPublic().getEncoded(), Base64.NO_WRAP))
                .putString("priv", Base64.encodeToString(k.getPrivate().getEncoded(), Base64.NO_WRAP))
                .commit();
    }

    private void command(String cmd, int minutes) {
        try {
            String body = cmd + "|" + minutes + "|" + System.currentTimeMillis();
            PrivateKey key = KeyFactory.getInstance("EC").generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.decode(prefs.getString("priv", ""), Base64.NO_WRAP)));
            Signature s = Signature.getInstance("SHA256withECDSA");
            s.initSign(key);
            s.update(body.getBytes(StandardCharsets.UTF_8));
            send("CMD|" + body + "|" + Base64.encodeToString(s.sign(), Base64.NO_WRAP), true);
        } catch (Exception e) {
            status.setText("Could not sign: " + e.getMessage());
        }
    }

    private void send(String message, boolean waitForReply) {
        status.setText("Sending...");
        String url = "https://ntfy.sh/focuslock-" + prefs.getString("code", "");
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                try (OutputStream o = c.getOutputStream()) { o.write(message.getBytes(StandardCharsets.UTF_8)); }
                if (c.getResponseCode() != 200) throw new Exception("server said " + c.getResponseCode());
                if (!waitForReply) { show("Pairing key sent. Now pair the student phone."); return; }
                show("Sent. Waiting for the student phone...");
                String want = "ACK|" + message.split("\\|")[3];
                for (int i = 0; i < 6; i++) {
                    Thread.sleep(6000);
                    HttpURLConnection r = (HttpURLConnection) new URL(url + "/json?poll=1&since=2m").openConnection();
                    r.setConnectTimeout(8000);
                    r.setReadTimeout(8000);
                    try (BufferedReader in = new BufferedReader(new InputStreamReader(r.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = in.readLine()) != null)
                            if (line.contains(want.replace("|", "|"))) { show("Done on the student phone."); return; }
                    }
                }
                show("No reply. Check that the student phone has internet.");
            } catch (Exception e) {
                show("Failed: " + e.getMessage());
            }
        }).start();
    }

    private void show(String s) { runOnUiThread(() -> status.setText(s)); }
}
