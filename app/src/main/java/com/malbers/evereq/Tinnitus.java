package com.malbers.evereq;

/**
 * 1.0.5, EXPERIMENTAL (asked for by an owner): a narrow cut (Notch) or a gentle lift (Boost) at the owner's own
 * tinnitus pitch. Not a treatment, and never worded as one. Pure Java.
 *
 * It uses the one band the audiogram maths leaves flat (band 1, 31.5 Hz), moved to the pitch: type Peak like every
 * other band, Q 2.9 = half an octave wide. Notch: -15 dB (the player's limit). Boost: up to +4 dB, and never past the
 * same cap the audiogram uses (+10 dB in total at the pitch); no room there = the band stays flat.
 */
public final class Tinnitus {
    public static final int OFF = 0, NOTCH = 1, BOOST = 2;
    public static final int PITCH_MIN = 1000, PITCH_MAX = 16000, PITCH_FIRST = 6000;
    static final double Q = 2.9, NOTCH_DB = -15, BOOST_DB = 4;
    static final int BAND = 0;
    static final String WARNING = "Experimental. Not a treatment. Start at a low volume. Stop if your tinnitus gets worse.";
    /** The README's test tones, played on a phone, a computer or the player. */
    static final String TONES_URL = "https://github.com/malbers/evereq#find-your-tinnitus-pitch";
    /** What a pitch sounds like: a rough guide only, since by ear alone it is easy to be an octave off. */
    static final String[][] SOUNDS = {
        {"4 kHz", "a piercing whistle, the top of a piano"},
        {"6 kHz", "the sharp edge of an \"s\""},
        {"8-10 kHz", "a thin, airy hiss, like a cymbal"},
        {"12 kHz +", "barely a tone, like an old tube TV"},
    };
    static final String CHECK_IT = "Then check it with a quiet test tone: by ear alone it's easy to be an octave off. "
        + "Can't hear the tone at that pitch? A filter there won't do anything for you, so go lower.";
    public static final Tinnitus NONE = new Tinnitus(OFF, null, null);

    public final int mode;
    /** Pitch in Hz, null = nothing for that ear. */
    public final Integer left, right;

    /** Anything unreadable (an unknown mode, a pitch out of range) counts as off / none. */
    public Tinnitus(int mode, Integer left, Integer right) {
        this.mode = mode == NOTCH || mode == BOOST ? mode : OFF;
        this.left = valid(left);
        this.right = valid(right);
    }

    private static Integer valid(Integer p) { return p != null && p >= PITCH_MIN && p <= PITCH_MAX ? p : null; }

    public boolean on() { return mode != OFF && (left != null || right != null); }

    /** Both ears averaged = one curve, so one pitch: the left one, else the right. */
    public Integer shared() { return left != null ? left : right; }

    /** One press: 250 Hz below 4 kHz, 500 Hz above, held inside 1..16 kHz (the player's own limit). None starts at 6 kHz. */
    public static Integer step(Integer p, int dir) {
        if (p == null) return PITCH_FIRST;
        int s = p < 4000 || (p == 4000 && dir < 0) ? 250 : 500;
        return Math.max(PITCH_MIN, Math.min(PITCH_MAX, p + s * Integer.signum(dir)));
    }

    /** "6k", "4.5k", "3.25k". */
    static String shortHz(double p) { return Check.q(p / 1000) + "k"; }

    // ---------------------------------------------------------------- the maths

    /** r with the filter in it. EQ GAIN: clip-safe from the new curve; START only goes down, by what a boost adds. */
    static Audiogram.Result apply(Audiogram.Result r, Tinnitus t, boolean tested) {
        Audiogram.Band[] l = place(r.left, t.mode, r.perEar ? t.left : t.shared(), r.cap);
        Audiogram.Band[] rr = r.perEar ? place(r.right, t.mode, t.right, r.cap) : l.clone();
        double before = Math.max(0, Audiogram.curvePeak(r.left, r.right)), after = Math.max(0, top(l, rr));
        double safe = after < 0.05 ? 0 : Audiogram.limit(-Math.ceil((after + 1.0) * 2 - 1e-6) / 2);   // 1e-6: 4.0000000001 is 4
        double extra = Math.ceil(Math.max(0, after - before) * 2 - 1e-6) / 2;
        double start = Math.max(safe, Audiogram.limit(r.start - extra));
        return new Audiogram.Result(l, rr, new double[]{start, safe}, r.notes, r.perEar, r.strength, r.bass, r.cap, t, tested);
    }

    /** The curve's highest point; the pitches themselves are looked at too, since the grid can straddle a narrow peak. */
    private static double top(Audiogram.Band[]... rows) {
        double top = Audiogram.curvePeak(rows);
        for (Audiogram.Band[] row : rows) top = Math.max(top, Curve.row(row[BAND].fc, row));
        return top;
    }

    private static Audiogram.Band[] place(Audiogram.Band[] row, int mode, Integer pitch, double cap) {
        Audiogram.Band[] out = row.clone();
        if (pitch == null) return out;
        double g = mode == NOTCH ? NOTCH_DB : Math.min(BOOST_DB, Math.floor((cap - Curve.row(pitch, row)) * 2) / 2);
        if (mode == BOOST && g <= 0) return out;
        out[BAND] = new Audiogram.Band(pitch, g, Q, g);
        return out;
    }

    // ---------------------------------------------------------------- what ended up in a result

    /** The pitch a row's filter sits at, or null when that row has none. */
    static Integer pitch(Audiogram.Band[] row) {
        if (row[BAND].fc == Audiogram.A6_BANDS[BAND]) return null;
        return (int) row[BAND].fc;
    }

    static boolean applied(Audiogram.Result r) { return pitch(r.left) != null || pitch(r.right) != null; }

    /** A boost was asked for on some ear, but the audiogram's own boost already sits at the limit there. */
    static boolean held(Audiogram.Result r) {
        if (r.tinnitus.mode != BOOST) return false;
        if (!r.perEar) return r.tinnitus.on() && pitch(r.left) == null;
        return (r.tinnitus.left != null && pitch(r.left) == null) || (r.tinnitus.right != null && pitch(r.right) == null);
    }

    static String word(Audiogram.Result r) { return r.tinnitus.mode == BOOST ? "boost" : "notch"; }

    /** For the config name: "notch 6k", "notch 6k/4k", "notch 6k L"; "" when no band moved. */
    static String nameTag(Audiogram.Result r) {
        Integer l = pitch(r.left), rr = pitch(r.right);
        if (l == null && rr == null) return "";
        String s = word(r) + " ";
        if (l != null && rr != null) return s + shortHz(l) + (l.equals(rr) ? "" : "/" + shortHz(rr));
        return s + (l != null ? shortHz(l) + " L" : shortHz(rr) + " R");
    }

    /** Where band 1 goes, for typing it in by hand: "6 kHz", "6 kHz on the L row, 4 kHz on the R row". */
    static String moveText(Audiogram.Result r) {
        Integer l = pitch(r.left), rr = pitch(r.right);
        if (l != null && l.equals(rr)) return Check.hz(l) + (r.perEar ? " on both rows" : "");
        if (l != null && rr != null) return Check.hz(l) + " on the L row, " + Check.hz(rr) + " on the R row";
        return l != null ? Check.hz(l) + " on the L row only" : Check.hz(rr) + " on the R row only";
    }
}
