package com.malbers.evereq;

import static org.junit.Assert.assertEquals;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The Java port gives what the reference Python version (method v2) gives, on 120 MADE-UP random
 * audiograms: every band (frequency, gain, Q), START, clip-safe and the filled-in notes. Fixture made by
 * scripts/make_parity_fixture.py; rerun it whenever the script changes.
 */
public class ParityTest {
    private static Double[] ear(JSONArray a) throws Exception {
        Double[] out = new Double[a.length()];
        for (int i = 0; i < a.length(); i++) out[i] = a.isNull(i) ? null : a.getDouble(i);
        return out;
    }

    private static void sameBands(String what, JSONArray want, Audiogram.Band[] got) throws Exception {
        assertEquals(what, want.length(), got.length);
        for (int i = 0; i < got.length; i++) {
            JSONArray w = want.getJSONArray(i);
            assertEquals(what + " band " + (i + 1) + " fc", w.getDouble(0), got[i].fc, 1e-9);
            assertEquals(what + " band " + (i + 1) + " gain", w.getDouble(1), got[i].gain, 1e-9);
            assertEquals(what + " band " + (i + 1) + " q", w.getDouble(2), got[i].q, 1e-9);
        }
    }

    private static List<String> notes(JSONArray a) throws Exception {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONArray n = a.getJSONArray(i);
            out.add(n.getString(0) + "|" + n.getString(1) + "|" + n.getInt(2));
        }
        return out;
    }

    private static List<String> notes(List<Audiogram.Note> ns) {
        List<String> out = new ArrayList<>();
        for (Audiogram.Note n : ns) out.add(n.ear + "|" + (n.borrowed ? "borrowed" : "between") + "|" + n.freq);
        return out;
    }

    @Test public void matchesThePythonScript() throws Exception {
        JSONArray cases;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("parity.json")) {
            cases = new JSONArray(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals(120, cases.length());
        for (int n = 0; n < cases.length(); n++) {
            JSONObject c = cases.getJSONObject(n);
            Double[] l = ear(c.getJSONArray("left")), r = ear(c.getJSONArray("right"));
            int strength = c.getInt("strength");
            double bass = c.getDouble("bass"), cap = c.getDouble("cap");
            String id = "case " + n;

            Audiogram.Result a = Audiogram.average(l, r, strength, cap, bass);
            JSONObject av = c.getJSONObject("average");
            sameBands(id + " average", av.getJSONArray("bands"), a.left);
            assertEquals(id + " average start", av.getDouble("start"), a.start, 1e-9);
            assertEquals(id + " average safe", av.getDouble("safe"), a.clipSafe, 1e-9);
            assertEquals(id + " average notes", notes(av.getJSONArray("notes")), notes(a.notes));

            Audiogram.Result p = Audiogram.perEar(l, r, strength, cap, bass);
            JSONObject pe = c.getJSONObject("perEar");
            sameBands(id + " L", pe.getJSONArray("L"), p.left);
            sameBands(id + " R", pe.getJSONArray("R"), p.right);
            assertEquals(id + " per-ear start", pe.getDouble("start"), p.start, 1e-9);
            assertEquals(id + " per-ear safe", pe.getDouble("safe"), p.clipSafe, 1e-9);
            assertEquals(id + " per-ear notes", notes(pe.getJSONArray("notes")), notes(p.notes));
        }
    }
}
