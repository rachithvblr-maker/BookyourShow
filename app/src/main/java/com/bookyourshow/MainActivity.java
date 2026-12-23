package com.bookyourshow;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;

public class MainActivity extends Activity {
    private WebView web;
    private Store store;
    private Server server;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(new File(getFilesDir(), "show.properties"));
        web = new WebView(this);
        web.setBackgroundColor(0xFF0B0B12);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "App");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    @Override protected void onDestroy() {
        if (server != null) try { server.close(); } catch (IOException ignored) {}
        super.onDestroy();
    }

    private void reply(int n, String json) {
        runOnUiThread(() -> web.evaluateJavascript("done(" + n + "," + json + ")", null));
    }

    private boolean admin() { return getPackageName().endsWith(".studio"); }

    class Bridge {
        @JavascriptInterface public boolean isAdmin() { return admin(); }

        @JavascriptInterface public void find(int n) {
            new Thread(() -> reply(n, Store.q(Server.find()))).start();
        }

        @JavascriptInterface public synchronized String startServer() {
            if (!admin()) return "";
            try { if (server == null) server = new Server(store); }
            catch (IOException e) { return "Could not start"; }
            runOnUiThread(() -> getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            return Server.address();
        }

        @JavascriptInterface public void local(int n, String action, String form) {
            if (!admin()) return;
            try { reply(n, store.handle(action, Server.parse(form), true)); }
            catch (Exception e) { reply(n, Store.error("Something went wrong")); }
        }

        @JavascriptInterface public void remote(int n, String host, String action, String form) {
            new Thread(() -> {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL("http://" + host + ":" + Server.PORT + "/" + action).openConnection();
                    c.setConnectTimeout(4000); c.setReadTimeout(4000); c.setDoOutput(true);
                    try (OutputStream o = c.getOutputStream()) { o.write(form.getBytes("UTF-8")); }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    try (InputStream in = c.getInputStream()) {
                        byte[] buf = new byte[4096];
                        for (int r; (r = in.read(buf)) > 0; ) out.write(buf, 0, r);
                    }
                    reply(n, out.toString("UTF-8"));
                } catch (Exception e) {
                    reply(n, Store.error("Can't reach the theatre. Check the Wi-Fi and that the theatre is open."));
                }
            }).start();
        }

        @JavascriptInterface public void pay(String upi, String amount, String note) {
            Uri u = new Uri.Builder().scheme("upi").authority("pay").appendQueryParameter("pa", upi)
                    .appendQueryParameter("pn", "Book Your Show").appendQueryParameter("am", amount + ".00")
                    .appendQueryParameter("cu", "INR").appendQueryParameter("tn", note).build();
            runOnUiThread(() -> {
                try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW, u), "Pay with")); }
                catch (Exception e) { Toast.makeText(MainActivity.this, "No UPI app found", Toast.LENGTH_LONG).show(); }
            });
        }
    }
}
