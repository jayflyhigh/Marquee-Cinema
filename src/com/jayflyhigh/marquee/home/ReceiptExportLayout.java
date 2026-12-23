package com.jayflyhigh.marquee.home;

/** A fixed document canvas, never measured from a device's screen or UI. */
final class ReceiptExportLayout {
    static final int CANVAS_WIDTH = 480;
    static final int SIDE_MARGIN = 36;
    static final int END_MARGIN = 88;
    static final int PAPER_WIDTH = CANVAS_WIDTH - 2 * SIDE_MARGIN;
    static final int MAX_PIXELS = 7_000_000;
    static final int MAX_HEIGHT = 8192;
    static final int MAX_WIDTH = 1440;
    final int width, height;
    final float scale;

    private ReceiptExportLayout(int width, int height, float scale) {
        this.width = width;
        this.height = height;
        this.scale = scale;
    }

    static ReceiptExportLayout forContent(int paperHeight) {
        if (paperHeight <= 0) return null;
        double totalHeight = (double) paperHeight + 2 * END_MARGIN;
        double factor = Math.min(MAX_WIDTH / (double) CANVAS_WIDTH,
                Math.min(MAX_HEIGHT / totalHeight,
                        Math.sqrt(MAX_PIXELS / (CANVAS_WIDTH * totalHeight))));
        if (factor < 2) return null; // Do not silently make extreme documents illegible.
        int width = (int) Math.floor(CANVAS_WIDTH * factor);
        int height = (int) Math.floor(totalHeight * factor);
        return new ReceiptExportLayout(width, height, (float) factor);
    }
}
