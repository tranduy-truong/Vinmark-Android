package com.project.muse_android.order;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

final class VinmarkQrImage {
    private VinmarkQrImage() {}

    static Bitmap encode(String data) throws WriterException {
        if (data == null || data.isEmpty() || data.length() > 1024) {
            throw new WriterException("Invalid QR payload length");
        }
        BitMatrix matrix = new QRCodeWriter().encode(data, BarcodeFormat.QR_CODE, 768, 768);
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);
    }

    static void save(Context context, Bitmap image, String orderId) throws IOException {
        String name = "Vinmark-QR-" + orderId + "-" + System.currentTimeMillis() + ".png";
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            saveLegacy(context, image, name);
            return;
        }

        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Vinmark");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new IOException("Could not create QR image");

        boolean published = false;
        try {
            try (OutputStream output = resolver.openOutputStream(uri)) {
                write(image, output);
            }
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            published = resolver.update(uri, values, null, null) == 1;
            if (!published) throw new IOException("Could not publish QR image");
        } finally {
            if (!published) resolver.delete(uri, null, null);
        }
    }

    private static void saveLegacy(Context context, Bitmap image, String name) throws IOException {
        File folder = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Vinmark");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Could not create image directory");
        File file = new File(folder, name);
        try (OutputStream output = new FileOutputStream(file)) {
            write(image, output);
        } catch (IOException error) {
            file.delete();
            throw error;
        }
        MediaScannerConnection.scanFile(context, new String[]{file.getAbsolutePath()}, new String[]{"image/png"}, null);
    }

    private static void write(Bitmap image, OutputStream output) throws IOException {
        if (output == null || !image.compress(Bitmap.CompressFormat.PNG, 100, output)) {
            throw new IOException("Could not write QR image");
        }
    }
}
