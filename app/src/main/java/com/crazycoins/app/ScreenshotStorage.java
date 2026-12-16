package com.crazycoins.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.google.firebase.auth.FirebaseUser;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class ScreenshotStorage {

    private static final String SUPABASE_URL =
        "https://xvuhrxlqaoavwihfrehl.supabase.co";

    private static final String SUPABASE_KEY =
        "sb_publishable_W19C2qrVqTujj2x4p_u-Zw_5Z1Rm1-6";

    public interface UploadCallback {
        void onSuccess(String path);
        void onError(String error);
    }

    public interface DownloadCallback {
        void onSuccess(byte[] image);
        void onError(String error);
    }

    private static byte[] compress(Activity activity, Uri uri)
            throws Exception {

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;

        InputStream first =
            activity.getContentResolver().openInputStream(uri);

        BitmapFactory.decodeStream(first, null, bounds);
        first.close();

        int width = bounds.outWidth;
        int height = bounds.outHeight;

        if (width <= 0 || height <= 0) {
            throw new Exception("Invalid image");
        }

        int sample = 1;
        while (Math.max(width / sample, height / sample) > 1280) {
            sample *= 2;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;

        InputStream second =
            activity.getContentResolver().openInputStream(uri);

        Bitmap bitmap =
            BitmapFactory.decodeStream(second, null, options);
        second.close();

        if (bitmap == null) {
            throw new Exception("Unable to read screenshot");
        }

        int max = Math.max(bitmap.getWidth(), bitmap.getHeight());

        if (max > 1280) {
            float scale = 1280f / max;

            Bitmap resized = Bitmap.createScaledBitmap(
                bitmap,
                Math.round(bitmap.getWidth() * scale),
                Math.round(bitmap.getHeight() * scale),
                true
            );

            if (resized != bitmap) bitmap.recycle();
            bitmap = resized;
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, output);
        bitmap.recycle();

        return output.toByteArray();
    }

    public static void upload(
            Activity activity,
            FirebaseUser user,
            Uri uri,
            UploadCallback callback) {

        user.getIdToken(true)
            .addOnSuccessListener(result -> {
                String token = result.getToken();

                new Thread(() -> {
                    HttpURLConnection connection = null;

                    try {
                        byte[] image = compress(activity, uri);

                        String path = user.getUid() + "/"
                            + "task_" + System.currentTimeMillis() + ".jpg";

                        URL url = new URL(
                            SUPABASE_URL
                            + "/storage/v1/object/submissions/"
                            + path
                        );

                        connection =
                            (HttpURLConnection) url.openConnection();

                        connection.setRequestMethod("POST");
                        connection.setDoOutput(true);
                        connection.setConnectTimeout(20000);
                        connection.setReadTimeout(30000);

                        connection.setRequestProperty(
                            "apikey", SUPABASE_KEY);
                        connection.setRequestProperty(
                            "Authorization", "Bearer " + token);
                        connection.setRequestProperty(
                            "Content-Type", "image/jpeg");
                        connection.setRequestProperty(
                            "x-upsert", "false");

                        connection.setFixedLengthStreamingMode(image.length);

                        OutputStream out = connection.getOutputStream();
                        out.write(image);
                        out.close();

                        int code = connection.getResponseCode();

                        if (code == 200 || code == 201) {
                            activity.runOnUiThread(
                                () -> callback.onSuccess(path));
                        } else {
                            InputStream errorStream =
                                connection.getErrorStream();

                            String error = "Upload failed: HTTP " + code;

                            if (errorStream != null) {
                                ByteArrayOutputStream buffer =
                                    new ByteArrayOutputStream();

                                byte[] data = new byte[1024];
                                int count;

                                while ((count = errorStream.read(data)) != -1) {
                                    buffer.write(data, 0, count);
                                }

                                error += " " + buffer.toString("UTF-8");
                                errorStream.close();
                            }

                            final String message = error;

                            activity.runOnUiThread(
                                () -> callback.onError(message));
                        }

                    } catch (Exception e) {
                        activity.runOnUiThread(
                            () -> callback.onError(e.getMessage()));
                    } finally {
                        if (connection != null) connection.disconnect();
                    }
                }).start();
            })
            .addOnFailureListener(e ->
                callback.onError("Firebase token error: " + e.getMessage()));
    }

    public static void download(
            Activity activity,
            FirebaseUser user,
            String path,
            DownloadCallback callback) {

        user.getIdToken(true)
            .addOnSuccessListener(result -> {
                String token = result.getToken();

                new Thread(() -> {
                    HttpURLConnection connection = null;

                    try {
                        URL url = new URL(
                            SUPABASE_URL
                            + "/storage/v1/object/authenticated/submissions/"
                            + path
                        );

                        connection =
                            (HttpURLConnection) url.openConnection();

                        connection.setRequestMethod("GET");
                        connection.setConnectTimeout(20000);
                        connection.setReadTimeout(30000);

                        connection.setRequestProperty(
                            "apikey", SUPABASE_KEY);
                        connection.setRequestProperty(
                            "Authorization", "Bearer " + token);

                        int code = connection.getResponseCode();

                        if (code != 200) {
                            InputStream err = connection.getErrorStream();
                            ByteArrayOutputStream errorBuffer =
                                new ByteArrayOutputStream();

                            if (err != null) {
                                byte[] errorData = new byte[2048];
                                int errorCount;
                                while ((errorCount = err.read(errorData)) != -1) {
                                    errorBuffer.write(errorData, 0, errorCount);
                                }
                                err.close();
                            }

                            String details = errorBuffer.toString("UTF-8");
                            throw new Exception(
                                "HTTP " + code + ": " + details);
                        }

                        InputStream in = connection.getInputStream();
                        ByteArrayOutputStream buffer =
                            new ByteArrayOutputStream();

                        byte[] data = new byte[4096];
                        int count;

                        while ((count = in.read(data)) != -1) {
                            buffer.write(data, 0, count);
                        }

                        in.close();

                        byte[] image = buffer.toByteArray();

                        activity.runOnUiThread(
                            () -> callback.onSuccess(image));

                    } catch (Exception e) {
                        activity.runOnUiThread(
                            () -> callback.onError(e.getMessage()));
                    } finally {
                        if (connection != null) connection.disconnect();
                    }
                }).start();
            })
            .addOnFailureListener(e ->
                callback.onError(e.getMessage()));
    }
}
