package com.jayflyhigh.marquee.home;

import java.util.List;

/** Geometry is in paper coordinates. Only the visible admissions need drawing. */
final class PrintStrip {
    final List<ReceiptFormat.TicketLine> lines;
    final int count;
    final String prefix;

    PrintStrip(String id, int[] tickets) {
        lines = ReceiptFormat.tickets(tickets);
        count = ReceiptFormat.total(tickets);
        prefix = java.util.UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.US);
    }

    String type(int index) {
        for (ReceiptFormat.TicketLine line : lines) {
            if (index < line.quantity) return line.type;
            index -= line.quantity;
        }
        throw new IndexOutOfBoundsException();
    }

    String number(int index) { return prefix + "-" + (index + 1); }

    // Eight roller cycles with a short dwell at each boundary.
    static float advance(float t) {
        float cycles = Math.min(1, Math.max(0, t)) * 8;
        int whole = (int) cycles;
        float u = Math.min(1, (cycles - whole) / .94f);
        return (whole + u - .52f * (float)Math.sin(2 * Math.PI * u) / (2 * (float)Math.PI)) / 8;
    }

    // Keep the mechanical cadence on a single ticket. For longer strips
    // ease into a steady feed so the roller pauses do not magnify into jumps.
    float feedProgress(float t) {
        if(count<=1)return advance(t);
        float u=Math.min(1,Math.max(0,t));
        float ramp=.15f;
        if(u<ramp)return u*u/(2*ramp*(1-ramp));
        if(u>1-ramp)return 1-(1-u)*(1-u)/(2*ramp*(1-ramp));
        return (u-ramp/2)/(1-ramp);
    }

    // Translate the stock UP by the unprinted length. The leading edge
    // starts at the slot and advances down while the top remains clipped.
    float offset(float feed, float height, float scroll) {
        return scroll + (1-feed) * height * count;
    }

    static float resistance(float distance, float threshold) {
        return threshold * distance / (threshold + .35f * distance);
    }

    static float rebound(float fraction) {
        double x = fraction * 8;
        return (float)((1 + x) * Math.exp(-x)) * (1 - fraction);
    }

    static int first(float offset, float height) { return Math.max(0, (int)(offset / height)); }
    int end(float offset, float height, float viewport) {
        return Math.max(0, Math.min(count, (int)Math.ceil((offset + viewport) / height)));
    }
}
