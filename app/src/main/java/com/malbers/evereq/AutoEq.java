package com.malbers.evereq;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1.0.4 headphone lookup: AutoEq (github.com/jaakkopasanen/AutoEq, MIT) as the source of ready-made EQ for a
 * headphone. Two plain downloads and nothing else: the index of every profile (results/INDEX.md, ~111 KB
 * compressed), then ONE small text file for the profile the owner picks. Nothing is sent but those two GETs.
 *   index  : "- [Focal Clear Mg](./oratory1990/over-ear/Focal%20Clear%20Mg) by oratory1990" (+ " on <rig>")
 *   profile: "Preamp: -6.8 dB" then "Filter 1: ON LSC Fc 105 Hz Gain 5.9 dB Q 0.70" ... (10 filters)
 * Over-ear headphones only in v1 (no in-ear monitors or earbuds).
 */
final class AutoEq {
    private AutoEq() {}

    static final String RAW = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/";
    static final String INDEX_URL = RAW + "INDEX.md";
    /** The player's Parametric EQ has this many bands per row. */
    static final int BANDS = 10;
    static final double FC_MIN = 31.5, FC_MAX = 16000.0;
    /** Band type codes measured on a Gen 1 (fw 1.6.40, 2026-12-17): Peak 6, low shelf 7, high shelf 8. */
    static final int PEAK = 6, LSHELF = 7, HSHELF = 8;
    private static final double[] DEFAULT_CENTRES = {31.5, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};

    /** One profile in the index: a headphone measured by a source (and sometimes on a named rig). */
    static final class Entry {
        final String name, source, rig;
        /** The folder, as the index writes it (already percent-encoded), e.g. "crinacle/GRAS%2043AG-7%20over-ear/Focal%20Clear%20Mg". */
        final String dir;
        /** The name lower-cased and cleaned once, and the same without spaces: searching never re-cleans 2,900 names a keystroke. */
        final String key, tight;
        /** For each character of {@link #tight}: does a word of the name begin there? */
        private final boolean[] wordStart;
        Entry(String name, String source, String rig, String dir) {
            this.name = name; this.source = source; this.rig = rig; this.dir = dir;
            this.key = norm(name); this.tight = key.replace(" ", "");
            this.wordStart = new boolean[tight.length()];
            int at = 0;
            for (String w : key.split(" ")) {
                if (at < wordStart.length) wordStart[at] = true;
                at += w.length();
            }
        }

        /**
         * Does one typed word match this name? Anywhere inside a word ("650" finds "HD 650"), or, across the spaces,
         * only from the start of a word: "hd650" finds "HD 650", but "hd50" must not find "AH-D5000" through "ah|d5000".
         */
        boolean matches(String w) {
            if (key.contains(w)) return true;
            for (int i = tight.indexOf(w); i >= 0; i = tight.indexOf(w, i + 1)) if (wordStart[i]) return true;
            return false;
        }

        /** "oratory1990" or "crinacle on GRAS 43AG-7". */
        String label() { return rig == null ? source : source + " on " + rig; }

        /** The profile file for this entry. */
        String url() {
            String folder = dir.substring(dir.lastIndexOf('/') + 1);
            return RAW + dir + "/" + folder + "%20ParametricEQ.txt";
        }
    }

    private static final Pattern ROW = Pattern.compile("^- \\[(.+?)\\]\\(\\./(.+?)\\) by (.+?)(?: on (.+))?\\s*$");

    /** Every over-ear profile in the index text. Rows that aren't over-ear, or don't parse, are skipped. */
    static List<Entry> parseIndex(String md) {
        List<Entry> out = new ArrayList<>();
        if (md == null) return out;
        for (String line : md.split("\n")) {
            Matcher m = ROW.matcher(line);
            if (!m.matches()) continue;
            String dir = m.group(2);
            String[] parts = dir.split("/");
            if (parts.length < 3 || !parts[parts.length - 2].endsWith("over-ear")) continue;
            out.add(new Entry(m.group(1), m.group(3), m.group(4), dir));
        }
        return out;
    }

    /**
     * Headphone names matching what was typed: every word typed must appear in the name, ignoring case. Names that
     * start with the first word come first, then the shorter name. One line per name however many sources measured it.
     */
    static List<String> search(List<Entry> all, String typed, int max) {
        String q = norm(typed);
        List<String> out = new ArrayList<>();
        if (q.isEmpty() || all == null) return out;
        String[] words = q.split(" ");
        Set<String> seen = new HashSet<>();
        for (Entry e : all) {
            boolean ok = true;   // "hd650" still finds "HD 650"; see Entry.matches for what the spaceless form may match
            for (String w : words) if (!e.matches(w)) { ok = false; break; }
            if (ok && seen.add(e.key)) out.add(e.name);
        }
        final String first = words[0];
        Collections.sort(out, (a, b) -> {
            boolean sa = norm(a).startsWith(first), sb = norm(b).startsWith(first);
            if (sa != sb) return sa ? -1 : 1;
            if (a.length() != b.length()) return a.length() - b.length();
            return a.compareToIgnoreCase(b);
        });
        return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
    }

