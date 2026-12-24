package com.bookyourshow;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;
    private PermissionRequest cameraRequest;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFF0B0B12);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest r) {
                runOnUiThread(() -> {
                    if (!java.util.Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) { r.deny(); return; }
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) { allow(r); return; }
                    cameraRequest = r;
                    requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
                });
            }
        });
        web.addJavascriptInterface(new Bridge(), "App");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    private void reply(int n, String json) {
        runOnUiThread(() -> web.evaluateJavascript("done(" + n + "," + json + ")", null));
    }

    private void allow(PermissionRequest r) {
        r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (cameraRequest == null) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) allow(cameraRequest);
        else cameraRequest.deny();
        cameraRequest = null;
    }

    class Bridge {
        @JavascriptInterface public boolean isAdmin() { return getPackageName().endsWith(".studio") || isGate(); }

        @JavascriptInterface public boolean isGate() { return getPackageName().endsWith(".gate"); }

        @JavascriptInterface public String decode(String image) { return Scanner.decode(image); }

        @JavascriptInterface public void send(int n, String url, String form) {
            new Thread(() -> {
                try {
                    if (!url.startsWith("https://script.google.com/")) throw new IOException("Bad link");
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setDoOutput(true);
                    try (OutputStream o = c.getOutputStream()) { o.write(form.getBytes("UTF-8")); }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    try (InputStream in = c.getInputStream()) {
                        byte[] buf = new byte[4096];
                        for (int r; (r = in.read(buf)) > 0; ) out.write(buf, 0, r);
                    }
                    // Only well-formed JSON is ever handed to the page.
                    reply(n, new JSONObject(out.toString("UTF-8")).toString());
                } catch (Exception e) {
                    reply(n, "{\"ok\":false,\"offline\":true,\"error\":\"Can't reach the theatre. Check your internet and try again.\"}");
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
