package com.jayflyhigh.marquee.home;
public final class ReceiptExportLayoutTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        ReceiptExportLayout ordinary = ReceiptExportLayout.forPaper(720, 1500);
        check(ordinary != null && ordinary.paperWidth > 720 && ordinary.paperWidth >= 1200, "High-resolution output");
        check(ordinary.width == ordinary.paperWidth + 2 * ordinary.margin &&
                ordinary.height == ordinary.paperHeight + 2 * ordinary.margin && ordinary.margin >= 40,
                "Intentional outer frame on all four sides");
        check(Math.abs(ordinary.paperHeight / (float) ordinary.paperWidth - 1500f / 720f) < .01,
                "Paper proportions preserved");
        ReceiptExportLayout longPaper = ReceiptExportLayout.forPaper(1080, 9000);
        check(longPaper != null && (long) longPaper.width * longPaper.height <= ReceiptExportLayout.MAX_PIXELS
                && longPaper.height <= ReceiptExportLayout.MAX_HEIGHT, "Long receipt uses bounded memory");
        check(ReceiptExportLayout.forPaper(0, 100) == null &&
                ReceiptExportLayout.forPaper(720, Integer.MAX_VALUE) == null, "Invalid/unreadably long receipt falls back to text");
        System.out.println("ReceiptExportLayoutTest passed");
    }
}
