package com.malbers.evereq;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * S4: the guided entry. The steps for the Eversolo EQ screen, and the text the QR code carries to the phone (all
 * bands, EQ GAIN and the config name, in the order the Eversolo screen shows them). Plain text inside the code:
 * nothing is uploaded, no network is involved.
 */
public final class Guide {
    private Guide() {}

    /** The config name we suggest, and look for again in the check. */
    public static String configName(Audiogram.Result r) {
        String tag = Tinnitus.nameTag(r);
        if (!r.tested && !tag.isEmpty()) return "Tinnitus " + tag;
        return "Audiogram " + r.strength + "%" + (tag.isEmpty() ? "" : " " + tag);
    }

    public static List<String> steps(Audiogram.Result r) {
        List<String> s = new ArrayList<>();
        // 1.0.2 (Michael): the QR first, so the numbers are on the phone before leaving the app
        s.add("Scan the code on the right with your phone. The band list opens there, so you have every number with you.");
        s.add("Leave this app. EQ › Parametric EQ › new config, name it " + configName(r) + ".");
        s.add(r.perEar ? "Turn Independent EQ on (top right): you get an L row and an R row."
                       : "Leave Independent EQ off: one curve for both ears.");
        s.add("EQ GAIN " + db(r.start) + (r.perEar ? " on both rows" : "") + ". Parametric EQ on"
            + (r.perEar ? ", both rows." : "."));
        s.add((r.perEar ? "Bands 1 to 10, L row then R row: Gain, Q, type Peak. " : "Bands 1 to 10: Gain, Q, type Peak. ")
            + (Tinnitus.applied(r) ? "Band 1 is your tinnitus " + Tinnitus.word(r) + ": set its F to " + Tinnitus.moveText(r)
                + ". Leave every other F as it is." : "Leave each F as it is.") + " Read them off your phone.");
        s.add("Configure output EQ › your output › on › pick " + configName(r) + ". Then come back.");
        return s;
    }

    /** What the QR code carries: readable on any phone's camera app, no link, no network. */
    public static String qrText(Audiogram.Result r) {
        StringBuilder b = new StringBuilder();
        b.append("EverEQ: ").append(configName(r)).append('\n');
        b.append("Independent EQ: ").append(r.perEar ? "ON" : "OFF").append('\n');
        b.append("EQ GAIN: ").append(plain(r.start)).append(" dB").append(r.perEar ? " (both rows)" : "").append('\n');
        b.append("Parametric EQ: ON").append(r.perEar ? " (both rows)" : "").append('\n');
        b.append(Tinnitus.applied(r) ? "All bands type Peak. Band 1: set F to " + Tinnitus.moveText(r) + ". Every other F as it is.\n"
            : "All bands type Peak, F as it is\n");
        row(b, r.perEar ? "L row" : "Bands", r.left);
        if (r.perEar) row(b, "R row", r.right);
        b.append("\nThen: Configure output EQ > your output > ON > ").append(configName(r)).append('\n');
        b.append("Not a hearing aid or medical advice. Start at a low volume.");
        if (Tinnitus.applied(r)) b.append("\nTinnitus ").append(Tinnitus.word(r)).append(": ").append(Tinnitus.WARNING);
        return b.toString();
    }

    private static void row(StringBuilder b, String title, Audiogram.Band[] bands) {
        b.append('\n').append(title).append('\n');
        for (int i = 0; i < bands.length; i++) {
            Audiogram.Band x = bands[i];
            b.append(i + 1).append(". ").append(Check.hz(x.fc)).append("  ").append(plain(x.gain)).append(" dB  Q ")
                .append(Check.q(x.q)).append('\n');
        }
    }

    /** "+3.0", "-6.0", "0.0": ASCII signs, so any phone shows them. */
    static String plain(double v) {
        if (Math.abs(v) < 0.05) return "0.0";
        return String.format(Locale.US, "%+.1f", v);
    }

    static String db(double v) { return Check.db(v); }
}
