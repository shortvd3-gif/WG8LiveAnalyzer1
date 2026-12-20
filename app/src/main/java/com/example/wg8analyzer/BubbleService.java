package com.example.wg8analyzer;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.LinearLayout;

public class BubbleService extends Service {

    WindowManager wm;
    Button bubble;
    LinearLayout panel;

    @Override
    public void onCreate() {
        super.onCreate();

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        bubble = new Button(this);
        bubble.setText("WG8");

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                150,
                120,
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
        panel.setPadding(20, 20, 20, 20);

        TextView text = new TextView(this);
        text.setText(
            "WG8 LIVE ANALYZER\n\n" +
            "Floating Analyzer Active\n\n" +
            "Game results cannot be predicted with certainty."
        );

        panel.addView(text);

        Button close = new Button(this);
        close.setText("CLOSE");
        panel.addView(close);

        WindowManager.LayoutParams p =
            new WindowManager.LayoutParams(
                650,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            );

        p.gravity = Gravity.CENTER;

        wm.addView(panel, p);

        close.setOnClickListener(v -> {
            wm.removeView(panel);
            panel = null;
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (panel != null) wm.removeView(panel);
        if (bubble != null) wm.removeView(bubble);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
