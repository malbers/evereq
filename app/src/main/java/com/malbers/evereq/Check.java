package com.malbers.evereq;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * S5: does the config on the player match the calculated result? Read-only, plain words.
 * Compared: every band on the rows that are used (frequency, gain, Q, type Peak, not bypassed), EQ GAIN, the
 * Parametric EQ switches and Independent EQ. A band at 0 dB on both sides counts as a match whatever its frequency
 * or Q, since it changes nothing. Not visible over the API, so never claimed: which OUTPUT uses the config.
 */
public final class Check {
    private Check() {}

    static final double GAIN_TOL = 0.05, Q_TOL = 0.011, FC_TOL = 0.02;

    public static final class Line {
        public final boolean ok, warn;
        public final String text;
        /** Indented details under a line (the bands that differ). */
        public final List<String> details = new ArrayList<>();

        Line(boolean ok, boolean warn, String text) { this.ok = ok; this.warn = warn; this.text = text; }
    }

    public static final class Report {
        public final List<Line> lines = new ArrayList<>();
        int problems;

        public boolean allMatch() { return problems == 0; }

        /** Things that don't match: each band that differs, plus each setting. */
        public int problems() { return problems; }

        public String headline() {
            if (problems == 0) return "Everything matches";
            return problems == 1 ? "1 thing differs" : problems + " things differ";
        }

        public String text() {
            StringBuilder b = new StringBuilder(headline()).append('\n');
            for (Line l : lines) {
                b.append(l.ok ? "✓ " : l.warn ? "! " : "✗ ").append(l.text).append('\n');
                for (String d : l.details) b.append("    ").append(d).append('\n');
            }
            return b.toString();
        }

        Line ok(String t) { Line l = new Line(true, false, t); lines.add(l); return l; }
        Line warn(String t) { Line l = new Line(true, true, t); lines.add(l); return l; }
        Line bad(String t) { Line l = new Line(false, false, t); lines.add(l); problems++; return l; }
    }

    public static Report compare(Audiogram.Result r, EqConfigs.Config c) {
        Report rep = new Report();
        rep.ok("Config found: " + c.name);
        boolean bothRows = r.perEar || c.independent;

        // Independent EQ
        if (r.perEar && !c.independent) rep.bad("Independent EQ looks off: turn it on, or the R row isn't used");

        // Parametric EQ switches
        if (!c.eqOnLeft) rep.bad("Parametric EQ is off on the L row");
        if (bothRows && !c.eqOnRight) rep.bad("Parametric EQ is off on the R row");
        if (c.eqOnLeft && (!bothRows || c.eqOnRight)) rep.ok(bothRows ? "Parametric EQ on, both rows" : "Parametric EQ on");

        // EQ GAIN
        gain(rep, r, c, bothRows);

        // Bands
        rows(rep, "L row", r.left, c.left);
        if (bothRows) rows(rep, "R row", r.perEar ? r.right : r.left, c.right);

        // Other stages that add to the sound
        if (c.graphicOn) rep.warn("Graphic EQ is on: it adds to these bands. The result expects it off.");
        if (c.loudnessOn) rep.warn("Loudness is on: it adds bass and treble at low volume.");
        if (c.firOn) rep.warn("A FIR filter is on: it changes the sound on top of these bands.");
        if (c.filtersOn) rep.warn("A high-pass or low-pass filter is on.");
        return rep;
    }

    private static void gain(Report rep, Audiogram.Result r, EqConfigs.Config c, boolean bothRows) {
        double gl = c.eqGainLeft, gr = c.eqGainRight;
        if (bothRows && Math.abs(gl - gr) > GAIN_TOL) {
            rep.bad("EQ GAIN differs between the rows (L " + db(gl) + ", R " + db(gr) + "): the balance shifts. Use "
                + db(r.start) + " on both.");
            return;
        }
        String rows = bothRows ? ", both rows" : "";
        if (gl > GAIN_TOL) {
            rep.bad("EQ GAIN " + db(gl) + " is above 0 dB: HOT will light on most music. Use " + db(r.start) + rows + ".");
        } else if (gl > r.start + GAIN_TOL) {
            rep.bad("EQ GAIN " + db(gl) + " is louder than START " + db(r.start) + ": HOT is likely. Use " + db(r.start) + rows + ".");
        } else if (gl < r.clipSafe - GAIN_TOL) {
            rep.warn("EQ GAIN " + db(gl) + rows + ": more cut than clip-safe " + db(r.clipSafe) + ", so it plays quieter than it needs to.");
        } else if (gl < r.start - GAIN_TOL) {
            rep.ok("EQ GAIN " + db(gl) + rows + ": below START " + db(r.start) + ", fine after a HOT check.");
        } else {
            rep.ok("EQ GAIN " + db(gl) + rows);
        }
    }

