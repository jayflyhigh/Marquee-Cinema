package com.jayflyhigh.marquee.home;

/** A bounded, high-density, framed export independent of the phone screen size. */
final class ReceiptExportLayout {
    static final int MAX_PIXELS = 7_000_000;
    static final int MAX_HEIGHT = 8192;
    static final int MAX_PAPER_WIDTH = 1800;
    final int width, height, margin, paperWidth, paperHeight;
    final float scale;

    private ReceiptExportLayout(int w, int h, int margin, float scale) {
        this.paperWidth = w;
        this.paperHeight = h;
        this.margin = margin;
        this.width = w + 2 * margin;
        this.height = h + 2 * margin;
        this.scale = scale;
    }

    static ReceiptExportLayout forPaper(int w, int h) {
        if (w <= 0 || h <= 0) return null;
        // Add proportional breathing room on all four sides, then size for email.
        double framedW = w * 1.08;
        double framedH = h + w * .08;
        double factor = Math.min(2.5, Math.min(MAX_PAPER_WIDTH / (double) w,
                Math.min(MAX_HEIGHT / framedH, Math.sqrt(MAX_PIXELS / (framedW * framedH)))));
        int pw = Math.max(1, (int) Math.floor(w * factor));
        int ph = Math.max(1, (int) Math.floor(h * factor));
        int margin = Math.max(1, (int) Math.floor(w * factor * .04));
        if (pw < Math.min(w, 320)) return null; // Prefer text to an unreadably narrow image.
        ReceiptExportLayout layout = new ReceiptExportLayout(pw, ph, margin, (float) factor);
        if ((long) layout.width * layout.height > MAX_PIXELS || layout.height > MAX_HEIGHT) return null;
        return layout;
    }
}
