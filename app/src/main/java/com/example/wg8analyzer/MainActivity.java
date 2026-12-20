package com.example.wg8analyzer;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 40, 30, 30);

        TextView title = new TextView(this);
        title.setText("WG8 LIVE ANALYZER");
        title.setTextSize(23);
        layout.addView(title);

        Button permission = new Button(this);
        permission.setText("Allow Floating Permission");
        layout.addView(permission);

        permission.setOnClickListener(v -> {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        });

        Button start = new Button(this);
        start.setText("Start Floating Button");
        layout.addView(start);

        start.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) {
                startService(new Intent(this, BubbleService.class));
                finish();
            } else {
                title.setText("Please allow floating permission first.");
            }
        });

        setContentView(layout);
    }
}
