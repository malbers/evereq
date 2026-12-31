package com.malbers.evereq;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Audiogram -> Eversolo Parametric EQ. A line-for-line port of the reference Python version of this maths (method v2,
 * 2026-12-14); ParityTest proves the two give the same answers. Pure Java, so the tests run on the desktop.
 *
 * Method v2 (a cautious starting point, not a hearing-aid fitting), on the Eversolo's DEFAULT band frequencies so
 * only gain and Q are typed in (easy to enter by hand):
 *  - 9 audiogram points: 250, 500, 1k, 1.5k, 2k, 3k, 4k, 6k, 8k Hz. Target boost at a point = half the loss above
 *    20 dB HL ("half-gain") x strength, capped (+10 by default).
 *  - 10 bands at 31.5 .. 16k: 31.5 Hz and 16 kHz flat; 63 + 125 Hz the bass lift (Q 0.7, as tuned in v1);
 *    250, 500, 1k, 2k, 4k, 8k (Q 1.4) solved together (least squares) to fit all 9 targets, 1.5k/3k/6k through the
 *    overlap. No cuts (bands stay >= 0). Mean miss on 300 made-up audiograms: 0.9 dB (v1: 1.5).
 *  - Missing points: an octave point borrows the other ear; a half-octave point is filled between its neighbours.
 *  - EQ GAIN, both at or below 0: START (v1's rule) and CLIP-SAFE (minus the summed curve's highest point, minus 1).
 *    One shared EQ GAIN for both rows, so the balance doesn't shift.
 */
public final class Audiogram {
    private Audiogram() {}

