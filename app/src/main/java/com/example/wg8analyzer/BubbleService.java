package com.example.wg8analyzer;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.os.Handler;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class BubbleService extends Service {

    WindowManager wm;
    Button bubble;
    LinearLayout panel;
    WebView webView;

    Handler handler = new Handler();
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

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);

        webView.setWebViewClient(new WebViewClient());

        webView.loadUrl("file:///android_asset/index.html");

        panel.addView(webView,
            new LinearLayout.LayoutParams(-1, 0, 1));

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

        close.setOnClickListener(v -> {
            handler.removeCallbacks(updateTask);
            wm.removeView(panel);
            panel = null;
            webView = null;
        });

        handler.post(updateTask);
    }

    Runnable updateTask = new Runnable() {
        @Override
        public void run() {

            if (webView == null) return;

            String text = getSharedPreferences(
                "WG8", MODE_PRIVATE
            ).getString("screen_text", "");

            if (!text.equals(lastText) && !text.isEmpty()) {

                lastText = text;

                String safe = org.json.JSONObject.quote(text);

                webView.evaluateJavascript(
                    "if(typeof receiveGameText==='function')" +
                    "{receiveGameText(" + safe + ");}",
                    null
                );
            }

            handler.postDelayed(this, 2000);
        }
    };

    @Override
    public void onDestroy() {
        handler.removeCallbacks(updateTask);

        if (panel != null) wm.removeView(panel);
        if (bubble != null) wm.removeView(bubble);

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
