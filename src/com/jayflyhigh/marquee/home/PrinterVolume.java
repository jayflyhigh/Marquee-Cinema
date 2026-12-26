package com.jayflyhigh.marquee.home;

/** Per-effect gain, independent of the device's global sound level. */
enum PrinterVolume {
    LOW("Low", .32f),
    MEDIUM("Medium", .68f),
    HIGH("High", 1f);

    static final String KEY = "print.volume";
    final String label;
    final float gain;

    PrinterVolume(String label, float gain) {
        this.label = label;
        this.gain = gain;
    }

    static PrinterVolume from(String value) {
        if (value != null) {
            for (PrinterVolume level : values())
                if (level.name().equalsIgnoreCase(value)) return level;
        }
        return MEDIUM;
    }
}