    /** Audiogram points (Hz). Threshold arrays are indexed by this. */
    public static final int[] FREQS = {250, 500, 1000, 1500, 2000, 3000, 4000, 6000, 8000};
    static final int[] OCTAVE = {250, 500, 1000, 2000, 4000, 8000};
    /** Half-octave points and their neighbours. */
    static final int[][] HALF = {{1500, 1000, 2000}, {3000, 2000, 4000}, {6000, 4000, 8000}};
    /** The Eversolo's default Parametric bands. The audiogram never moves them; the tinnitus filter moves the first. */
    public static final double[] A6_BANDS = {31.5, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    static final int[] SOLVE_BANDS = {250, 500, 1000, 2000, 4000, 8000};
    public static final double Q_POINT = 1.4, Q_BASS = 0.7, Q_FLAT = 1.0;

    public static final double NORMAL = 20.0;
    public static final double LOW_EDGE = 500, START_MARGIN = 2.0, TREBLE_RELIEF = 4.0;
    public static final double HL_MIN = -10, HL_MAX = 120, HL_STEP = 5, HL_FIRST = 20;
    static final int SOLVE_ITERS = 300;
    static final double SOLVE_STEP = 0.7;
    /** The player's EQ GAIN range is -30..+12 dB (reported by the player, fw 1.6.40). EverEQ never goes above 0. */
    public static final double EQ_GAIN_MIN = -30, EQ_GAIN_MAX = 0;

    static final double[] GRID = new double[300];
    static { for (int i = 0; i < 300; i++) GRID[i] = 20.0 * Math.pow(1000.0, i / 299.0); }

    public static final class Band {
        /** target = what the audiogram asked for at this point (the bass setting on the bass band). */
        public final double fc, gain, q, target;

        Band(double fc, double gain, double q, double target) { this.fc = fc; this.gain = gain; this.q = q; this.target = target; }

        @Override public boolean equals(Object o) {
            return o instanceof Band && ((Band) o).fc == fc && ((Band) o).gain == gain && ((Band) o).q == q;
        }

        @Override public int hashCode() { return Double.hashCode(fc) * 31 + Double.hashCode(gain) * 7 + Double.hashCode(q); }
    }

    /** A point that wasn't tested and was filled in: from the other ear, or between its neighbours. */
    public static final class Note {
        public final String ear;   // "L", "R", or "" (averaged)
        public final boolean borrowed;
        public final int freq;

        Note(String ear, boolean borrowed, int freq) { this.ear = ear; this.borrowed = borrowed; this.freq = freq; }

        @Override public String toString() {
            return (ear.isEmpty() ? "" : ear + " ") + Check.hz(freq) + (borrowed ? " (other ear)" : " (between neighbours)");
        }
    }

    public static final class Result {
        /** 10 bands each: the bass band, then the 9 points. Average mode: left and right are the same row. */
        public final Band[] left, right;
        /** EQ GAIN for both rows, dB, at or below 0. */
        public final double start, clipSafe;
        public final List<Note> notes;
        public final boolean perEar;
        public final int strength;
        public final double bass, cap;
        /** 1.0.5: the tinnitus filter asked for (NONE = none), and whether there was an audiogram at all. */
        public final Tinnitus tinnitus;
        public final boolean tested;

        Result(Band[] left, Band[] right, double[] gains, List<Note> notes, boolean perEar, int strength, double bass, double cap) {
            this(left, right, gains, notes, perEar, strength, bass, cap, Tinnitus.NONE, true);
        }

        Result(Band[] left, Band[] right, double[] gains, List<Note> notes, boolean perEar, int strength, double bass, double cap,
               Tinnitus tinnitus, boolean tested) {
            this.tinnitus = tinnitus;
            this.tested = tested;
            this.left = left;
            this.right = right;
            this.start = gains[0];
            this.clipSafe = gains[1];
            this.notes = Collections.unmodifiableList(notes);
            this.perEar = perEar;
            this.strength = strength;
            this.bass = bass;
            this.cap = cap;
        }

        public boolean borrowed(String ear, double fc) { return note(ear, fc, true); }
        public boolean between(String ear, double fc) { return note(ear, fc, false); }

        private boolean note(String ear, double fc, boolean b) {
            for (Note n : notes) if (n.borrowed == b && n.freq == fc && (n.ear.isEmpty() || n.ear.equals(ear))) return true;
            return false;
        }
    }

    /** Half steps, round half to even (Python's round()). */
    static double r05(double x) { return Math.rint(x * 2) / 2; }
    static double r01(double x) { return Math.rint(x * 10) / 10; }

    static double boost(double hl, int strength, double cap) {
        return Math.min(cap, r05(Math.max(0.0, hl - NORMAL) * 0.5 * strength / 100.0));
    }

    public static boolean validThreshold(double hl) { return hl >= HL_MIN && hl <= HL_MAX; }

    /** One ▲ (+1) or ▼ (-1) press on the remote: 5 dB, held inside -10..120. An empty cell starts at 20. */
    public static double step(Double current, int dir) {
        if (current == null) return HL_FIRST;
        return Math.max(HL_MIN, Math.min(HL_MAX, current + HL_STEP * Integer.signum(dir)));
    }

    /** Gains for SOLVE_BANDS (Q 1.4) whose summed curve fits the targets at FREQS: least squares, projected gradient, 0..cap. */
    static double[] solve(double[] targets, double cap) {
        int n = FREQS.length, m = SOLVE_BANDS.length;
        double[][] sens = new double[m][n];
        double[] den = new double[m];
        for (int j = 0; j < m; j++) {
            for (int i = 0; i < n; i++) { sens[j][i] = Curve.peak(FREQS[i], SOLVE_BANDS[j], 1.0, Q_POINT); den[j] += sens[j][i] * sens[j][i]; }
        }
        double[] g = new double[m];
        for (int it = 0; it < SOLVE_ITERS; it++) {
            double[] err = new double[n];
            for (int i = 0; i < n; i++) {
                double s = 0;
                for (int j = 0; j < m; j++) s += Curve.peak(FREQS[i], SOLVE_BANDS[j], g[j], Q_POINT);
                err[i] = targets[i] - s;
            }
            double[] next = new double[m];
            for (int j = 0; j < m; j++) {
                double num = 0;
                for (int i = 0; i < n; i++) num += sens[j][i] * err[i];
                next[j] = Math.min(cap, Math.max(0.0, g[j] + SOLVE_STEP * num / den[j]));
            }
            g = next;
        }
        return g;
    }

    private static int idx(int f) {
        for (int i = 0; i < FREQS.length; i++) if (FREQS[i] == f) return i;
        return -1;
    }

    /** Fills the gaps of one ear (or the averaged ears) in place; notes what was filled. */
    static Double[] fill(Double[] ear, Double[] other, boolean average, String name, List<Note> notes) {
        Double[] out = ear.clone();
        if (!average) {
            for (int f : OCTAVE) {
                int i = idx(f);
                if (out[i] == null && other[i] != null) { out[i] = other[i]; notes.add(new Note(name, true, f)); }
            }
        }
        for (int[] h : HALF) {
            int i = idx(h[0]);
            if (out[i] != null) continue;
            Double a = out[idx(h[1])], b = out[idx(h[2])];
            if (a != null && b != null) {
                double t = Math.log((double) h[0] / h[1]) / Math.log((double) h[2] / h[1]);
                out[i] = a + (b - a) * t;
                notes.add(new Note(name, false, h[0]));
            } else if (!average && other[i] != null) {
                out[i] = other[i];
                notes.add(new Note(name, true, h[0]));
            } else if (a != null || b != null) {
                out[i] = a != null ? a : b;
                notes.add(new Note(name, false, h[0]));
            }
        }
        return out;
    }

    static double[] targets(Double[] filled, int strength, double cap) {
        double[] t = new double[FREQS.length];
        for (int i = 0; i < t.length; i++) t[i] = filled[i] != null ? boost(filled[i], strength, cap) : 0.0;
        return t;
    }

    /** The 10 default bands in the Eversolo's order. */
    static Band[] row(double[] targets, double cap, double bass) {
        double[] raw = solve(targets, cap);
        Band[] out = new Band[A6_BANDS.length];
        for (int k = 0; k < A6_BANDS.length; k++) {
            double fc = A6_BANDS[k];
            int j = -1;
            for (int x = 0; x < SOLVE_BANDS.length; x++) if (SOLVE_BANDS[x] == fc) j = x;
            if (j >= 0) out[k] = new Band(fc, r05(raw[j]), Q_POINT, targets[idx((int) fc)]);
            else if (fc == 63 || fc == 125) out[k] = new Band(fc, bass, bass > 0 ? Q_BASS : Q_FLAT, bass);
            else out[k] = new Band(fc, 0.0, Q_FLAT, 0.0);
        }
        return out;
    }

    static double curvePeak(Band[]... rows) {
        double top = Double.NEGATIVE_INFINITY;
        for (Band[] r : rows) for (double f : GRID) top = Math.max(top, Curve.row(f, r));
        return top;
    }

    /**
     * {start, clipSafe}: START looks at all 9 targets (1.5k, 3k, 6k included) plus the bass setting; clip-safe at the
     * summed curve of the bands actually set. Both at or below 0, never below the player's -30, never "-0.0".
     */
    static double[] eqGains(double bass, double[][] targetSets, Band[]... rows) {
        double top = curvePeak(rows);
        for (Band[] r : rows) for (Band b : r) top = Math.max(top, b.gain);
        if (top <= 0) return new double[]{0.0, 0.0};
        double low = bass, high = 0.0;
        for (double[] ts : targetSets) {
            for (int i = 0; i < FREQS.length; i++) {
                if (FREQS[i] <= LOW_EDGE) low = Math.max(low, ts[i]);
                else high = Math.max(high, ts[i]);
            }
        }
        double safe = Math.ceil((top + 1.0) * 2) / 2;
        double start = Math.min(safe, Math.max(Math.max(low + START_MARGIN, high - TREBLE_RELIEF), 1.0));
        return new double[]{limit(-r05(start)), limit(-safe)};
    }

    static double limit(double g) {
        double v = Math.max(EQ_GAIN_MIN, Math.min(EQ_GAIN_MAX, g));
        return v == 0 ? 0.0 : v;
    }

    private static void check(Double[] ear) {
        if (ear == null || ear.length != FREQS.length) throw new IllegalArgumentException("need " + FREQS.length + " thresholds");
        for (Double v : ear) if (v != null && !validThreshold(v)) throw new IllegalArgumentException("threshold out of range: " + v);
    }

    /**
     * 1.0.5: the whole calculation, with the tinnitus filter when it's on. Without an audiogram the filter works alone:
     * the bass lift belongs to the hearing correction, so it's left out. Filter off = exactly the maths below.
     */
    public static Result calculate(Double[] left, Double[] right, boolean perEar, int strength, double cap, double bass, Tinnitus t) {
        boolean tested = Saved.any(left) || Saved.any(right);
        if (t.on() && !tested) bass = 0;
        Result r = perEar ? perEar(left, right, strength, cap, bass) : average(left, right, strength, cap, bass);
        return t.on() ? Tinnitus.apply(r, t, tested) : r;
    }

    /** One curve from both ears (averaged where both were tested). */
    public static Result average(Double[] left, Double[] right, int strength, double cap, double bass) {
        check(left);
        check(right);
        bass = r05(bass);
        Double[] avg = new Double[FREQS.length];
        for (int i = 0; i < FREQS.length; i++) {
            double sum = 0;
            int n = 0;
            if (left[i] != null) { sum += left[i]; n++; }
            if (right[i] != null) { sum += right[i]; n++; }
            avg[i] = n == 0 ? null : sum / n;
        }
        List<Note> notes = new ArrayList<>();
        double[] t = targets(fill(avg, new Double[FREQS.length], true, "", notes), strength, cap);
        Band[] r = row(t, cap, bass);
        return new Result(r, r.clone(), eqGains(bass, new double[][]{t}, r), notes, false, strength, bass, cap);
    }

    /** One curve per ear (Independent EQ), one shared EQ GAIN. */
    public static Result perEar(Double[] left, Double[] right, int strength, double cap, double bass) {
        check(left);
        check(right);
        bass = r05(bass);
        List<Note> notes = new ArrayList<>();
        double[] tl = targets(fill(left, right, false, "L", notes), strength, cap);
        double[] tr = targets(fill(right, left, false, "R", notes), strength, cap);
        Band[] l = row(tl, cap, bass), r = row(tr, cap, bass);
        return new Result(l, r, eqGains(bass, new double[][]{tl, tr}, l, r), notes, true, strength, bass, cap);
    }
}
