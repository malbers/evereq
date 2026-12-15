package com.malbers.evereq;

/**
 * The shape of an EQ row: the summed response of its Peak bands, using the standard peaking-EQ biquad (RBJ Audio EQ
 * Cookbook) at 48 kHz. Drawn on S1 and S3 as a picture of the curve; the player's own filters may differ in detail,
 * so it is labelled a shape, never a measurement. EQ GAIN is shown separately, not added here.
 */
public final class Curve {
    private Curve() {}

    static final double FS = 48000;

    /** dB at frequency f for one Peak band (gain dB, centre fc, Q). */
    public static double peak(double f, double fc, double gain, double q) {
        if (Math.abs(gain) < 1e-9 || fc <= 0 || fc >= FS / 2 || q <= 0) return 0;
        double a = Math.pow(10, gain / 40.0);
        double w0 = 2 * Math.PI * fc / FS, alpha = Math.sin(w0) / (2 * q), cw = Math.cos(w0);
        double b0 = 1 + alpha * a, b1 = -2 * cw, b2 = 1 - alpha * a;
        double a0 = 1 + alpha / a, a1 = -2 * cw, a2 = 1 - alpha / a;
        double w = 2 * Math.PI * f / FS;
        double c1 = Math.cos(w), s1 = Math.sin(w), c2 = Math.cos(2 * w), s2 = Math.sin(2 * w);
        double nr = b0 + b1 * c1 + b2 * c2, ni = -(b1 * s1 + b2 * s2);
        double dr = a0 + a1 * c1 + a2 * c2, di = -(a1 * s1 + a2 * s2);
        return 10 * Math.log10((nr * nr + ni * ni) / (dr * dr + di * di));
    }

    /** Sum of the row's bands at f (bypassed bands and non-Peak types left out). */
    public static double row(double f, Audiogram.Band[] bands) {
        double db = 0;
        for (Audiogram.Band b : bands) db += peak(f, b.fc, b.gain, b.q);
        return db;
    }

    public static double row(double f, EqConfigs.PBand[] bands) {
        double db = 0;
        for (EqConfigs.PBand b : bands) if (!b.bypass && b.type == EqConfigs.PEAK) db += peak(f, b.fc, b.gain, b.q);
        return db;
    }

    /** n points, log-spaced from 20 Hz to 20 kHz. */
    public static double[] freqs(int n) {
        double[] f = new double[n];
        for (int i = 0; i < n; i++) f[i] = 20 * Math.pow(1000, i / (double) (n - 1));
        return f;
    }
}
