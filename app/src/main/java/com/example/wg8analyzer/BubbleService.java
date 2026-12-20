package com.example.wg8analyzer;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;

public class BubbleService extends Service {

    WindowManager wm;
    Button bubble;
    LinearLayout panel;
    WebView webView;
    TextView scanStatus;

    Handler handler = new Handler(Looper.getMainLooper());
    String lastText = "";

    int dp(int value) {
        return (int)(value * getResources()
            .getDisplayMetrics().density);
    }

    @Override
    public void onCreate() {
        super.onCreate();

        wm = (WindowManager)getSystemService(WINDOW_SERVICE);

        bubble = new Button(this);
        bubble.setText("WG8");

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                dp(65),
                dp(55),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            );

        params.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;

        wm.addView(bubble, params);

        bubble.setOnClickListener(v -> showPanel());
    }

    void showPanel() {

        if (panel != null) return;

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(8), dp(8), dp(8));

        TextView title = new TextView(this);
        title.setText("WG8 LIVE ANALYZER");
        title.setTextSize(20);
        panel.addView(title);

        scanStatus = new TextView(this);
        scanStatus.setText("Scanner: STOPPED");
        panel.addView(scanStatus);

        Button startScan = new Button(this);
        startScan.setText("START SCAN");
        panel.addView(startScan);

        Button stopScan = new Button(this);
        stopScan.setText("STOP SCAN");
        panel.addView(stopScan);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.setWebViewClient(new WebViewClient());

        panel.addView(
            webView,
            new LinearLayout.LayoutParams(-1, 0, 1)
        );

        webView.loadUrl("file:///android_asset/index.html");

        Button close = new Button(this);
        close.setText("CLOSE");
        panel.addView(close);

        WindowManager.LayoutParams p =
            new WindowManager.LayoutParams(
                dp(340),
                dp(550),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            );

        p.gravity = Gravity.CENTER;

        wm.addView(panel, p);

        startScan.setOnClickListener(v -> {

            Intent intent = new Intent(this, MainActivity.class);

            intent.setAction("REQUEST_SCAN");

            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);

            scanStatus.setText("Scanner: Permission Required");
        });

        stopScan.setOnClickListener(v -> {

            stopService(
                new Intent(this, ScreenCaptureService.class)
            );

            scanStatus.setText("Scanner: STOPPED");
        });

        close.setOnClickListener(v -> {

            handler.removeCallbacks(updateTask);

            if (webView != null) {
                webView.stopLoading();
                webView.destroy();
            }

            wm.removeView(panel);

            panel = null;
            webView = null;
            scanStatus = null;
        });

        handler.post(updateTask);
    }

    Runnable updateTask = new Runnable() {

        @Override
        public void run() {

            if (webView == null || panel == null) return;

            String text = getSharedPreferences(
                "WG8",
                MODE_PRIVATE
            ).getString("screen_text", "");

            if (!text.isEmpty() && !text.equals(lastText)) {

                lastText = text;

                String safe =
                    org.json.JSONObject.quote(text);

                webView.evaluateJavascript(
                    "if(typeof receiveGameText === 'function'){" +
                    "receiveGameText(" + safe + ");}",
                    null
                );
            }

            handler.postDelayed(this, 2000);
        }
    };

    @Override
    public void onDestroy() {

        handler.removeCallbacks(updateTask);

        if (panel != null) {
            if (webView != null) {
                webView.stopLoading();
                webView.destroy();
            }
            wm.removeView(panel);
        }

        if (bubble != null) {
            wm.removeView(bubble);
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
