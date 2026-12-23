package com.jayflyhigh.marquee.home;
public final class ReceiptExportLayoutTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        ReceiptExportLayout ordinary = ReceiptExportLayout.forContent(800);
        check(ordinary != null && ordinary.width == 1440 && ordinary.scale == 3, "Fixed high-resolution document");
        check(ReceiptExportLayout.END_MARGIN * ordinary.scale >= 250
                && ReceiptExportLayout.SIDE_MARGIN * ordinary.scale >= 100,
                "Generous top, bottom and side padding in document pixels");
        check(ordinary.height == (800 + 2 * ReceiptExportLayout.END_MARGIN) * 3,
                "Entire paper and both safe margins are included");
        ReceiptExportLayout longPaper = ReceiptExportLayout.forContent(2800);
        check(longPaper != null && (long) longPaper.width * longPaper.height <= ReceiptExportLayout.MAX_PIXELS
                && longPaper.height <= ReceiptExportLayout.MAX_HEIGHT, "Long receipt uses bounded memory");
        check(ReceiptExportLayout.forContent(0) == null &&
                ReceiptExportLayout.forContent(Integer.MAX_VALUE) == null, "Invalid/unreadably long receipt falls back to text");
        System.out.println("ReceiptExportLayoutTest passed");
    }
}
