package com.malbers.evereq;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** 1.0.5 (experimental): the tinnitus notch or boost, with MADE-UP audiograms and pitches only. */
public class TinnitusTest {
    private static final double E = 1e-9;
    private static final Double[] NONE = new Double[9];
    /** Mild: room for a boost. Steep: the correction is already at the +10 limit up high. */
    private static final Double[] MILD = {10.0, 10.0, 15.0, 20.0, 25.0, 30.0, 30.0, 30.0, 30.0};
    private static final Double[] STEEP = {10.0, 15.0, 20.0, 25.0, 40.0, 60.0, 70.0, 75.0, 80.0};

    private static Audiogram.Result calc(Double[] ear, boolean perEar, double bass, int mode, Integer l, Integer r) {
        return Audiogram.calculate(ear, ear, perEar, 50, 10, bass, new Tinnitus(mode, l, r));
    }

    @Test public void offOrNoPitchIsExactlyTheOldResult() {
        Audiogram.Result old = Audiogram.perEar(MILD, STEEP, 50, 10, 3);
        for (Tinnitus t : new Tinnitus[]{Tinnitus.NONE, new Tinnitus(Tinnitus.OFF, 6000, 6000), new Tinnitus(Tinnitus.NOTCH, null, null)}) {
            Audiogram.Result r = Audiogram.calculate(MILD, STEEP, true, 50, 10, 3, t);
            assertFalse(t.on());
            assertArrayEquals(old.left, r.left);
            assertArrayEquals(old.right, r.right);
            assertEquals(old.start, r.start, E);
            assertEquals(old.clipSafe, r.clipSafe, E);
            assertEquals("Audiogram 50%", Guide.configName(r));
        }
    }

    @Test public void notchTakesTheSpareBandOnly() {
        Audiogram.Result old = Audiogram.perEar(MILD, MILD, 50, 10, 3), r = calc(MILD, true, 3, Tinnitus.NOTCH, 6000, 4000);
        assertEquals(new Audiogram.Band(6000, -15, 2.9, -15), r.left[0]);
        assertEquals(new Audiogram.Band(4000, -15, 2.9, -15), r.right[0]);
        for (int i = 1; i < 10; i++) { assertEquals(old.left[i], r.left[i]); assertEquals(old.right[i], r.right[i]); }
        assertEquals("the pitch drops by 15 dB", Curve.row(6000, old.left) - 15, Curve.row(6000, r.left), 1e-6);
        assertEquals("same loudness as without it", old.start, r.start, E);
    }

    /** Half an octave between the points where half the cut (7.5 dB) is left. */
    @Test public void notchIsHalfAnOctaveWide() {
        double lo = 0, hi = 0;
        for (double f = 2000; f < 8000; f += 1) {
            boolean in = Curve.peak(f, 4000, -15, Tinnitus.Q) <= -7.5;
            if (in && lo == 0) lo = f;
            if (in) hi = f;
        }
        assertEquals(0.5, Math.log(hi / lo) / Math.log(2), 0.04);
    }

    @Test public void oneEarLeavesTheOtherAlone() {
        Audiogram.Result r = calc(MILD, true, 3, Tinnitus.NOTCH, null, 8000);
        assertEquals(31.5, r.left[0].fc, E);
        assertEquals(0, r.left[0].gain, E);
        assertEquals(8000, r.right[0].fc, E);
        assertEquals("Audiogram 50% notch 8k R", Guide.configName(r));
    }

    @Test public void averagedUsesOnePitchOnBothRows() {
        Audiogram.Result r = calc(MILD, false, 3, Tinnitus.NOTCH, null, 3250);
        assertEquals(3250, r.left[0].fc, E);
        assertEquals(r.left[0], r.right[0]);
        assertEquals("Audiogram 50% notch 3.25k", Guide.configName(r));
    }

    @Test public void boostStaysInsideTheLimit() {
        for (Double[] ear : new Double[][]{MILD, STEEP, NONE})
            for (int p = 1000; p <= 16000; p += 250) {
                Audiogram.Result base = calc(ear, true, 0, Tinnitus.OFF, null, null), r = calc(ear, true, 0, Tinnitus.BOOST, p, p);
                double g = r.left[0].gain;
                assertTrue(p + ": " + g, g >= 0 && g <= 4);
                if (g > 0) assertTrue("at " + p, Curve.row(p, r.left) <= 10 + 1e-6);
                double before = Math.max(0, Audiogram.curvePeak(base.left)), after = Math.max(0, Audiogram.curvePeak(r.left));
                assertTrue("clip-safe really is, at " + p, r.clipSafe + after <= 0.01);
                assertTrue("no nearer clipping than before, at " + p, r.start + after <= Math.max(0, base.start + before) + 0.01);
                assertTrue(r.clipSafe <= r.start && r.start <= 0);
            }
    }

    @Test public void noRoomForABoostIsSaidAndLeftFlat() {
        Audiogram.Result r = calc(STEEP, true, 3, Tinnitus.BOOST, 4000, 4000);
        assertEquals(0, r.left[0].gain, E);
        assertEquals(31.5, r.left[0].fc, E);
        assertTrue(Tinnitus.held(r));
        assertEquals("Audiogram 50%", Guide.configName(r));
        assertFalse(Tinnitus.held(calc(MILD, true, 3, Tinnitus.BOOST, 4000, null)));
    }

