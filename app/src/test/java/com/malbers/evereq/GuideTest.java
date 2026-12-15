package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** S4 guided entry and the band list (phone page, saved file), with MADE-UP audiograms only. */
public class GuideTest {
    private static final Double[] LEFT = {10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 70.0};
    private static final Double[] RIGHT = {10.0, 15.0, 25.0, null, 40.0, null, null, 55.0, 60.0};

    private static int count(String s, String what) {
        int n = 0, i = 0;
        while ((i = s.indexOf(what, i)) >= 0) { n++; i += what.length(); }
        return n;
    }

    @Test public void perEarCarriesTwentyBands() {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        String t = Guide.qrText(r);
        assertEquals(20, count(t, " dB  Q "));
        assertTrue(t, t.contains("L row"));
        assertTrue(t, t.contains("R row"));
        assertTrue(t, t.contains("Independent EQ: ON"));
        assertTrue(t, t.contains("EQ GAIN: -6.0 dB (both rows)"));
        assertTrue(t, t.contains("1. 31.5 Hz  0.0 dB  Q 1"));
        assertTrue(t, t.contains("2. 63 Hz  +3.0 dB  Q 0.7"));
        assertTrue(t, t.contains("10. 16 kHz  0.0 dB  Q 1"));
        assertTrue(t, t.contains("Not a hearing aid"));
        assertFalse("ASCII only on the phone", t.contains("−"));
    }

    @Test public void averageCarriesTenBands() {
        Audiogram.Result r = Audiogram.average(LEFT, RIGHT, 100, 10, 0);
        String t = Guide.qrText(r);
        assertEquals(10, count(t, " dB  Q "));
        assertTrue(t.contains("Independent EQ: OFF"));
        assertFalse(t.contains("R row"));
    }

    @Test public void stepsNameTheConfigAndTheGain() {
        Audiogram.Result r = Audiogram.perEar(LEFT, RIGHT, 50, 10, 3);
        assertEquals("Audiogram 50%", Guide.configName(r));
        assertEquals(6, Guide.steps(r).size());
        assertTrue(Guide.steps(r).get(0).startsWith("Scan the code"));   // 1.0.2: the QR first
        assertTrue(Guide.steps(r).get(1).contains("Audiogram 50%"));
        assertTrue(Guide.steps(r).get(3).contains("−6.0 dB"));
        assertTrue(Guide.steps(r).get(2).contains("Independent EQ on"));
        assertTrue(Guide.steps(Audiogram.average(LEFT, RIGHT, 50, 10, 3)).get(2).contains("off"));
    }
}
