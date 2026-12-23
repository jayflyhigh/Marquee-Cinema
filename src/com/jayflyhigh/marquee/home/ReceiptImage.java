package com.jayflyhigh.marquee.home;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone, print-like receipt artwork. No View, Window, Activity, display
 * metrics, scroll offsets, or display cutout participate in this renderer.
 * Layout is measured and painted in fixed document units on a background worker.
 */
final class ReceiptImage {
    static final int FRAME = 0xff101216;
    static final int PAPER = 0xfff8f0e2;
    private static final int INK = 0xff252129, MUTED = 0xff685b54,
            WINE = 0xffa82843, RULE = 0xffc7b7a3;
    private static final int LEFT = 24, RIGHT = ReceiptExportLayout.PAPER_WIDTH - 24;
    private static final int WIDTH = RIGHT - LEFT;
    private static final int MAX_TEXT_LENGTH = 30_000;

    /** Snapshot values when Share is pressed, not while metadata is changing. */
    static final class Data {
        final String title, date, location, poster, meta, genre, release, description, alarm;
        final int minute;
        final int[] tickets;

        Data(Movie m, String reminder) {
            title = ReceiptFormat.value(m.title);
            date = m.date;
            minute = m.minute;
            location = LocationChoices.label(m.location);
            poster = m.poster;
            meta = ReceiptFormat.compactMovieInfo(m.rating, m.duration);
            genre = m.genre == null ? "" : m.genre.trim();
            release = MovieFormat.release(m.release);
            description = MovieDetails.hasDescription(m.description) ? m.description.trim() : "";
            alarm = reminder;
            tickets = m.tickets == null ? new int[0] : m.tickets.clone();
        }
    }

    private interface Element { void draw(Canvas canvas); }
    private final List<Element> elements = new ArrayList<>();
    private float y = 24;

    static Bitmap render(Data data) {
        // Bound layout input too; extreme saved text gets the existing text fallback.
        if (tooLong(data.title) || tooLong(data.location) || tooLong(data.description)
                || tooLong(data.genre) || tooLong(data.meta) || tooLong(data.release)
                || tooLong(data.alarm)) return null;
        ReceiptImage document = new ReceiptImage();
        Bitmap poster = decodePoster(data.poster);
        try {
            document.compose(data, poster);
            int paperHeight = (int) Math.ceil(document.y + 16);
            ReceiptExportLayout dimensions = ReceiptExportLayout.forContent(paperHeight);
            if (dimensions == null) return null;
            Bitmap image = Bitmap.createBitmap(dimensions.width, dimensions.height, Bitmap.Config.ARGB_8888);
            try {
                image.setDensity(Bitmap.DENSITY_NONE);
                Canvas canvas = new Canvas(image);
                canvas.drawColor(FRAME);
                canvas.scale(dimensions.scale, dimensions.scale);
                canvas.translate(ReceiptExportLayout.SIDE_MARGIN, ReceiptExportLayout.END_MARGIN);
                Paint paint = paint(PAPER);
                canvas.drawRoundRect(0, 0, ReceiptExportLayout.PAPER_WIDTH, paperHeight, 12, 12, paint);
                for (Element element : document.elements) element.draw(canvas);
                // Perforated ticket edge. The background remains opaque under every notch.
                paint.setColor(FRAME);
                for (float x = 9; x < ReceiptExportLayout.PAPER_WIDTH; x += 14)
                    canvas.drawCircle(x, paperHeight, 4, paint);
                return image;
            } catch (RuntimeException | OutOfMemoryError error) {
                image.recycle();
                throw error;
            }
        } finally {
            if (poster != null) poster.recycle();
        }
    }

    private static boolean tooLong(String value) {
        return value != null && value.length() > MAX_TEXT_LENGTH;
    }

