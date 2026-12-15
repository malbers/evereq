package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Reading the player's EQ configs (getDSPConfigList, fw 1.6.40, shape measured 2026-12-14) and
 * checking one against a calculated result. Every config here is MADE UP and built in code.
 */
public class EqConfigsTest {
    /** The player's default band frequencies (a new config), measured 2026-12-14. */
    static final double[] FC = {31.5, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};

    /** A config the way the player sends it: per-row band lists, EQ GAIN as volume x 10 on every band. */
    static JSONObject config(int id, String name, boolean independent, Object gl, Object gr, double eqGain,
                             double unused) throws Exception {
        JSONObject c = new JSONObject();
        c.put("id", id).put("name", name).put("settingType", independent ? 1 : 0).put("type", independent ? 1 : 0)
            .put("enableEQ", true).put("enableEQRight", independent).put("enableGeq", false).put("enableGeqRight", false)
            .put("enableLoudness", false).put("enableLoudnessRight", false).put("enableFir", false)
            .put("enablePeqFir", false).put("enableHpf", false).put("enableLpf", false);
        c.put("audioTunningEQList", row(gl, eqGain));
        c.put("audioTunningEQListRight", row(gr, eqGain));
        return c;
    }

    /** A row as the player sends it: from a result's bands (fc, gain, q), or flat on the default frequencies. */
    static JSONArray row(Object bands, double eqGain) throws Exception {
        JSONArray a = new JSONArray();
        for (int i = 0; i < 10; i++) {
            double f, g, q;
            if (bands instanceof Audiogram.Band[]) {
                Audiogram.Band b = ((Audiogram.Band[]) bands)[i];
                f = b.fc; g = b.gain; q = b.q;
            } else {
                f = FC[i]; g = ((double[]) bands)[i]; q = 1.0;
            }
            a.put(new JSONObject().put("fc", f).put("gain", g).put("q", q).put("type", 6).put("bypass", false)
                .put("bw", 0).put("volume", Math.round(eqGain * 10)));
        }
        return a;
    }

