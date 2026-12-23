package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

/** 1.0.4 headphone lookup (AutoEq): the index, the search, and one profile turned into a config. Real AutoEq text. */
public class AutoEqTest {

    /** results/INDEX.md rows as AutoEq writes them (2026-12-18), incl. a non-over-ear row and one with a target in parentheses. */
    private static final String INDEX = "# Index\n\nThis is a list of all equalization profiles.\n\n"
        + "- [1Custom SA02](./crinacle/711%20in-ear/1Custom%20SA02) by crinacle on 711\n"
        + "- [Focal Clear (Focal Clear Mg earpads)](./crinacle/GRAS%2043AG-7%20over-ear/Focal%20Clear%20(Focal%20Clear%20Mg%20earpads)) by crinacle on GRAS 43AG-7\n"
        + "- [Focal Clear Mg](./oratory1990/over-ear/Focal%20Clear%20Mg) by oratory1990\n"
        + "- [Focal Clear Mg](./crinacle/GRAS%2043AG-7%20over-ear/Focal%20Clear%20Mg) by crinacle on GRAS 43AG-7\n"
        + "- [Focal Clear Mg](./Kuulokenurkka/over-ear/Focal%20Clear%20Mg) by Kuulokenurkka\n"
        + "- [Focal Clear Mg](./Rtings/HMS%20II.3%20over-ear/Focal%20Clear%20Mg) by Rtings on HMS II.3\n"
        + "- [Focal Clear MG Professional](./Super%20Review/over-ear/Focal%20Clear%20MG%20Professional) by Super Review\n"
        + "- [Sennheiser HD 650](./oratory1990/over-ear/Sennheiser%20HD%20650) by oratory1990\n"
        + "- [Apple AirPods](./Rtings/earbud/Apple%20AirPods) by Rtings\n";

    /** The oratory1990 Focal Clear Mg profile, byte for byte as AutoEq has it. */
    private static final String CLEAR_MG = "Preamp: -6.8 dB\n"
        + "Filter 1: ON LSC Fc 105 Hz Gain 5.9 dB Q 0.70\n"
        + "Filter 2: ON PK Fc 8641 Hz Gain 6.3 dB Q 1.17\n"
        + "Filter 3: ON PK Fc 1198 Hz Gain -4.0 dB Q 1.73\n"
        + "Filter 4: ON PK Fc 94 Hz Gain -4.2 dB Q 0.30\n"
        + "Filter 5: ON PK Fc 4530 Hz Gain 5.5 dB Q 3.15\n"
        + "Filter 6: ON HSC Fc 10000 Hz Gain -3.4 dB Q 0.70\n"
        + "Filter 7: ON PK Fc 2223 Hz Gain 1.7 dB Q 4.29\n"
        + "Filter 8: ON PK Fc 3196 Hz Gain -1.7 dB Q 3.02\n"
        + "Filter 9: ON PK Fc 7343 Hz Gain 1.5 dB Q 5.95\n"
        + "Filter 10: ON PK Fc 3986 Hz Gain 1.4 dB Q 6.00\n";

    @Test public void indexKeepsOverEarOnly() {
        List<AutoEq.Entry> all = AutoEq.parseIndex(INDEX);
        assertEquals(7, all.size());   // the in-ear and the earbud rows are out
        AutoEq.Entry e = all.get(3);
        assertEquals("Kuulokenurkka", e.source);
        assertEquals(null, e.rig);
        assertEquals("oratory1990", all.get(1).label());
        assertEquals("crinacle on GRAS 43AG-7", all.get(2).label());
        assertEquals("Rtings on HMS II.3", all.get(4).label());
    }

    @Test public void profileUrlIsTheIndexFolderPlusTheFile() {
        List<AutoEq.Entry> all = AutoEq.parseIndex(INDEX);
        assertEquals(AutoEq.RAW + "oratory1990/over-ear/Focal%20Clear%20Mg/Focal%20Clear%20Mg%20ParametricEQ.txt", all.get(1).url());
        assertEquals(AutoEq.RAW + "Rtings/HMS%20II.3%20over-ear/Focal%20Clear%20Mg/Focal%20Clear%20Mg%20ParametricEQ.txt", all.get(4).url());
        // a name with brackets in it keeps them
        assertEquals(AutoEq.RAW + "crinacle/GRAS%2043AG-7%20over-ear/Focal%20Clear%20(Focal%20Clear%20Mg%20earpads)/"
            + "Focal%20Clear%20(Focal%20Clear%20Mg%20earpads)%20ParametricEQ.txt", all.get(0).url());
    }

