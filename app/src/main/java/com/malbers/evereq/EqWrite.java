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
    public static String suggestName(Audiogram.Result r, List<String> existing) {
        String base = Guide.configName(r);
        if (!taken(base, existing)) return base;
        for (int n = 2; ; n++) if (!taken(base + " " + n, existing)) return base + " " + n;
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

    static String enc(String v) {
        try {
            return URLEncoder.encode(v, "UTF-8").replace("+", "%20");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

}
