package com.example.wg8analyzer;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final int SCREEN_REQUEST = 1001;
    TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 35, 25, 25);

        TextView title = new TextView(this);
        title.setText("WG8 LIVE ANALYZER");
        title.setTextSize(23);
        layout.addView(title);

        status = new TextView(this);
        status.setText("Analyzer Ready");
        layout.addView(status);

        Button permission = new Button(this);
        permission.setText("ALLOW FLOATING PERMISSION");
        layout.addView(permission);

        permission.setOnClickListener(v -> {
            Intent i = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            );
            startActivity(i);
        });

        Button bubble = new Button(this);
        bubble.setText("START FLOATING BUBBLE");
        layout.addView(bubble);

        bubble.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) {
                startService(new Intent(this, BubbleService.class));
                status.setText("Floating Bubble Started");
            } else {
                status.setText("Allow Floating Permission First");
            }
        });

        Button scan = new Button(this);
        scan.setText("START AUTO SCAN");
        layout.addView(scan);

        scan.setOnClickListener(v -> {
            MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(
                    MEDIA_PROJECTION_SERVICE
                );

            startActivityForResult(
                manager.createScreenCaptureIntent(),
                SCREEN_REQUEST
            );
        });

        setContentView(layout);
    }

    @Override
    protected void onActivityResult(
        int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == SCREEN_REQUEST) {
            if (resultCode == RESULT_OK && data != null) {

                Intent service = new Intent(
                    this, ScreenCaptureService.class
                );

                service.putExtra("resultCode", resultCode);
                service.putExtra("data", data);

                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(service);
                } else {
                    startService(service);
                }

                status.setText("Screen Scan Started");
            } else {
                status.setText("Screen Permission Denied");
            }
        }
    }
}
