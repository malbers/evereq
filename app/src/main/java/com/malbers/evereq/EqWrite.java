package com.malbers.evereq;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.List;

/**
 * 1.0.2 "Put on player": creates a NEW EQ config on the player from the calculated result. The player's own code
 * does every write, through its local API; EverEQ never touches the player's storage.
 *
 * Exactly two routes can be sent, and only in this order (proven on a Gen 1, fw 1.6.40, 2026-12-15):
 *   1. addDSPConfig?name=..&isDSP=false  -> a new blank config in the normal list, returned in full with its id
 *   2. saveDSPConfig?dspConfig=<JSON>     -> our bands, EQ GAIN and switches stored into that id
 * Never rename, delete, reset, import, or change an existing config, and never assign one to an output: those stay
 * with the owner on the player's EQ screen. isDSP=false matters: without it the player files the config in a list
 * its EQ screen doesn't show. EQ GAIN is never above 0.
 */
public final class EqWrite {
    public static final String ADD = "addDSPConfig", SAVE = "saveDSPConfig";
    static final int NAME_MAX = 40;
    /** Band type 6 = Peak (every band the EQ screen shows as Peak reads 6). */
    static final int PEAK = 6;

    private final String host;

    public EqWrite(String host) { this.host = host; }

    /** The only two routes this class can send. */
    public static boolean allowed(String route) { return ADD.equals(route) || SAVE.equals(route); }

    // ---------------------------------------------------------------- naming

    /** "Audiogram 50%" as the guide names it, or "Audiogram 50% 2", 3 … when that name is taken. */
    public static String suggestName(Audiogram.Result r, List<String> existing) { return freeName(Guide.configName(r), existing); }

    /** The name itself when free, else "name 2", "name 3" … (kept within NAME_MAX). */
    public static String freeName(String base, List<String> existing) {
        String b = base == null || base.trim().isEmpty() ? "Imported" : base.trim();
        if (b.length() > NAME_MAX - 3) b = b.substring(0, NAME_MAX - 3).trim();
        if (!taken(b, existing)) return b;
        for (int n = 2; ; n++) if (!taken(b + " " + n, existing)) return b + " " + n;
    }

    /** null when the name can be used, else what's wrong in plain words. */
    public static String nameProblem(String name, List<String> existing) {
        String t = name == null ? "" : name.trim();
        if (t.isEmpty()) return "Give the config a name.";
        if (t.length() > NAME_MAX) return "Keep the name to " + NAME_MAX + " characters.";
        if (taken(t, existing)) return "There's already a config called " + t + ". Pick another name.";
        return null;
    }

    private static boolean taken(String name, List<String> existing) {
        if (existing == null) return false;
        for (String e : existing) if (e != null && e.trim().equalsIgnoreCase(name.trim())) return true;
        return false;
    }

    // ---------------------------------------------------------------- the two calls

    /**
     * The add URL. The player decodes the name TWICE (its parameter parser, then addDSPConfig itself, read off the
     * firmware 2026-12-15), so the name is encoded twice: a "%" or "+" in it then survives as typed.
     */
    String addUrl(String name) {
        return base(ADD) + "?name=" + enc(enc(name.trim())) + "&isDSP=false";
    }

    /** The save URL: decoded once by the player, so encoded once. */
    String saveUrl(JSONObject config) {
        return base(SAVE) + "?dspConfig=" + enc(config.toString());
    }

    private String base(String route) {
        if (!allowed(route)) throw new IllegalArgumentException("Refused: " + route);
        return "http://" + host + ":" + EqApi.PORT + "/" + EqApi.PREFIX + route;
    }

    /** Step 1: the new blank config, in full (with its id). Throws with a plain message when it doesn't come back. */
    public JSONObject add(String name) throws Exception {
        JSONObject reply = new JSONObject(EqApi.fetch(addUrl(name)));
        JSONObject c = reply.optJSONObject("dspConfig");
        if (!"200".equals(reply.optString("status")) || c == null || !c.has("id"))
            throw new IllegalStateException("The player didn't make the config (status " + reply.optString("status") + ").");
        return c;
    }

