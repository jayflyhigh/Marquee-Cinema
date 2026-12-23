package com.jayflyhigh.marquee.home;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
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
    private static final int FRAME_COLOR = 0xff101216;

    static void share(Activity activity, ViewGroup paper, View poster, String posterPath,
                      String subject, String text, String html, Executor worker,
                      BooleanSupplier current, Runnable finished) {
        Bitmap bitmap;
        RectF hiResPoster = null;
        float corner = 0;
        try {
            int w = paper.getWidth(), h = paper.getHeight();
            ReceiptExportLayout layout = ReceiptExportLayout.forPaper(w, h);
            if (layout == null || !paper.isAttachedToWindow()) {
                launch(activity, subject, text, html, null, current, finished);
                return;
            }
            bitmap = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888);
            try {
                Canvas canvas = new Canvas(bitmap);
                canvas.drawColor(FRAME_COLOR);
                canvas.save();
                canvas.translate(layout.margin, layout.margin);
                canvas.scale(layout.scale, layout.scale);
                paper.draw(canvas);
                canvas.restore();
                // Reuse the true layout bounds but draw from the stored poster (not the thumbnail).
                if (poster != null && poster.getWidth() > 0 && poster.getHeight() > 0
                        && posterPath != null && !posterPath.isEmpty()) {
                    Rect bounds = new Rect();
                    poster.getDrawingRect(bounds);
                    paper.offsetDescendantRectToMyCoords(poster, bounds);
                    hiResPoster = new RectF(layout.margin + bounds.left * layout.scale,
                            layout.margin + bounds.top * layout.scale,
                            layout.margin + bounds.right * layout.scale,
                            layout.margin + bounds.bottom * layout.scale);
                    corner = 7f * activity.getResources().getDisplayMetrics().density * layout.scale;
                }
            } catch (RuntimeException | OutOfMemoryError failed) {
                bitmap.recycle();
                throw failed;
            }
        } catch (RuntimeException | OutOfMemoryError failed) {
            launch(activity, subject, text, html, null, current, finished);
            return;
        }

        Context app = activity.getApplicationContext();
        final RectF posterBounds = hiResPoster;
        final float posterCorner = corner;
        try {
            worker.execute(() -> {
                Uri uri = null;
                try {
                    if (posterBounds != null) {
                        improvePoster(bitmap, posterPath, posterBounds, posterCorner);
                    }
                    uri = write(app, bitmap);
                } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
                finally { bitmap.recycle(); }
                final Uri result = uri;
                activity.runOnUiThread(() -> launch(activity, subject, text, html, result, current, finished));
            });
        } catch (RejectedExecutionException stopped) {
            bitmap.recycle();
            launch(activity, subject, text, html, null, current, finished);
        }
    }

    private static void improvePoster(Bitmap target, String path, RectF box, float radius) {
        Bitmap artwork = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return;
            double fit = Math.min(box.width() / bounds.outWidth, box.height() / bounds.outHeight);
            int sample = 1;
            // Decode only as much actual poster detail as this export can display.
            while (sample < 1 << 20 &&
                    (bounds.outWidth / (double) (sample * 2) >= bounds.outWidth * fit
                      && bounds.outHeight / (double) (sample * 2) >= bounds.outHeight * fit
                     || (bounds.outWidth / (double) sample) * (bounds.outHeight / (double) sample) > 4_000_000d))
                sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            artwork = BitmapFactory.decodeFile(path, options);
            if (artwork == null) return;
            Canvas canvas = new Canvas(target);
            Path clip = new Path();
            clip.addRoundRect(box, radius, radius, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            paint.setColor(0xff252a32);
            canvas.drawRect(box, paint);
            float scale = Math.min(box.width() / artwork.getWidth(), box.height() / artwork.getHeight());
            float w = artwork.getWidth() * scale, h = artwork.getHeight() * scale;
            RectF dest = new RectF(box.centerX() - w / 2, box.centerY() - h / 2,
                    box.centerX() + w / 2, box.centerY() + h / 2);
            canvas.drawBitmap(artwork, null, dest, paint);
            canvas.restore();
        } catch (RuntimeException | OutOfMemoryError ignored) {
            // The screen's original artwork or placeholder is already in the export.
        } finally { if (artwork != null) artwork.recycle(); }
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
