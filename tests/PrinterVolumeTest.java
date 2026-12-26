package com.jayflyhigh.marquee.home;

public class PrinterVolumeTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError("Unexpected printer volume"); }

    public static void main(String[] args) {
        check(PrinterVolume.from(null) == PrinterVolume.MEDIUM);
        check(PrinterVolume.from("unknown") == PrinterVolume.MEDIUM);
        check(PrinterVolume.from("Low") == PrinterVolume.LOW);
        check(PrinterVolume.from("MEDIUM") == PrinterVolume.MEDIUM);
        check(PrinterVolume.from("high") == PrinterVolume.HIGH);
        check(PrinterVolume.MEDIUM.gain == .68f);
        check(0f < PrinterVolume.LOW.gain && PrinterVolume.LOW.gain < PrinterVolume.MEDIUM.gain);
        check(PrinterVolume.MEDIUM.gain < PrinterVolume.HIGH.gain && PrinterVolume.HIGH.gain <= 1f);
        System.out.println("8 printer volume checks passed.");
    }
}