    /** No audiogram: only the filter is heard (no bass lift), and a pure cut needs no EQ GAIN. */
    @Test public void worksWithoutAnAudiogram() {
        Audiogram.Result n = calc(NONE, true, 3, Tinnitus.NOTCH, 6000, 6000);
        for (int i = 1; i < 10; i++) assertEquals(0, n.left[i].gain, E);
        assertEquals(0, n.start, E);
        assertEquals(0, n.clipSafe, E);
        assertEquals("Tinnitus notch 6k", Guide.configName(n));
        Audiogram.Result b = calc(NONE, true, 3, Tinnitus.BOOST, 6000, 4500);
        assertEquals(4, b.left[0].gain, E);
        assertEquals(-4, b.start, E);
        assertEquals(-5, b.clipSafe, E);
        assertEquals("Tinnitus boost 6k/4.5k", Guide.configName(b));
    }

    @Test public void pitchStepsStayInRange() {
        assertEquals(6000, (int) Tinnitus.step(null, 1));
        assertEquals(4000, (int) Tinnitus.step(4500, -1));
        assertEquals(3750, (int) Tinnitus.step(4000, -1));
        assertEquals(4000, (int) Tinnitus.step(3750, 1));
        assertEquals(4500, (int) Tinnitus.step(4000, 1));
        assertEquals(1000, (int) Tinnitus.step(1000, -1));
        assertEquals(12500, (int) Tinnitus.step(12000, 1));
        assertEquals(16000, (int) Tinnitus.step(16000, 1));
        assertNull("nothing stored = none", new Tinnitus(1, 0, 50000).left);
        assertNull("out of range = none", new Tinnitus(1, 0, 50000).right);
        assertEquals(Tinnitus.OFF, new Tinnitus(7, 0, 0).mode);
    }

    /** 16 kHz is the player's limit and also the flat band 10's own place: the filter is still band 1, once. */
    @Test public void topOfTheRangeWorks() {
        Audiogram.Result r = calc(MILD, true, 3, Tinnitus.NOTCH, 16000, 16000);
        assertEquals(16000, r.left[0].fc, E);
        assertEquals(0, r.left[9].gain, E);
        assertEquals("Audiogram 50% notch 16k", Guide.configName(r));
        assertTrue(Curve.row(16000, r.left) < -10);
    }

    @Test public void everyTextNamesTheMovedBand() {
        Audiogram.Result r = calc(MILD, true, 3, Tinnitus.NOTCH, 6000, 4000);
        String qr = Guide.qrText(r), page = PhoneLink.page(r), steps = String.join("\n", Guide.steps(r));
        for (String s : new String[]{qr, page, steps}) {
            assertTrue(s, s.contains("6 kHz on the L row, 4 kHz on the R row"));
            assertFalse(s, s.toLowerCase().contains("leave each"));
        }
        assertTrue(qr, qr.contains("1. 6 kHz  -15.0 dB  Q 2.9"));
        assertTrue(qr, qr.contains("Not a treatment"));
        assertTrue(page, page.contains("Not a treatment"));
        assertFalse("ASCII only on the phone", qr.contains("−"));
    }

    /** What is written reads back as a match; a band left at 31.5 Hz is named. */
    @Test public void writtenThenChecked() throws Exception {
        Audiogram.Result r = calc(MILD, true, 3, Tinnitus.NOTCH, 6000, 4000);
        JSONObject c = EqWrite.fill(blank(), r);
        JSONObject b = c.getJSONArray("audioTunningEQList").getJSONObject(0);
        assertEquals(6000, b.getDouble("fc"), E);
        assertEquals(-15, b.getDouble("gain"), E);
        assertEquals(2.9, b.getDouble("q"), E);
        assertEquals(6, b.getInt("type"));
        Check.Report good = Check.compare(r, parsed(c));
        assertTrue(good.text(), good.allMatch());
        b.put("fc", 31.5);
        Check.Report bad = Check.compare(r, parsed(c));
        assertEquals(1, bad.problems());
        assertTrue(bad.text(), bad.text().contains("31.5 Hz, expected 6 kHz"));
    }

    private static EqConfigs.Config parsed(JSONObject c) throws Exception {
        return EqConfigs.parse(EqConfigsTest.reply(c)).get(0);
    }

    private static JSONObject blank() throws Exception {
        JSONObject c = new JSONObject().put("id", 17).put("name", "x").put("isDSP", false).put("type", 1)
            .put("settingType", 0).put("enableEQ", false).put("enableEQRight", false).put("eqType", 0);
        for (String row : new String[]{"audioTunningEQList", "audioTunningEQListRight"}) {
            JSONArray a = new JSONArray();
            for (double fc : Audiogram.A6_BANDS)
                a.put(new JSONObject().put("bw", 0).put("bypass", false).put("fc", fc).put("gain", 0).put("q", 1)
                    .put("type", 6).put("volume", -50));
            c.put(row, a);
        }
        return c;
    }
}