    @Test public void searchFindsOneLinePerNameAndRanksTheClosest() {
        List<AutoEq.Entry> all = AutoEq.parseIndex(INDEX);
        List<String> r = AutoEq.search(all, "focal clear mg", 20);
        assertEquals(3, r.size());   // four sources of "Focal Clear Mg" are ONE line
        assertEquals("Focal Clear Mg", r.get(0));
        assertTrue(r.contains("Focal Clear MG Professional"));
        assertEquals("words in any order, any case", 3, AutoEq.search(all, "MG  CLEAR", 20).size());
        assertEquals("hd650 finds HD 650", 1, AutoEq.search(all, "hd650", 20).size());
        assertEquals(1, AutoEq.search(all, "hd 650", 20).size());
        assertTrue(AutoEq.search(all, "", 20).isEmpty());
        assertTrue(AutoEq.search(all, "nothing like this", 20).isEmpty());
        assertEquals("capped", 1, AutoEq.search(all, "focal", 1).size());
    }

    @Test public void spacelessMatchMustStartAtAWord() {
        // Device test 2026-12-18: "hd50" listed "Denon AH-D5000" (found across "ah|d5000") ahead of the Sennheiser HD 505.
        String idx = "- [Denon AH-D5000](./oratory1990/over-ear/Denon%20AH-D5000) by oratory1990\n"
            + "- [Sennheiser HD 505](./oratory1990/over-ear/Sennheiser%20HD%20505) by oratory1990\n"
            + "- [Sennheiser HD 650](./oratory1990/over-ear/Sennheiser%20HD%20650) by oratory1990\n";
        List<AutoEq.Entry> all = AutoEq.parseIndex(idx);
        List<String> r = AutoEq.search(all, "hd50", 20);
        assertEquals(1, r.size());
        assertEquals("Sennheiser HD 505", r.get(0));
        assertEquals("hd650 still finds HD 650", 1, AutoEq.search(all, "hd650", 20).size());
        assertEquals("a word inside a name still matches", 1, AutoEq.search(all, "d5000", 20).size());
        assertEquals("sennheiserhd", 2, AutoEq.search(all, "sennheiserhd", 20).size());
    }

    @Test public void profilesForOneNameAreEverySource() {
        List<AutoEq.Entry> p = AutoEq.profiles(AutoEq.parseIndex(INDEX), "Focal Clear Mg");
        assertEquals(4, p.size());
        assertEquals("oratory1990", p.get(0).label());
        assertEquals("Focal Clear Mg (oratory1990)", AutoEq.configName(p.get(0)));
    }

    @Test public void clearMgProfileBecomesTenBandsOnBothRows() throws Exception {
        ImportSources.Item it = AutoEq.item(CLEAR_MG, "Focal Clear Mg (oratory1990)");
        assertTrue(it.overlay);
        for (String row : new String[]{"audioTunningEQList", "audioTunningEQListRight"}) {
            JSONArray a = it.raw.getJSONArray(row);
            assertEquals(10, a.length());
            double last = 0;
            for (int i = 0; i < 10; i++) {
                JSONObject b = a.getJSONObject(i);
                assertTrue("sorted by frequency", b.getDouble("fc") >= last);
                last = b.getDouble("fc");
                assertEquals("EQ GAIN is the pre-amp x 10 on every band", -68, b.getInt("volume"));
                assertFalse(b.getBoolean("bypass"));
            }
            JSONObject low = a.getJSONObject(1);   // 94 Hz peak, then 105 Hz shelf
            assertEquals(94.0, a.getJSONObject(0).getDouble("fc"), 0);
            assertEquals(105.0, low.getDouble("fc"), 0);
            assertEquals(EqConfigs.PEAK + 1, low.getInt("type"));   // LSC = low shelf = 7
            assertEquals(5.9, low.getDouble("gain"), 0.0001);
            assertEquals(0.7, low.getDouble("q"), 0.0001);
            JSONObject high = a.getJSONObject(9);
            assertEquals(10000.0, high.getDouble("fc"), 0);
            assertEquals(8, high.getInt("type"));   // HSC = high shelf
            assertEquals(-3.4, high.getDouble("gain"), 0.0001);
        }
        EqConfigs.Config c = it.parsed;
        assertEquals(-6.8, c.eqGainLeft, 0.0001);
        assertEquals(-6.8, c.eqGainRight, 0.0001);
        assertTrue(c.eqOnLeft && c.eqOnRight);
        assertFalse(c.independent);
    }

