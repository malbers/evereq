package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

/**
 * Method v2 (9 points on the Eversolo's default bands, gains solved together), ported from the reference Python version. The same
 * MADE-UP audiograms as the script's selftest; no real hearing data anywhere in this repo.
 * Arrays follow Audiogram.FREQS: 250, 500, 1k, 1.5k, 2k, 3k, 4k, 6k, 8k Hz; null = not tested.
 */
public class AudiogramTest {
    private static final double E = 1e-9;
    private static final Double[] LEFT = {10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 70.0};
    private static final Double[] RIGHT = {10.0, 15.0, 25.0, null, 40.0, null, null, 55.0, 60.0};

    /** The Eversolo's default band frequencies, nothing moved; the tuned bass lift; 31.5 Hz and 16 kHz flat. */
    @Test public void defaultBandsAndTheTunedBassLift() {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        double[] fc = {31.5, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
        assertEquals(10, r.left.length);
        for (int i = 0; i < 10; i++) {
            assertEquals(fc[i], r.left[i].fc, E);
            assertEquals(fc[i], r.right[i].fc, E);
        }
        assertEquals(0.0, r.left[0].gain, E);
        assertEquals(0.0, r.left[9].gain, E);
        assertEquals(3.0, r.left[1].gain, E);
        assertEquals(0.7, r.left[1].q, E);
        assertEquals(3.0, r.right[2].gain, E);
        for (int i = 3; i < 9; i++) assertEquals(1.4, r.left[i].q, E);
    }

    /** The solve fits all 9 targets (1.5k, 3k, 6k through the overlap): mean miss under 1.5 dB here. */
    @Test public void solvedCurveFitsTheNineTargets() {
        Audiogram.Result r = Audiogram.average(LEFT, RIGHT, 100, 10, 0);
        double[] t = Audiogram.targets(Audiogram.fill(avg(LEFT, RIGHT), new Double[9], true, "", new java.util.ArrayList<>()), 100, 10);
        double miss = 0;
        for (int i = 0; i < 9; i++) {
            double got = 0;
            for (int k = 3; k < 9; k++) got += Curve.peak(Audiogram.FREQS[i], r.left[k].fc, r.left[k].gain, r.left[k].q);
            miss += Math.abs(got - t[i]) / 9;
        }
        assertTrue("mean miss " + miss, miss < 1.5);
        for (Audiogram.Band b : r.left) assertTrue(b.gain >= 0 && b.gain <= 10);
        assertTrue(r.clipSafe <= r.start && r.start <= 0 && r.clipSafe < 0);
    }

    private static Double[] avg(Double[] a, Double[] b) {
        Double[] o = new Double[9];
        for (int i = 0; i < 9; i++) {
            if (a[i] != null && b[i] != null) o[i] = (a[i] + b[i]) / 2;
            else o[i] = a[i] != null ? a[i] : b[i];
        }
        return o;
    }

    /** R 4k borrows L's 50; R 3k and 1.5k are filled between their own neighbours. */
    @Test public void missingPointsAreFilledAndNamed() {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 100, 10, 3);
        assertTrue(r.borrowed("R", 4000));
        assertTrue(r.between("R", 3000));
        assertTrue(r.between("R", 1500));
        assertFalse(r.borrowed("L", 4000));
        assertEquals("R 4 kHz (other ear)", r.notes.stream().filter(n -> n.borrowed).findFirst().get().toString());
    }

    /** START is v1's rule: bass 3 + 2 = 5 vs biggest treble target 10 - 4 = 6, so -6. */
    @Test public void startKeepsTheTunedRule() {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 100, 10, 3);
        assertEquals(-6.0, r.start, E);
        assertTrue(r.clipSafe <= -11.0);   // at least the biggest boost + 1
    }

    @Test public void flatAudiogramNoBassCutsNothing() {
        Double[] flat = new Double[9];
        Arrays.fill(flat, 10.0);
        Audiogram.Result r = Audiogram.average(flat, flat, 100, 10, 0);
        assertEquals(0.0, r.start, E);
        assertEquals(0.0, r.clipSafe, E);
        assertEquals("never -0.0 on screen", "0.0", Double.toString(r.start));
    }

    @Test public void untestedEverywhereIsFlat() {
        Audiogram.Result r = Audiogram.perEar(new Double[9], new Double[9], 100, 10, 0);
        for (Audiogram.Band b : r.left) assertEquals(0, b.gain, E);
        assertEquals(0.0, r.start, E);
        assertTrue(r.notes.isEmpty());
    }

    /** Hard rule: EQ GAIN is never set or suggested above 0 dB (the player allows +12). */
    @Test public void eqGainNeverAboveZero() {
        Random rnd = new Random(42);
        for (int n = 0; n < 400; n++) {
            Double[] l = new Double[9], rr = new Double[9];
            for (int i = 0; i < 9; i++) {
                l[i] = rnd.nextInt(5) == 0 ? null : (double) (rnd.nextInt(27) * 5 - 10);
                rr[i] = rnd.nextInt(5) == 0 ? null : (double) (rnd.nextInt(27) * 5 - 10);
            }
            int strength = rnd.nextBoolean() ? 50 : 100;
            double bass = new double[]{0, 2, 3}[rnd.nextInt(3)];
            for (Audiogram.Result r : new Audiogram.Result[]{
                    Audiogram.average(l, rr, strength, 10, bass), Audiogram.perEar(l, rr, strength, 10, bass)}) {
                assertTrue(r.start <= 0);
                assertTrue(r.clipSafe <= r.start);
                assertTrue(r.clipSafe >= Audiogram.EQ_GAIN_MIN);
                for (Audiogram.Band b : r.left) assertTrue(b.gain >= 0 && b.gain <= 10);
                for (Audiogram.Band b : r.right) assertTrue(b.gain >= 0 && b.gain <= 10);
            }
        }
    }

    @Test public void inputLimits() {
        assertTrue(Audiogram.validThreshold(-10));
        assertTrue(Audiogram.validThreshold(120));
        assertFalse(Audiogram.validThreshold(-15));
        assertFalse(Audiogram.validThreshold(125));
        assertEquals(120, Audiogram.step(120.0, +1), E);
        assertEquals(-10, Audiogram.step(-10.0, -1), E);
        assertEquals(25, Audiogram.step(20.0, +1), E);
        assertEquals(15, Audiogram.step(20.0, -1), E);
        assertEquals(20, Audiogram.step(null, +1), E);
    }

    @Test(expected = IllegalArgumentException.class)
    public void wrongArrayLengthRefused() {
        Audiogram.average(new Double[6], new Double[9], 100, 10, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void outOfRangeThresholdRefused() {
        Double[] bad = new Double[9];
        bad[0] = 200.0;
        Audiogram.average(bad, new Double[9], 100, 10, 0);
    }
}