    static String reply(JSONObject... configs) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject c : configs) a.put(c);
        return new JSONObject().put("status", "200").put("limit", 10).put("offset", 0).put("dspConfig", a).toString();
    }

    private static final Double[] LEFT = {10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 70.0};
    private static final Double[] RIGHT = {10.0, 15.0, 25.0, null, 40.0, null, null, 55.0, 60.0};

    // ---- parsing

    @Test public void parsesEveryConfig() throws Exception {
        double[] flat = new double[10];
        List<EqConfigs.Config> list = EqConfigs.parse(reply(
            config(1, "Config 1", false, flat, flat, -5.0, 1.0),
            config(7, "Test A", true, flat, flat, -6.0, 0.7)));
        assertEquals(2, list.size());
        EqConfigs.Config a = list.get(1);
        assertEquals(7, a.id);
        assertEquals("Test A", a.name);
        assertTrue(a.independent);
        assertEquals(-6.0, a.eqGainLeft, 1e-9);     // volume -60 -> -6.0 dB
        assertEquals(-6.0, a.eqGainRight, 1e-9);
        assertEquals(10, a.left.length);
        assertEquals(31.5, a.left[0].fc, 1e-9);
        assertEquals(6, a.left[0].type);
        assertTrue(a.eqOnLeft);
        assertFalse(list.get(0).independent);
    }

    @Test public void badReplyGivesNull() {
        assertNull(EqConfigs.parse("not json"));
        assertNull(EqConfigs.parse("{\"status\":\"805\"}"));
    }

    @Test public void findByNameIgnoresCaseAndSpaces() throws Exception {
        double[] flat = new double[10];
        List<EqConfigs.Config> list = EqConfigs.parse(reply(config(3, "  EverEQ test ", true, flat, flat, -5, 1)));
        assertEquals(3, EqConfigs.find(list, "evereq TEST").id);
        assertNull(EqConfigs.find(list, "Audiogram 50%"));
    }

    // ---- the check (S5)

    @Test public void exactEntryMatches() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "EverEQ test", true, r.left, r.right, r.start, 0.7))).get(0);
        Check.Report rep = Check.compare(r, c);
        assertTrue(rep.allMatch());
        assertEquals(0, rep.problems());
    }

    /** A common entry slip, made-up numbers: the R row is missing the bass lift. */
    @Test public void missingBassOnTheRightRowIsNamed() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "EverEQ test", true, r.left, r.right, r.start, 0.7))).get(0);
        c.right[1] = new EqConfigs.PBand(63, 0, 1.0, 6, false);    // left at 0, Q 1
        c.right[2] = new EqConfigs.PBand(125, 0, 1.0, 6, false);
        Check.Report rep = Check.compare(r, c);
        assertFalse(rep.allMatch());
        assertEquals(2, rep.problems());
        String text = rep.text();
        assertTrue(text, text.contains("R row"));
        assertTrue(text, text.contains("63 Hz"));
        assertTrue(text, text.contains("125 Hz"));
        assertTrue(text, text.contains("8 of 10"));
    }

    /** B14 (device test 12/14): a config on another band layout is one plain line per row, not ten details. */
    @Test public void otherBandLayoutIsOneLine() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        double[] other = {89, 250, 500, 1000, 1500, 2000, 3000, 4000, 6000, 8000};   // beta.1-2's layout
        for (int i = 0; i < 10; i++) {
            c.left[i] = new EqConfigs.PBand(other[i], 2.0, 1.4, 6, false);
            c.right[i] = new EqConfigs.PBand(other[i], 2.0, 1.4, 6, false);
        }
        Check.Report rep = Check.compare(r, c);
        assertFalse(rep.allMatch());
        for (Check.Line l : rep.lines) {
            if (!l.text.startsWith("L row") && !l.text.startsWith("R row")) continue;
            assertEquals(l.text, 1, l.details.size());
            assertTrue(l.details.get(0), l.details.get(0).contains("other frequencies"));
            assertTrue(l.details.get(0), l.details.get(0).contains("31.5 Hz"));
        }
    }

    /** B14: many differences on the right layout: the first 3, then "and N more". */
    @Test public void manyDifferencesAreCapped() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        for (int i = 0; i < 10; i++) c.left[i] = new EqConfigs.PBand(c.left[i].fc, c.left[i].gain + 1.5, c.left[i].q, 6, false);
        Check.Line row = null;
        for (Check.Line l : Check.compare(r, c).lines) if (l.text.startsWith("L row")) row = l;
        assertEquals(4, row.details.size());
        assertEquals("and 7 more", row.details.get(3));
    }

    /** B10 (device test 12/14): only the Q differs, so the line says only that. */
    @Test public void qOnlyDifferenceIsSaidPlainly() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        // two point bands that carry gain (a flat band's Q doesn't matter, so it's never flagged)
        int qi = -1, fi = -1;
        for (int i = 3; i < 9; i++) if (r.left[i].gain > 0.05) { if (qi < 0) qi = i; else if (fi < 0) fi = i; }   // the hearing bands
        EqConfigs.PBand b = c.left[qi];
        String name = Check.hz(b.fc);
        c.left[qi] = new EqConfigs.PBand(b.fc, b.gain, 0.7, 6, false);
        String t = Check.compare(r, c).text();
        assertTrue(t, t.contains(name + ": Q 0.7, expected " + Check.q(r.left[qi].q)));
        assertFalse(t, t.contains(name + ": the player has"));
        // frequency only
        c.left[qi] = b;
        EqConfigs.PBand f = c.left[fi];
        c.left[fi] = new EqConfigs.PBand(f.fc * 1.1, f.gain, f.q, 6, false);
        t = Check.compare(r, c).text();
        assertTrue(t, t.contains(Check.hz(f.fc) + ": set to " + Check.hz(f.fc * 1.1)));
    }

    @Test public void flatBandsIgnoreFrequencyAndQ() throws Exception {
        // a band at 0 dB does nothing, whatever its frequency or Q
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 0);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 1))).get(0);
        c.left[0] = new EqConfigs.PBand(32, 0, 2.0, 6, false);
        assertTrue(Check.compare(r, c).allMatch());
    }

    @Test public void eqGainBelowStartIsFineAboveIsFlagged() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        double low = r.start - 1;   // one more dB off after a HOT check: fine
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, low, 0.7))).get(0);
        Check.Report rep = Check.compare(r, c);
        assertTrue(rep.text(), rep.allMatch());
        assertTrue(rep.text(), rep.text().contains("HOT"));
        EqConfigs.Config hot = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start + 2, 0.7))).get(0);
        assertFalse(Check.compare(r, hot).allMatch());
        EqConfigs.Config above = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, 3.0, 0.7))).get(0);
        assertTrue(Check.compare(r, above).text().contains("above 0"));
    }

    @Test public void rowsWithDifferentEqGainAreFlagged() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        c.eqGainRight = r.start - 2;
        Check.Report rep = Check.compare(r, c);
        assertFalse(rep.allMatch());
        assertTrue(rep.text(), rep.text().contains("balance"));
    }

    @Test public void parametricOffAndIndependentOffAreNamed() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", false, r.left, r.right, r.start, 0.7))).get(0);
        Check.Report rep = Check.compare(r, c);
        assertFalse(rep.allMatch());
        assertTrue(rep.text(), rep.text().contains("Independent EQ"));
        c.independent = true; c.eqOnLeft = false; c.eqOnRight = true;
        assertTrue(Check.compare(r, c).text().contains("Parametric EQ is off"));
    }

    @Test public void averageResultChecksOneRowWhenNotIndependent() throws Exception {
        Audiogram.Result r = Audiogram.average(LEFT, RIGHT, 50, 10, 3);
        double[] flat = new double[10];
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", false, r.left, flat, r.start, 0.7))).get(0);
        assertTrue(Check.compare(r, c).text(), Check.compare(r, c).allMatch());
    }

    @Test public void graphicEqOnIsAWarning() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        c.graphicOn = true;
        Check.Report rep = Check.compare(r, c);
        assertTrue(rep.text().contains("Graphic EQ"));
    }

    @Test public void wrongTypeOrBypassIsAMismatch() throws Exception {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        EqConfigs.Config c = EqConfigs.parse(reply(config(5, "x", true, r.left, r.right, r.start, 0.7))).get(0);
        EqConfigs.PBand b = c.left[7];
        c.left[7] = new EqConfigs.PBand(b.fc, b.gain, b.q, 0, false);
        c.right[7] = new EqConfigs.PBand(b.fc, r.right[7].gain, b.q, 6, true);
        Check.Report rep = Check.compare(r, c);
        assertEquals(2, rep.problems());
        assertTrue(rep.text(), rep.text().contains("Peak"));
        assertTrue(rep.text(), rep.text().contains("bypass"));
    }
}