    @Test public void aShorterProfileIsPaddedWithFlatBands() throws Exception {
        ImportSources.Item it = AutoEq.item("Preamp: -2.0 dB\nFilter 1: ON PK Fc 1000 Hz Gain 3.0 dB Q 1.00\n"
            + "Filter 2: ON PK Fc 20 Hz Gain 2.0 dB Q 1.00\nFilter 3: OFF PK Fc 3000 Hz Gain 9.0 dB Q 1.00\n", "x");
        JSONArray a = it.raw.getJSONArray("audioTunningEQList");
        assertEquals(10, a.length());
        int flat = 0;
        for (int i = 0; i < 10; i++) if (a.getJSONObject(i).getDouble("gain") == 0) flat++;
        assertEquals("the OFF filter is not written; 8 flat pads", 8, flat);
        assertEquals("20 Hz clamps to the player's 31.5", 31.5, a.getJSONObject(0).getDouble("fc"), 0);
    }

    @Test public void aProfileThePlayerCannotHoldIsRefusedInPlainWords() {
        StringBuilder eleven = new StringBuilder("Preamp: -3.0 dB\n");
        for (int i = 1; i <= 11; i++) eleven.append("Filter ").append(i).append(": ON PK Fc ").append(100 * i).append(" Hz Gain 1.0 dB Q 1.00\n");
        refuse(eleven.toString(), "11 filters");
        refuse("Preamp: -3.0 dB\nFilter 1: ON LPQ Fc 100 Hz Gain 1.0 dB Q 1.00\n", "LPQ");
        refuse("Preamp: -3.0 dB\nFilter 1: ON PK Fc 100 Hz Gain 16.5 dB Q 1.00\n", "15 dB");
        refuse("Preamp: -31.0 dB\nFilter 1: ON PK Fc 100 Hz Gain 1.0 dB Q 1.00\n", "-30");
        refuse("<html>not found</html>", "isn't an AutoEq profile");
        refuse(null, "isn't an AutoEq profile");
    }

    @Test public void aPositivePreampNeverRaisesEqGain() throws Exception {
        ImportSources.Item it = AutoEq.item("Preamp: 1.5 dB\nFilter 1: ON PK Fc 1000 Hz Gain -3.0 dB Q 1.00\n", "x");
        assertEquals(0.0, it.parsed.eqGainLeft, 0);
    }

    @Test public void overlayKeepsTheBlankConfigsOwnFields() throws Exception {
        JSONObject blank = new JSONObject().put("id", 19).put("name", "Focal Clear Mg (oratory1990)").put("type", 1).put("isDSP", true)
            .put("createTime", 1800000000000L).put("loudness", 3).put("enableFir", false).put("settingType", 1);
        for (String row : new String[]{"audioTunningEQList", "audioTunningEQListRight"}) {
            JSONArray a = new JSONArray();
            for (int i = 0; i < 10; i++) a.put(new JSONObject().put("bw", 0).put("fc", 100).put("gain", 0).put("q", 1).put("type", 6)
                .put("bypass", true).put("volume", 0).put("playerOwnField", "keep"));
            blank.put(row, a);
        }
        ImportSources.Item it = AutoEq.item(CLEAR_MG, "Focal Clear Mg (oratory1990)");
        JSONObject c = EqWrite.overlay(blank, it.raw).config;
        assertEquals(19, c.getInt("id"));
        assertEquals(1800000000000L, c.getLong("createTime"));
        assertEquals(3, c.getInt("loudness"));
        assertFalse(c.getBoolean("isDSP"));
        assertEquals("a per-ear blank goes back to one curve on both rows", 0, c.getInt("settingType"));
        assertTrue(c.getBoolean("enableEQ") && c.getBoolean("enableEQRight"));
        JSONObject b = c.getJSONArray("audioTunningEQListRight").getJSONObject(1);
        assertEquals(105.0, b.getDouble("fc"), 0);
        assertFalse("every band is switched on", b.getBoolean("bypass"));
        assertEquals(-68, b.getInt("volume"));
        assertEquals("the player's own band fields stay", "keep", b.getString("playerOwnField"));
        assertEquals(0, EqWrite.compareCopy(c, c).size());
        assertEquals("source untouched", 105.0, it.raw.getJSONArray("audioTunningEQList").getJSONObject(1).getDouble("fc"), 0);
    }

    private static void refuse(String text, String mention) {
        try {
            AutoEq.item(text, "x");
            fail("should refuse: " + mention);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(mention));
        }
    }
}