    /** Every profile of one headphone (the exact name from {@link #search}), index order. */
    static List<Entry> profiles(List<Entry> all, String name) {
        List<Entry> out = new ArrayList<>();
        String n = norm(name);
        if (all != null) for (Entry e : all) if (e.key.equals(n)) out.add(e);
        return out;
    }

    private static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.]+", " ").trim();
    }

    // ---------------------------------------------------------------- one profile -> a config the import can write

    private static final Pattern PRE = Pattern.compile("^\\s*Preamp:\\s*(-?[0-9.]+)\\s*dB", Pattern.CASE_INSENSITIVE);
    private static final Pattern FILTER = Pattern.compile(
        "^\\s*Filter\\s+\\d+:\\s+(ON|OFF)\\s+(\\w+)\\s+Fc\\s+([0-9.]+)\\s*Hz(?:\\s+Gain\\s+(-?[0-9.]+)\\s*dB)?(?:\\s+Q\\s+([0-9.]+))?",
        Pattern.CASE_INSENSITIVE);

    /**
     * An AutoEq profile text as an import Item (marked {@code overlay}: the bands go onto the player's new blank
     * config, everything else on it stays). The same 10 bands on both rows, EQ GAIN = the profile's pre-amp (never
     * above 0), unused bands flat. Throws IllegalArgumentException with a plain sentence when the profile can't be
     * written faithfully: more than 10 filters, a filter type the player lacks, a gain beyond +-15 dB, a pre-amp below -30.
     */
    static ImportSources.Item item(String text, String name) {
        double pre = 0;
        List<double[]> bands = new ArrayList<>();   // {type, fc, gain, q}
        boolean sawPre = false;
        if (text != null) for (String line : text.split("\n")) {
            Matcher p = PRE.matcher(line);
            if (p.find()) { pre = Double.parseDouble(p.group(1)); sawPre = true; continue; }
            Matcher f = FILTER.matcher(line);
            if (!f.find() || f.group(1).equalsIgnoreCase("OFF")) continue;
            String t = f.group(2).toUpperCase(Locale.ROOT);
            int type;
            if (t.equals("PK")) type = PEAK;
            else if (t.equals("LSC")) type = LSHELF;
            else if (t.equals("HSC")) type = HSHELF;
            else throw new IllegalArgumentException("This profile uses a " + t + " filter, which EverEQ can't write to the player.");
            double fc = Math.max(FC_MIN, Math.min(FC_MAX, Double.parseDouble(f.group(3))));
            double gain = f.group(4) == null ? 0 : Double.parseDouble(f.group(4));
            double q = f.group(5) == null ? 0.71 : Double.parseDouble(f.group(5));
            if (Math.abs(gain) > 15) throw new IllegalArgumentException("This profile has a " + gain + " dB filter; the player's limit is 15 dB.");
            bands.add(new double[]{type, fc, Math.round(gain * 10) / 10.0, q});
        }
        if (bands.isEmpty() || !sawPre) throw new IllegalArgumentException("That isn't an AutoEq profile.");
        if (bands.size() > BANDS) throw new IllegalArgumentException("This profile has " + bands.size() + " filters; the player has " + BANDS + ".");
        if (pre < -30) throw new IllegalArgumentException("This profile's pre-amp is " + pre + " dB, below the player's -30 dB.");
        if (pre > 0) pre = 0;   // EQ GAIN is never raised above 0
        int volume = (int) Math.round(pre * 10);

        Set<Double> used = new HashSet<>();
        for (double[] b : bands) used.add(b[1]);
        List<double[]> spare = new ArrayList<>();
        for (double d : DEFAULT_CENTRES) if (!used.contains(d)) spare.add(new double[]{PEAK, d, 0, 1});
        while (bands.size() < BANDS) bands.add(spare.remove(0));
        Collections.sort(bands, (a, b) -> Double.compare(a[1], b[1]));

        try {
            JSONObject raw = new JSONObject().put("name", name).put("settingType", 0).put("enableEQ", true).put("enableEQRight", true);
            for (String row : new String[]{"audioTunningEQList", "audioTunningEQListRight"}) {
                JSONArray a = new JSONArray();
                for (double[] b : bands)
                    a.put(new JSONObject().put("bw", (int) b[1]).put("bypass", false).put("fc", b[1]).put("gain", b[2])
                        .put("q", b[3]).put("type", (int) b[0]).put("volume", volume));
                raw.put(row, a);
            }
            List<ImportSources.Item> one = ImportSources.items(raw.toString());
            if (one.isEmpty()) throw new IllegalArgumentException("That isn't an AutoEq profile.");
            ImportSources.Item it = one.get(0);
            it.overlay = true;
            return it;
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** "Focal Clear Mg (oratory1990)": the name the new config is offered under. */
    static String configName(Entry e) {
        return e.name + " (" + e.source + ")";
    }
}
