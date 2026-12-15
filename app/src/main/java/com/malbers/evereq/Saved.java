package com.malbers.evereq;

import java.util.Locale;

/**
 * The audiogram entry kept between visits, in the app's own storage on the player (never uploaded, never in a
 * backup the app makes). Plain text: thresholds as "10,15,,30,50,70" (empty = not tested).
 */
public final class Saved {
    private Saved() {}

    public static String encode(Double[] ear) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ear.length; i++) {
            if (i > 0) b.append(',');
            if (ear[i] != null) b.append(String.format(Locale.US, "%.0f", ear[i]));
        }
        return b.toString();
    }

    /**
     * Nine thresholds (Audiogram.FREQS); anything unreadable or out of range comes back as "not tested". An entry
     * saved by 1.0.1-beta.1-1 has six (250, 500, 1k, 2k, 4k, 8k): those land on their own octave points, and 1.5k,
     * 3k and 6k start empty.
     */
    public static Double[] decode(String s) {
        Double[] out = new Double[Audiogram.FREQS.length];
        if (s == null) return out;
        String[] parts = s.split(",", -1);
        if (parts.length == Audiogram.OCTAVE.length) {
            String[] nine = new String[Audiogram.FREQS.length];
            java.util.Arrays.fill(nine, "");
            for (int k = 0; k < Audiogram.OCTAVE.length; k++)
                for (int i = 0; i < Audiogram.FREQS.length; i++) if (Audiogram.FREQS[i] == Audiogram.OCTAVE[k]) nine[i] = parts[k];
            parts = nine;
        }
        for (int i = 0; i < out.length && i < parts.length; i++) {
            try {
                double v = Double.parseDouble(parts[i].trim());
                if (Audiogram.validThreshold(v)) out[i] = v;
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    public static boolean any(Double[] ear) {
        for (Double v : ear) if (v != null) return true;
        return false;
    }
}