    /** Step 2: store the filled config. Throws when the player doesn't answer 200. */
    public void save(JSONObject config) throws Exception {
        JSONObject reply = new JSONObject(EqApi.fetch(saveUrl(config)));
        if (!"200".equals(reply.optString("status")))
            throw new IllegalStateException("The player didn't save the bands (status " + reply.optString("status") + ").");
    }

    // ---------------------------------------------------------------- filling the blank config

    /**
     * The blank config with the result in it: per ear = Independent EQ on (settingType 1) with an L and an R row;
     * averaged = one curve, the same on both rows. Every band: frequency, gain (0.1 dB), Q (0.01), Peak, not
     * bypassed, and the row's EQ GAIN as volume x 10 (START, never above 0). Parametric EQ on. Nothing else changes.
     */
    public static JSONObject fill(JSONObject blank, Audiogram.Result r) throws JSONException {
        JSONObject c = new JSONObject(blank.toString());
        int volume = (int) Math.round(Math.min(0, r.start) * 10);
        c.put("settingType", r.perEar ? 1 : 0);
        c.put("enableEQ", true);
        c.put("enableEQRight", true);
        c.put("audioTunningEQList", row(c.optJSONArray("audioTunningEQList"), r.left, volume));
        c.put("audioTunningEQListRight", row(c.optJSONArray("audioTunningEQListRight"), r.perEar ? r.right : r.left, volume));
        return c;
    }

    private static JSONArray row(JSONArray blank, Audiogram.Band[] bands, int volume) throws JSONException {
        JSONArray out = new JSONArray();
        for (int i = 0; i < bands.length; i++) {
            JSONObject b = blank != null && i < blank.length() && blank.optJSONObject(i) != null
                ? new JSONObject(blank.getJSONObject(i).toString()) : new JSONObject().put("bw", 0);
            b.put("fc", bands[i].fc);
            b.put("gain", round(bands[i].gain, 10));
            b.put("q", round(bands[i].q, 100));
            b.put("type", PEAK);
            b.put("bypass", false);
            b.put("volume", volume);
            out.put(b);
        }
        return out;
    }

    private static double round(double v, int per) { return Math.round(v * per) / (double) per; }

    // ---------------------------------------------------------------- 1.0.2 import: copying a config

    /** FIR switches: the FIR FILE isn't part of a config export, so a copy turns these off and says so. */
    static final String[] FIR_SWITCHES = {"enableFir", "enableLeftFir", "enableRightFir", "enablePeqFir",
        "enablePeqLeftFir", "enablePeqRightFir"};
    /** Never copied from the source: the new config keeps the player's own values for these. */
    static final String[] OWN_KEYS = {"id", "name", "createTime", "isDSP"};
    /** A config's "type": 1 = made by the owner (deletable on the EQ screen); 0 = the player's built-in first one. */
    static final int USER_CONFIG = 1;

    public static final class Copy {
        public final JSONObject config;
        /** Plain-words notes for the owner (e.g. the FIR filter that couldn't come along). */
        public final java.util.List<String> notes = new java.util.ArrayList<>();
        Copy(JSONObject c) { config = c; }
    }

    /**
     * The source config (from another player or a file) poured into the new blank one: every setting the export
     * carries (bands on both rows, EQ GAIN, Independent EQ, Graphic EQ, loudness, filters, delays, balance), with the
     * new config's own id, name and create time, and isDSP false (so the EQ screen lists it). A FIR filter is the one
     * thing that can't come along: its switches are turned off and a note says so. Copied as it is otherwise, EQ GAIN
     * included: it's the owner's own config.
     */
    public static Copy copy(JSONObject blank, JSONObject source) throws JSONException {
        JSONObject c = new JSONObject(source.toString());
        for (String k : OWN_KEYS) {
            if (blank.has(k)) c.put(k, blank.get(k)); else c.remove(k);
        }
        // 1.0.4: "type" says whose config it is: 0 = the player's built-in first config (it can be renamed, never
        // deleted), 1 = one the owner made. A copy of the built-in one used to inherit 0, so the EQ screen wouldn't
        // delete the copy (found on a Gen 1, 2026-12-16). A copy is always the owner's: the new config's own type.
        c.put("type", blank.optInt("type", USER_CONFIG));
        c.put("isDSP", false);
        Copy out = new Copy(c);
        boolean fir = false;
        for (String k : FIR_SWITCHES) if (c.optBoolean(k, false)) { c.put(k, false); fir = true; }
        if (fir) out.notes.add("The original uses a FIR filter. The filter file isn't part of an export, so FIR is off in "
            + "the copy: import the .wav on this player's EQ screen if you want it.");
        return out;
    }

