package com.malbers.evereq;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The player's EQ configs, from one read-only call: GET /ZidooMusicControl/v2/getDSPConfigList (no parameters).
 * Shape measured on a DMP-A6 Gen 2, fw 1.6.40, 2026-12-14:
 * dspConfig[] = every config in full; per config audioTunningEQList (L row) / audioTunningEQListRight (R row),
 * 10 Parametric bands each {fc Hz, gain dB, q, type (6 = Peak), bypass, bw, volume}; volume = the row's
 * EQ GAIN x 10, carried on every band.
 */
public final class EqConfigs {
    private EqConfigs() {}

    public static final int PEAK = 6;

    /** One Parametric band as the player holds it. */
    public static final class PBand {
        public final double fc, gain, q;
        public final int type;
        public final boolean bypass;

        public PBand(double fc, double gain, double q, int type, boolean bypass) {
            this.fc = fc; this.gain = gain; this.q = q; this.type = type; this.bypass = bypass;
        }
    }

    /** Fields are plain so the check can be tested on edited copies. */
    public static final class Config {
        public int id;
        public String name;
        /**
         * Independent EQ (separate L and R rows). Read from settingType == 1: on the player's three configs of
         * 2026-12-14 it was 1 on both Independent-EQ configs and 0 on the default one (inferred, n = 3).
         */
        public boolean independent;
        /** Parametric EQ switched on, per row. */
        public boolean eqOnLeft, eqOnRight;
        /** EQ GAIN per row, dB. */
        public double eqGainLeft, eqGainRight;
        public PBand[] left, right;
        /** Other stages that change the sound on top of the bands. */
        public boolean graphicOn, loudnessOn, firOn, filtersOn;
    }

    /** null when the reply isn't a config list (old firmware, an error status, not JSON). */
    public static List<Config> parse(String body) {
        try {
            JSONObject root = new JSONObject(body);
            JSONArray a = root.optJSONArray("dspConfig");
            if (a == null) return null;
            List<Config> out = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.optJSONObject(i);
                if (j != null) out.add(config(j));
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static Config config(JSONObject j) {
        Config c = new Config();
        c.id = j.optInt("id", -1);
        c.name = j.optString("name", "");
        c.independent = j.optInt("settingType", 0) == 1;
        c.eqOnLeft = j.optBoolean("enableEQ");
        c.eqOnRight = j.optBoolean("enableEQRight");
        c.left = bands(j.optJSONArray("audioTunningEQList"));
        c.right = bands(j.optJSONArray("audioTunningEQListRight"));
        c.eqGainLeft = gain(j.optJSONArray("audioTunningEQList"));
        c.eqGainRight = gain(j.optJSONArray("audioTunningEQListRight"));
        c.graphicOn = j.optBoolean("enableGeq") || j.optBoolean("enableGeqRight");
        c.loudnessOn = j.optBoolean("enableLoudness") || j.optBoolean("enableLoudnessRight");
        c.firOn = j.optBoolean("enableFir") || j.optBoolean("enableLeftFir") || j.optBoolean("enableRightFir")
            || j.optBoolean("enablePeqFir") || j.optBoolean("enablePeqLeftFir") || j.optBoolean("enablePeqRightFir");
        c.filtersOn = j.optBoolean("enableHpf") || j.optBoolean("enableHpfRight") || j.optBoolean("enableLpf")
            || j.optBoolean("enableLpfRight") || j.optBoolean("enableLHPF") || j.optBoolean("enableLHPFRight");
        return c;
    }

    private static PBand[] bands(JSONArray a) {
        if (a == null) return new PBand[0];
        PBand[] out = new PBand[a.length()];
        for (int i = 0; i < a.length(); i++) {
            JSONObject b = a.optJSONObject(i);
            out[i] = b == null ? new PBand(0, 0, 1, -1, false)
                : new PBand(b.optDouble("fc", 0), b.optDouble("gain", 0), b.optDouble("q", 1), b.optInt("type", -1),
                    b.optBoolean("bypass"));
        }
        return out;
    }

    /** EQ GAIN of a row: volume / 10, read from the first band (every band carries the same value). */
    private static double gain(JSONArray a) {
        if (a == null || a.length() == 0) return 0;
        JSONObject b = a.optJSONObject(0);
        return b == null ? 0 : b.optDouble("volume", 0) / 10.0;
    }

    /** The config with this name, ignoring case and spaces at the ends; null if none. */
    public static Config find(List<Config> list, String name) {
        if (list == null || name == null) return null;
        String want = name.trim().toLowerCase(Locale.ROOT);
        for (Config c : list) if (c.name != null && c.name.trim().toLowerCase(Locale.ROOT).equals(want)) return c;
        return null;
    }
}