    private static void rows(Report rep, String label, Audiogram.Band[] want, EqConfigs.PBand[] got) {
        List<String> diffs = new ArrayList<>();
        int n = want.length, same = 0;
        for (int i = 0; i < n; i++) {
            EqConfigs.PBand g = i < got.length ? got[i] : null;
            String d = band(want[i], g);
            if (d == null) same++; else diffs.add(d);
        }
        if (diffs.isEmpty()) {
            rep.ok(label + ", " + n + " bands: " + same + " of " + n);
            return;
        }
        Line l = new Line(false, false, label + ", " + n + " bands: " + same + " of " + n);
        rep.lines.add(l);
        rep.problems += diffs.size();
        // B14 (device test 12/14): a config on another band layout is one plain line, not ten
        int fcOff = 0;
        StringBuilder has = new StringBuilder();
        for (int i = 0; i < n; i++) {
            EqConfigs.PBand g = i < got.length ? got[i] : null;
            if (g != null && !fcMatches(want[i].fc, g.fc)) fcOff++;
            if (g != null && i < 3) has.append(has.length() == 0 ? "" : ", ").append(hz(g.fc));
        }
        if (fcOff >= 5) {
            l.details.add("These bands sit at other frequencies (" + has + " …). EverEQ uses the Eversolo's own: "
                + hz(want[0].fc) + ", " + hz(want[1].fc) + ", " + hz(want[2].fc) + " … " + hz(want[n - 1].fc)
                + ". Reset the bands, or set each F as in the steps.");
            return;
        }
        int show = diffs.size() > 4 ? 3 : diffs.size();
        l.details.addAll(diffs.subList(0, show));
        if (show < diffs.size()) l.details.add("and " + (diffs.size() - show) + " more");
    }

    static boolean fcMatches(double want, double got) { return Math.abs(got - want) <= Math.max(0.6, want * FC_TOL); }

    /** null = match, else what differs, in plain words. */
    static String band(Audiogram.Band w, EqConfigs.PBand g) {
        String f = hz(w.fc);
        if (g == null) return f + ": the player has no band here";
        boolean wFlat = Math.abs(w.gain) < GAIN_TOL, gFlat = Math.abs(g.gain) < GAIN_TOL;
        if (wFlat && gFlat && !g.bypass) return null;   // 0 dB does nothing, whatever the frequency or Q
        if (!wFlat && g.bypass) return f + ": the band is on bypass";
        if (!wFlat && g.type != EqConfigs.PEAK) return f + ": type isn't Peak";
        boolean fcOk = fcMatches(w.fc, g.fc);
        boolean gainOk = Math.abs(g.gain - w.gain) < GAIN_TOL;
        boolean qOk = wFlat || Math.abs(g.q - w.q) < Q_TOL;
        if (fcOk && gainOk && qOk) return null;
        // B10: say only what differs when it's one thing
        if (fcOk && gainOk) return f + ": Q " + q(g.q) + ", expected " + q(w.q);
        if (gainOk && qOk) return f + ": set to " + hz(g.fc) + ", expected " + hz(w.fc);
        if (fcOk && qOk) return f + ": " + db(g.gain) + ", expected " + db(w.gain);
        StringBuilder has = new StringBuilder(), exp = new StringBuilder();
        if (!fcOk) { has.append(hz(g.fc)).append(", "); exp.append(hz(w.fc)).append(", "); }
        has.append(db(g.gain)).append(", Q ").append(q(g.q));
        exp.append(db(w.gain)).append(", Q ").append(q(w.q));
        return f + ": the player has " + has + ", expected " + exp;
    }

    static String db(double v) {
        if (Math.abs(v) < 0.05) return "0.0 dB";
        return String.format(Locale.US, "%+.1f dB", v).replace('-', '−');
    }

    static String q(double v) {
        String s = String.format(Locale.US, "%.2f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    static String hz(double f) {
        if (f >= 1000) {
            double k = f / 1000;
            return (k == Math.rint(k) ? String.valueOf((long) k) : q(k)) + " kHz";
        }
        return (f == Math.rint(f) ? String.valueOf((long) f) : q(f)) + " Hz";
    }
}