    private void compose(Data d, Bitmap poster) {
        centered("MARQUEE CINEMA", 18, WINE, true);
        y += 3;
        centered("SCREENING RECEIPT", 11, MUTED, true);
        y += 18;
        line(d.title, 29, INK, true);
        if (!d.meta.isEmpty()) { y += 6; line(d.meta, 13, MUTED, true); }
        if (!d.genre.isEmpty()) { y += 4; line("Genre: " + d.genre, 13, MUTED, false); }
        if (!d.release.isEmpty()) { y += 4; line("Released " + d.release, 13, MUTED, false); }
        divider();

        final float artTop = y;
        final int artWidth = 128, artHeight = 192;
        int detailsX = LEFT;
        if (poster != null) {
            RectF box = new RectF(LEFT, artTop, LEFT + artWidth, artTop + artHeight);
            elements.add(c -> drawPoster(c, poster, box));
            detailsX = LEFT + artWidth + 18;
        }
        int detailsWidth = RIGHT - detailsX;
        y += block("SHOWTIME", detailsX, y, detailsWidth, 11, WINE, true, Layout.Alignment.ALIGN_NORMAL) + 6;
        y += block(ReceiptFormat.date(d.date), detailsX, y, detailsWidth, 16, INK, true, Layout.Alignment.ALIGN_NORMAL) + 6;
        y += block(ReceiptFormat.time(d.minute), detailsX, y, detailsWidth, 29, INK, true, Layout.Alignment.ALIGN_NORMAL) + 13;
        y += block("LOCATION", detailsX, y, detailsWidth, 11, WINE, true, Layout.Alignment.ALIGN_NORMAL) + 5;
        y += block(d.location, detailsX, y, detailsWidth, 17, INK, true, Layout.Alignment.ALIGN_NORMAL);
        if (poster != null) y = Math.max(y, artTop + artHeight);
        divider();

        line("TICKETS", 12, WINE, true);
        y += 9;
        List<ReceiptFormat.TicketLine> tickets = ReceiptFormat.tickets(d.tickets);
        if (tickets.isEmpty()) line("No tickets saved", 15, MUTED, false);
        for (ReceiptFormat.TicketLine ticket : tickets) {
            pair(ticket.label(), "FREE", 15, INK, true);
            y += 5;
        }
        divider();
        line("TOTAL", 11, MUTED, true);
        y += 4;
        pair(ReceiptFormat.ticketCount(d.tickets), "FREE", 23, WINE, true);
        if (d.alarm != null && !d.alarm.isEmpty()) {
            divider();
            line("SHOWTIME ALARM", 11, WINE, true);
            y += 5;
            line(d.alarm, 14, INK, false);
        }
        if (!d.description.isEmpty()) {
            divider();
            line("ABOUT THE MOVIE", 11, WINE, true);
            y += 7;
            line(d.description, 15, INK, false);
        }
        y += 10;
    }

    private void pair(String left, String right, int size, int rightColor, boolean bold) {
        int rightWidth = 76;
        int a = block(left, LEFT, y, WIDTH - rightWidth - 12, size, INK, bold, Layout.Alignment.ALIGN_NORMAL);
        int b = block(right, RIGHT - rightWidth, y, rightWidth, size, rightColor, bold, Layout.Alignment.ALIGN_OPPOSITE);
        y += Math.max(a, b);
    }

    private void centered(String text, int size, int color, boolean bold) {
        y += block(text, LEFT, y, WIDTH, size, color, bold, Layout.Alignment.ALIGN_CENTER);
    }

    private void line(String text, int size, int color, boolean bold) {
        y += block(text, LEFT, y, WIDTH, size, color, bold, Layout.Alignment.ALIGN_NORMAL);
    }

    private int block(String text, int x, float top, int width, int size, int color,
                      boolean bold, Layout.Alignment alignment) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(bold ? Typeface.create("sans-serif", Typeface.BOLD) : Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setColor(color);
        paint.setTextSize(size);
        StaticLayout layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(alignment).setIncludePad(true).setLineSpacing(2, 1).build();
        elements.add(canvas -> {
            canvas.save();
            canvas.translate(x, top);
            layout.draw(canvas);
            canvas.restore();
        });
        return layout.getHeight();
    }

    private void divider() {
        y += 14;
        final float top = y;
        elements.add(canvas -> {
            Paint paint = paint(RULE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            paint.setPathEffect(new DashPathEffect(new float[]{4, 4}, 0));
            canvas.drawLine(LEFT, top, RIGHT, top, paint);
        });
        y += 15;
    }

    private static Paint paint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(color);
        return p;
    }

    private static Bitmap decodePoster(String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (sample < (1 << 20) && (bounds.outWidth / (double) sample > 1200
                    || bounds.outHeight / (double) sample > 1800)) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, options);
        } catch (RuntimeException | OutOfMemoryError ignored) {
            return null; // Optional artwork never prevents sharing a screening.
        }
    }

    private static void drawPoster(Canvas canvas, Bitmap artwork, RectF box) {
        Paint paint = paint(INK);
        Path clip = new Path();
        clip.addRoundRect(box, 7, 7, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(box, paint);
        float scale = Math.min(box.width() / artwork.getWidth(), box.height() / artwork.getHeight());
        float w = artwork.getWidth() * scale, h = artwork.getHeight() * scale;
        RectF dest = new RectF(box.centerX() - w / 2, box.centerY() - h / 2,
                box.centerX() + w / 2, box.centerY() + h / 2);
        canvas.drawBitmap(artwork, null, dest, paint);
        canvas.restore();
    }
}