    /**
     * 1.0.4 headphone lookup: a profile's bands laid onto the new blank config. Unlike {@link #copy}, the source holds
     * only the bands, EQ GAIN and the two switches, so the blank config keeps everything else it came with (its id,
     * name, type, createTime and the player's own defaults). Parametric EQ on, per-ear off, FIR off.
     */
    public static Copy overlay(JSONObject blank, JSONObject profile) throws JSONException {
        JSONObject c = new JSONObject(blank.toString());
        c.put("type", blank.optInt("type", USER_CONFIG));
        c.put("isDSP", false);
        c.put("settingType", profile.optInt("settingType", 0));
        c.put("enableEQ", profile.optBoolean("enableEQ", true));
        c.put("enableEQRight", profile.optBoolean("enableEQRight", true));
        for (String[] row : ROWS) {
            JSONArray src = profile.getJSONArray(row[0]), base = c.optJSONArray(row[0]), out = new JSONArray();
            for (int i = 0; i < src.length(); i++) {
                JSONObject b = base != null && i < base.length() && base.optJSONObject(i) != null
                    ? new JSONObject(base.getJSONObject(i).toString()) : new JSONObject();
                JSONObject s = src.getJSONObject(i);
                for (String k : new String[]{"bw", "bypass", "fc", "gain", "q", "type", "volume"}) b.put(k, s.get(k));
                out.put(b);
            }
            c.put(row[0], out);
        }
        return new Copy(c);
    }

    /** What the import compares between the original and the copy, read back from the player. */
    static final String[] COMPARED = {"settingType", "enableEQ", "enableEQRight", "enableGeq", "enableGeqRight",
        "enableLoudness", "enableLoudnessRight", "loudness", "loudnessRight", "enableHpf", "enableHpfRight", "enableLpf",
        "enableLpfRight", "balance", "leftDelay", "rightDelay"};
    static final String[] BAND_KEYS = {"fc", "gain", "q", "type", "bypass", "volume"};
    static final String[][] ROWS = {{"audioTunningEQList", "L row"}, {"audioTunningEQListRight", "R row"}};

    /** Differences between what was sent and what the player now has, in plain words. Empty = a faithful copy. */
    public static java.util.List<String> compareCopy(JSONObject sent, JSONObject back) {
        java.util.List<String> d = new java.util.ArrayList<>();
        for (String[] row : ROWS) {
            JSONArray a = sent.optJSONArray(row[0]), b = back.optJSONArray(row[0]);
            int n = a == null ? 0 : a.length();
            if (n == 0) continue;
            if (b == null || b.length() != n) { d.add(row[1] + ": " + n + " bands sent, " + (b == null ? 0 : b.length()) + " back"); continue; }
            for (int i = 0; i < n; i++) {
                JSONObject x = a.optJSONObject(i), y = b.optJSONObject(i);
                for (String k : BAND_KEYS) {
                    if (x == null || !x.has(k)) continue;
                    if (y == null || !same(x.opt(k), y.opt(k)))
                        d.add(row[1] + " band " + (i + 1) + " " + k + ": sent " + x.opt(k) + ", player has " + (y == null ? "nothing" : y.opt(k)));
                }
            }
        }
        for (String k : COMPARED)
            if (sent.has(k) && !same(sent.opt(k), back.opt(k))) d.add(k + ": sent " + sent.opt(k) + ", player has " + back.opt(k));
        for (String k : new String[]{"eqGeqGainBeans", "eqGeqGainBeansRight"}) {
            Object x = sent.opt(k), y = back.opt(k);
            if (x != null && (y == null || !x.toString().equals(y.toString()))) d.add("Graphic EQ (" + k + ") differs");
        }
        return d;
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof Number && b instanceof Number)
            return Math.abs(((Number) a).doubleValue() - ((Number) b).doubleValue()) < 0.0051;
        return a == null ? b == null : a.equals(b);
    }

    static String enc(String v) {
        try {
            return URLEncoder.encode(v, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

}
