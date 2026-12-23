package com.bookyourshow;

import android.app.Activity;
import android.content.Intent;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

final class Scanner {
    static void start(Activity a) {
        IntentIntegrator i = new IntentIntegrator(a);
        i.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE);
        i.setPrompt("Point at the ticket QR");
        i.setBeepEnabled(false);
        i.initiateScan();
    }

    static String result(int request, int result, Intent data) {
        IntentResult r = IntentIntegrator.parseActivityResult(request, result, data);
        return r == null ? null : r.getContents();
    }
}
