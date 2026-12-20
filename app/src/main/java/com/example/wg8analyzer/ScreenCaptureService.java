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

public class ScreenCaptureService extends Service {

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader imageReader;
    private Handler handler;
    private HandlerThread thread;
    private TextRecognizer recognizer;

    private static final String CHANNEL = "wg8_capture";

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

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL,
                "WG8 Screen Analysis",
                NotificationManager.IMPORTANCE_LOW
            );
            manager.createNotificationChannel(channel);
        }

        Notification notification =
            new Notification.Builder(this, CHANNEL)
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

            try {
                Image.Plane plane = image.getPlanes()[0];

                ByteBuffer buffer = plane.getBuffer();
                int pixelStride = plane.getPixelStride();
                int rowStride = plane.getRowStride();

                int rowPadding =
                    rowStride - pixelStride * width;

                Bitmap bitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                );

                bitmap.copyPixelsFromBuffer(buffer);

                Bitmap cropped = Bitmap.createBitmap(
                    bitmap, 0, 0, width, height
                );

                InputImage input = InputImage.fromBitmap(cropped, 0);

                recognizer.process(input)
                    .addOnSuccessListener(result -> {

                        String detectedText = result.getText();

                        getSharedPreferences("WG8", MODE_PRIVATE)
                            .edit()
                            .putString("screen_text", detectedText)
                            .apply();

                    })
                    .addOnCompleteListener(task -> {
                        cropped.recycle();
                        bitmap.recycle();
                    });

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                image.close();
            }

        }, handler);
    }

    @Override
    public void onDestroy() {

        if (display != null) display.release();

        if (imageReader != null) imageReader.close();

        if (projection != null) projection.stop();

        if (recognizer != null) recognizer.close();

        if (thread != null) thread.quitSafely();

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
