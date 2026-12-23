package com.jayflyhigh.marquee.home;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;

/** Render a crisp, generously framed receipt without any phone UI or screen cutout. */
final class ReceiptSharing {
    private static final long MAX_AGE = 48L * 60 * 60 * 1000;
    static void share(Activity activity, ReceiptImage.Data data,
                      String subject, String text, String html, Executor worker,
                      BooleanSupplier current, Runnable finished) {
        Context app = activity.getApplicationContext();
        try {
            worker.execute(() -> {
                Uri uri = null;
                Bitmap bitmap = null;
                try {
                    bitmap = ReceiptImage.render(data);
                    if (bitmap != null) uri = write(app, bitmap);
                } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
                finally { if (bitmap != null) bitmap.recycle(); }
                final Uri result = uri;
                activity.runOnUiThread(() -> launch(activity, subject, text, html, result, current, finished));
            });
        } catch (RejectedExecutionException stopped) {
            launch(activity, subject, text, html, null, current, finished);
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

    private static void launch(Activity activity, String subject, String text, String html, Uri image,
                               BooleanSupplier current, Runnable finished) {
        try {
            if (activity.isFinishing() || activity.isDestroyed() || !current.getAsBoolean()) return;
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(image == null ? "text/plain" : "image/png");
            send.putExtra(Intent.EXTRA_SUBJECT, subject);
            send.putExtra(Intent.EXTRA_TEXT, text);
            send.putExtra(Intent.EXTRA_HTML_TEXT, html);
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
