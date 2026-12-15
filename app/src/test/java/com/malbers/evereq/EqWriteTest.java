package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.net.URLDecoder;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class EqWriteTest {

    /** Made-up audiogram (not anyone's): a gentle slope, a bit worse on the right. */
    private static final Double[] L = {10.0, 10.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0, 45.0};
    private static final Double[] R = {10.0, 15.0, 20.0, 25.0, 30.0, 35.0, 40.0, 45.0, 50.0};

    /** A blank config in the shape addDSPConfig returned on fw 1.6.40 (2026-12-15), trimmed. */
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

    @Test public void onlyAddAndSaveCanBeSent() {
        assertTrue(EqWrite.allowed("addDSPConfig"));
        assertTrue(EqWrite.allowed("saveDSPConfig"));
        for (String bad : new String[]{"deleteDSPConfig", "renameDSPConfig", "resetDSP", "importDSPFir", "setDSPSource",
                "setDSPPresetEQ", "getDSPConfigList", "addDSPConfig/../deleteDSPConfig", "", null})
            assertFalse(bad, EqWrite.allowed(bad));
    }

    @Test public void readOnlyClassStillRefusesWrites() {
        assertFalse(EqApi.readOnly("addDSPConfig"));
        assertFalse(EqApi.readOnly("saveDSPConfig"));
    }

    @Test public void addAsksForTheNormalKind() throws Exception {
        String u = new EqWrite("127.0.0.1").addUrl("Audiogram 50%");
        assertTrue(u, u.startsWith("http://127.0.0.1:9529/ZidooMusicControl/v2/addDSPConfig?name="));
        assertTrue(u, u.endsWith("&isDSP=false"));
    }

    /** The player decodes the name twice; after two decodes it must be exactly what was typed. */
    @Test public void nameSurvivesTheDoubleDecode() throws Exception {
        for (String name : new String[]{"Audiogram 50%", "Audiogram 100%", "Mine + bass", "Zoë's EQ", "a&b=c"}) {
            String u = new EqWrite("h").addUrl(name);
            String v = u.substring(u.indexOf("name=") + 5, u.indexOf("&isDSP"));
            assertFalse("no raw separator", v.contains("&") || v.contains("="));
            String once = URLDecoder.decode(v, "UTF-8"), twice = URLDecoder.decode(once, "UTF-8");
            assertEquals(name, twice);
        }
    }

    @Test public void saveIsEncodedOnce() throws Exception {
        JSONObject c = new JSONObject().put("name", "Audiogram 50%").put("id", 3);
        String u = new EqWrite("h").saveUrl(c);
        String v = u.substring(u.indexOf("dspConfig=") + 10);
        assertEquals(c.toString(), URLDecoder.decode(v, "UTF-8"));
    }

    @Test public void fillPerEar() throws Exception {
        Audiogram.Result r = Audiogram.perEar(L, R, 50, 10, 3);
        JSONObject c = EqWrite.fill(blank(), r);
        assertEquals(1, c.getInt("settingType"));
        assertTrue(c.getBoolean("enableEQ"));
        assertTrue(c.getBoolean("enableEQRight"));
        assertFalse(c.getBoolean("isDSP"));
        assertEquals(17, c.getInt("id"));
        int vol = (int) Math.round(r.start * 10);
        assertTrue("EQ GAIN at or below 0", vol <= 0);
        rowMatches(c.getJSONArray("audioTunningEQList"), r.left, vol);
        rowMatches(c.getJSONArray("audioTunningEQListRight"), r.right, vol);
    }

    @Test public void fillAveragedPutsOneCurveOnBothRows() throws Exception {
        Audiogram.Result r = Audiogram.average(L, R, 100, 10, 0);
        JSONObject c = EqWrite.fill(blank(), r);
        assertEquals(0, c.getInt("settingType"));
        int vol = (int) Math.round(r.start * 10);
        rowMatches(c.getJSONArray("audioTunningEQList"), r.left, vol);
        rowMatches(c.getJSONArray("audioTunningEQListRight"), r.left, vol);
    }

    @Test public void fillLeavesTheBlankAlone() throws Exception {
        JSONObject b = blank();
        String before = b.toString();
        EqWrite.fill(b, Audiogram.perEar(L, R, 50, 10, 3));
        assertEquals(before, b.toString());
    }

    /** What EverEQ writes must pass its own check when read back unchanged. */
    @Test public void writtenConfigPassesTheCheck() throws Exception {
        for (Audiogram.Result r : Arrays.asList(Audiogram.perEar(L, R, 50, 10, 3), Audiogram.perEar(L, R, 100, 10, 2),
                Audiogram.average(L, R, 50, 10, 3))) {
            JSONObject c = EqWrite.fill(blank(), r);
            List<EqConfigs.Config> l = EqConfigs.parse(new JSONObject().put("status", 200)
                .put("dspConfig", new JSONArray().put(c)).toString());
            assertNotNull(l);
            Check.Report rep = Check.compare(r, l.get(0));
            assertTrue(rep.text(), rep.allMatch());
        }
    }

    @Test public void suggestedNameAsTheGuideSaysAndFree() {
        Audiogram.Result r50 = Audiogram.perEar(L, R, 50, 10, 3), r100 = Audiogram.perEar(L, R, 100, 10, 3);
        assertEquals("Audiogram 50%", EqWrite.suggestName(r50, Collections.emptyList()));
        assertEquals("Audiogram 100%", EqWrite.suggestName(r100, Arrays.asList("My Tune", "Beta5")));
        assertEquals("Audiogram 50% 2", EqWrite.suggestName(r50, Arrays.asList("audiogram 50%")));
        assertEquals("Audiogram 50% 3", EqWrite.suggestName(r50, Arrays.asList("Audiogram 50%", "Audiogram 50% 2")));
    }

    @Test public void nameRules() {
        List<String> have = Arrays.asList("My Tune", "Audiogram 50%");
        assertNull(EqWrite.nameProblem("My new one", have));
        assertNull(EqWrite.nameProblem("  Audiogram 100%  ", have));
        assertNotNull(EqWrite.nameProblem("", have));
        assertNotNull(EqWrite.nameProblem("   ", have));
        assertNotNull(EqWrite.nameProblem(null, have));
        assertNotNull(EqWrite.nameProblem("my tune", have));
        assertNotNull(EqWrite.nameProblem("x".repeat(41), have));
        assertNull(EqWrite.nameProblem("x".repeat(40), have));
    }

    private static void rowMatches(JSONArray a, Audiogram.Band[] want, int vol) throws Exception {
        assertEquals(want.length, a.length());
        for (int i = 0; i < want.length; i++) {
            JSONObject b = a.getJSONObject(i);
            assertEquals(want[i].fc, b.getDouble("fc"), 1e-9);
            assertEquals(want[i].gain, b.getDouble("gain"), 0.05);
            assertEquals(want[i].q, b.getDouble("q"), 0.006);
            assertEquals(6, b.getInt("type"));
            assertFalse(b.getBoolean("bypass"));
            assertEquals(vol, b.getInt("volume"));
            assertTrue(b.getDouble("gain") <= 15 && b.getDouble("gain") >= -15);
        }
        if (want.length == 0) fail("empty row");
    }
}
