package com.jayflyhigh.marquee.home;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.View;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;

/** Capture the full receipt paper, not the screen; write the PNG on a worker. */
final class ReceiptSharing {
    private static final int MAX_PIXELS = 5_000_000;
    private static final long MAX_AGE = 48L * 60 * 60 * 1000;

    static void share(Activity activity, View paper, String title, String text, Executor worker,
                      BooleanSupplier current, Runnable finished) {
        Bitmap bitmap;
        try {
            int w = paper.getWidth(), h = paper.getHeight();
            if (w <= 0 || h <= 0 || !paper.isAttachedToWindow()) {
                launch(activity, title, text, null, current, finished);
                return;
            }
            double factor = Math.min(1d, Math.min(1536d / w, Math.min(8192d / h,
                    Math.sqrt(MAX_PIXELS / ((double) w * h)))));
            int width = Math.max(1, (int) Math.floor(w * factor));
            int height = Math.max(1, (int) Math.floor(h * factor));
            // Don't send an unreadably narrow picture of an unusually long receipt.
            if (width < Math.min(w, 320)) {
                launch(activity, title, text, null, current, finished);
                return;
            }
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(bitmap);
                canvas.drawColor(0xff101216);
                canvas.scale((float) factor, (float) factor);
                paper.draw(canvas);
            } catch (RuntimeException | OutOfMemoryError failed) {
                bitmap.recycle();
                throw failed;
            }
        } catch (RuntimeException | OutOfMemoryError failed) {
            launch(activity, title, text, null, current, finished);
            return;
        }

        Context app = activity.getApplicationContext();
        try {
            worker.execute(() -> {
                Uri uri = null;
                try { uri = write(app, bitmap); }
                catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
                finally { bitmap.recycle(); }
                final Uri result = uri;
                activity.runOnUiThread(() -> launch(activity, title, text, result, current, finished));
            });
        } catch (RejectedExecutionException stopped) {
            bitmap.recycle();
            launch(activity, title, text, null, current, finished);
        }
    }

    private static Uri write(Context context, Bitmap bitmap) throws IOException {
        File dir = ReceiptShareProvider.directory(context);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create receipt cache");
        File[] prior = dir.listFiles();
        long cutoff = System.currentTimeMillis() - MAX_AGE;
        if (prior != null) for (File file : prior)
            if (file.isFile() && file.lastModified() < cutoff) file.delete();

        File target = new File(dir, UUID.randomUUID() + ".png");
        File temp = File.createTempFile("receipt-", ".tmp", dir);
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                    throw new IOException("Receipt export failed");
            }
            if (!temp.renameTo(target)) throw new IOException("Receipt export failed");
            return ReceiptShareProvider.uri(context, target);
        } finally { temp.delete(); }
    }

    private static void launch(Activity activity, String title, String text, Uri image,
                               BooleanSupplier current, Runnable finished) {
        try {
            if (activity.isFinishing() || activity.isDestroyed() || !current.getAsBoolean()) return;
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(image == null ? "text/plain" : "image/png");
            send.putExtra(Intent.EXTRA_SUBJECT, title + " — Marquee Cinema receipt");
            send.putExtra(Intent.EXTRA_TEXT, text);
            if (image != null) {
                send.putExtra(Intent.EXTRA_STREAM, image);
                send.setClipData(ClipData.newUri(activity.getContentResolver(), "Cinema receipt", image));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                Toast.makeText(activity, "Sharing receipt details as text", Toast.LENGTH_SHORT).show();
            }
            Intent chooser = Intent.createChooser(send, "Share receipt");
            if (image != null) chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(chooser);
        } catch (RuntimeException unavailable) {
            Toast.makeText(activity, "No sharing app available", Toast.LENGTH_SHORT).show();
        } finally { finished.run(); }
    }
}
