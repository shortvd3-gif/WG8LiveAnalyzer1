package com.example.wg8analyzer;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.content.pm.ServiceInfo;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

public class ScreenCaptureService extends Service {

private MediaProjection projection;
private VirtualDisplay display;
private ImageReader imageReader;
private Handler handler;
private HandlerThread thread;
private TextRecognizer recognizer;

private static final String CHANNEL = "wg8_capture";
private static final long SCAN_INTERVAL = 5000;
private static final int MAX_WIDTH = 720;

private long lastScanTime = 0;
private final AtomicBoolean processing = new AtomicBoolean(false);

@Override
public void onCreate() {
    super.onCreate();

    thread = new HandlerThread("WG8Scanner");
    thread.start();
    handler = new Handler(thread.getLooper());

    recognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    );

    createNotification();
}

private void createNotification() {

    NotificationManager manager =
        (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

    Notification.Builder builder;

    if (Build.VERSION.SDK_INT >= 26) {
        NotificationChannel channel = new NotificationChannel(
            CHANNEL,
            "WG8 Screen Analysis",
            NotificationManager.IMPORTANCE_LOW
        );
        manager.createNotificationChannel(channel);
        builder = new Notification.Builder(this, CHANNEL);
    } else {
        builder = new Notification.Builder(this);
    }

    Notification notification = builder
        .setContentTitle("WG8 Analyzer")
        .setContentText("Screen analysis is running")
        .setSmallIcon(android.R.drawable.ic_menu_view)
        .build();

    if (Build.VERSION.SDK_INT >= 34) {
        startForeground(
            10,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        );
    } else {
        startForeground(10, notification);
    }
}

@Override
public int onStartCommand(Intent intent, int flags, int startId) {

    if (intent == null) {
        stopSelf();
        return START_NOT_STICKY;
    }

    if (projection != null) {
        return START_NOT_STICKY;
    }

    int resultCode = intent.getIntExtra("resultCode", 0);

    Intent data;

    if (Build.VERSION.SDK_INT >= 33) {
        data = intent.getParcelableExtra("data", Intent.class);
    } else {
        data = intent.getParcelableExtra("data");
    }

    if (data == null) {
        stopSelf();
        return START_NOT_STICKY;
    }

    MediaProjectionManager manager =
        (MediaProjectionManager) getSystemService(
            Context.MEDIA_PROJECTION_SERVICE
        );

    projection = manager.getMediaProjection(resultCode, data);

    if (projection == null) {
        stopSelf();
        return START_NOT_STICKY;
    }

    startScanning();

    return START_NOT_STICKY;
}

private void startScanning() {

    android.util.DisplayMetrics metrics =
        getResources().getDisplayMetrics();

    int width = metrics.widthPixels;
    int height = metrics.heightPixels;
    int density = metrics.densityDpi;

    imageReader = ImageReader.newInstance(
        width,
        height,
        PixelFormat.RGBA_8888,
        2
    );

    display = projection.createVirtualDisplay(
        "WG8Screen",
        width,
        height,
        density,
        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
        imageReader.getSurface(),
        null,
        handler
    );

    imageReader.setOnImageAvailableListener(reader -> {

        Image image = reader.acquireLatestImage();

        if (image == null) return;

        long now = System.currentTimeMillis();

        if (processing.get() ||
            now - lastScanTime < SCAN_INTERVAL) {
            image.close();
            return;
        }

        processing.set(true);
        lastScanTime = now;

        Bitmap bitmap = null;
        Bitmap cropped = null;
        Bitmap scaled = null;

        try {

            Image.Plane plane = image.getPlanes()[0];

            ByteBuffer buffer = plane.getBuffer();
            int pixelStride = plane.getPixelStride();
            int rowStride = plane.getRowStride();

            int rowPadding =
                rowStride - pixelStride * width;

            bitmap = Bitmap.createBitmap(
                width + rowPadding / pixelStride,
                height,
                Bitmap.Config.ARGB_8888
            );

            bitmap.copyPixelsFromBuffer(buffer);

            cropped = Bitmap.createBitmap(
                bitmap, 0, 0, width, height
            );

            float ratio = Math.min(
                1.0f,
                (float) MAX_WIDTH / width
            );

            int newWidth = Math.max(1, (int)(width * ratio));
            int newHeight = Math.max(1, (int)(height * ratio));

            scaled = Bitmap.createScaledBitmap(
                cropped,
                newWidth,
                newHeight,
                true
            );

            InputImage input = InputImage.fromBitmap(scaled, 0);

            Bitmap finalScaled = scaled;

            recognizer.process(input)
                .addOnSuccessListener(result -> {

                    String detectedText = result.getText();

                    getSharedPreferences("WG8", MODE_PRIVATE)
                        .edit()
                        .putString("screen_text", detectedText)
                        .apply();

                })
                .addOnCompleteListener(task -> {

                    if (!finalScaled.isRecycled()) {
                        finalScaled.recycle();
                    }

                    processing.set(false);
                });

            scaled = null;

        } catch (Exception e) {

            e.printStackTrace();
            processing.set(false);

        } finally {

            image.close();

            if (scaled != null && !scaled.isRecycled()) {
                scaled.recycle();
            }

            if (cropped != null && !cropped.isRecycled()) {
                cropped.recycle();
            }

            if (bitmap != null && !bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }

    }, handler);
}

@Override
public void onDestroy() {

    if (display != null) {
        display.release();
        display = null;
    }

    if (imageReader != null) {
        imageReader.setOnImageAvailableListener(null, null);
        imageReader.close();
        imageReader = null;
    }

    if (projection != null) {
        projection.stop();
        projection = null;
    }

    if (recognizer != null) {
        recognizer.close();
        recognizer = null;
    }

    if (thread != null) {
        thread.quitSafely();
        thread = null;
    }

    super.onDestroy();
}

@Override
public IBinder onBind(Intent intent) {
    return null;
}

}
