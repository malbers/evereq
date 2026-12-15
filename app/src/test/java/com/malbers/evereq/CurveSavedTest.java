package com.malbers.evereq;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CurveSavedTest {
    @Test public void peakHasItsGainAtTheCentreAndNothingFarAway() {
        assertEquals(6.0, Curve.peak(1000, 1000, 6, 1.4), 0.01);
        assertEquals(-4.0, Curve.peak(2000, 2000, -4, 1.4), 0.01);
        assertEquals(0, Curve.peak(20, 8000, 10, 1.4), 0.05);
        assertEquals(0, Curve.peak(1000, 1000, 0, 1.4), 1e-9);
        assertTrue(Curve.peak(700, 1000, 6, 1.4) > 1 && Curve.peak(700, 1000, 6, 1.4) < 6);
    }

    @Test public void rowSumsItsBands() {
        Audiogram.Result r = Audiogram.average(new Double[9], new Double[9], 100, 10, 3);   // bass lift only
        assertTrue(Curve.row(89, r.left) > 4.5);
        assertEquals(0, Curve.row(8000, r.left), 0.1);
        double[] f = Curve.freqs(5);
        assertEquals(20, f[0], 1e-9);
        assertEquals(20000, f[4], 1e-6);
    }

    @Test public void savedEntryRoundTrips() {
        Double[] ear = {10.0, null, 25.0, 30.0, 40.0, null, 50.0, 60.0, 120.0};
        assertEquals("10,,25,30,40,,50,60,120", Saved.encode(ear));
        assertArrayEquals(ear, Saved.decode("10,,25,30,40,,50,60,120"));
        assertTrue(Saved.any(ear));
        assertFalse(Saved.any(new Double[9]));
    }

    /** beta.1-1 saved six values: they land on 250, 500, 1k, 2k, 4k, 8k; 1.5k, 3k, 6k stay empty. */
    @Test public void oldSixValueEntryMovesToTheOctavePoints() {
        Double[] d = Saved.decode("40,45,40,30,30,75");
        assertArrayEquals(new Double[]{40.0, 45.0, 40.0, null, 30.0, null, 30.0, null, 75.0}, d);
    }

    @Test public void savedEntryRefusesJunk() {
        Double[] d = Saved.decode("x,500,-50, 15 ,,,,,");
        assertNull(d[0]);
        assertNull(d[1]);
        assertNull(d[2]);
        assertEquals(15.0, d[3], 1e-9);
        assertEquals(9, Saved.decode(null).length);
    }
}
