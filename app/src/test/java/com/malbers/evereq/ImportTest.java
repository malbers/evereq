package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

/** 1.0.2 Import: copying a config (EqWrite.copy / compareCopy) and finding sources (ImportSources). Made-up values. */
public class ImportTest {

    private static JSONObject config(int id, String name, double gain1k, boolean fir) throws Exception {
        JSONObject c = new JSONObject().put("id", id).put("name", name).put("isDSP", false).put("type", 1)
            .put("settingType", 1).put("enableEQ", true).put("enableEQRight", true).put("createTime", 1700000000000L)
            .put("enableGeq", false).put("loudness", 0).put("balance", 0).put("enableFir", fir).put("enablePeqLeftFir", fir)
            .put("eqGeqGainBeans", new JSONArray().put(new JSONObject().put("gain", 1.5)));
        for (String row : new String[]{"audioTunningEQList", "audioTunningEQListRight"}) {
            JSONArray a = new JSONArray();
            for (double fc : Audiogram.A6_BANDS)
                a.put(new JSONObject().put("bw", 0).put("bypass", false).put("fc", fc).put("gain", fc == 1000 ? gain1k : 0.0)
                    .put("q", 1.4).put("type", 6).put("volume", -60));
            c.put(row, a);
        }
        return c;
    }

    private static JSONObject blank(int id, String name) throws Exception {
        return new JSONObject().put("id", id).put("name", name).put("isDSP", false).put("createTime", 1800000000000L);
    }

    @Test public void copyKeepsTheNewIdentityAndEverySetting() throws Exception {
        JSONObject src = config(12, "Audiogram 50%", 4.5, false);
        EqWrite.Copy cp = EqWrite.copy(blank(19, "Audiogram 50% 2"), src);
        JSONObject c = cp.config;
        assertEquals(19, c.getInt("id"));
        assertEquals("Audiogram 50% 2", c.getString("name"));
        assertEquals(1800000000000L, c.getLong("createTime"));
        assertFalse(c.getBoolean("isDSP"));
        assertEquals(1, c.getInt("settingType"));
        assertEquals(src.getJSONArray("audioTunningEQList").toString(), c.getJSONArray("audioTunningEQList").toString());
        assertEquals(src.getJSONArray("eqGeqGainBeans").toString(), c.getJSONArray("eqGeqGainBeans").toString());
        assertTrue(cp.notes.isEmpty());
        assertEquals("source untouched", 12, src.getInt("id"));
    }

    /**
     * 1.0.4: copying the player's built-in first config (id 1, type 0) made a copy the EQ screen couldn't delete
     * (Gen 1, 2026-12-16). The copy is always the owner's: it takes the new config's type, or 1.
     */
    @Test public void copyOfTheBuiltInConfigIsTheOwnersAndDeletable() throws Exception {
        JSONObject builtIn = config(1, "My Tune", 0, true).put("type", 0).put("createTime", 0);
        JSONObject c = EqWrite.copy(blank(29, "My Tune 3").put("type", 1), builtIn).config;
        assertEquals(1, c.getInt("type"));
        assertEquals(29, c.getInt("id"));
        assertEquals(1, EqWrite.copy(blank(30, "My Tune 4"), builtIn).config.getInt("type"));   // blank without a type
        assertEquals("source untouched", 0, builtIn.getInt("type"));
    }

    @Test public void copyTurnsFirOffAndSaysSo() throws Exception {
        EqWrite.Copy cp = EqWrite.copy(blank(20, "x"), config(4, "Room Correction PEQ", 0, true));
        for (String k : EqWrite.FIR_SWITCHES) assertFalse(k, cp.config.optBoolean(k, false));
        assertEquals(1, cp.notes.size());
        assertTrue(cp.notes.get(0).contains("FIR"));
    }

    @Test public void compareFindsAFaithfulCopyAndADifference() throws Exception {
        JSONObject sent = EqWrite.copy(blank(19, "a"), config(12, "b", 4.5, false)).config;
        assertTrue(EqWrite.compareCopy(sent, new JSONObject(sent.toString())).isEmpty());
        JSONObject back = new JSONObject(sent.toString());
        back.getJSONArray("audioTunningEQListRight").getJSONObject(5).put("gain", 0.0);
        back.put("settingType", 0);
        List<String> d = EqWrite.compareCopy(sent, back);
        assertEquals(d.toString(), 2, d.size());
        assertTrue(d.toString(), d.get(0).startsWith("R row band 6 gain"));
        // the player writing 4.5 back as 4.50000001 is not a difference
        back = new JSONObject(sent.toString());
        back.getJSONArray("audioTunningEQList").getJSONObject(5).put("gain", 4.500001);
        assertTrue(EqWrite.compareCopy(sent, back).isEmpty());
    }

    @Test public void copiedConfigIsSentWithIsDspFalseEvenIfTheSourceWasTrue() throws Exception {
        JSONObject src = config(16, "hidden", 1, false).put("isDSP", true);
        assertFalse(EqWrite.copy(blank(21, "y"), src).config.getBoolean("isDSP"));
    }

    @Test public void freeNameAddsANumberAndStaysShort() {
        List<String> have = Arrays.asList("My Tune", "Beta5", "beta5 2");
        assertEquals("Audiogram 50%", EqWrite.freeName("Audiogram 50%", have));
        assertEquals("Beta5 3", EqWrite.freeName("Beta5", have));
        String longName = "x".repeat(60);
        assertTrue(EqWrite.freeName(longName, have).length() <= EqWrite.NAME_MAX);
        assertEquals("Imported", EqWrite.freeName("  ", have));
    }

    @Test public void itemsFromAListAOneAndABareConfig() throws Exception {
        JSONObject a = config(1, "One", 1, false), b = config(2, "Two", 2, false);
        String list = new JSONObject().put("status", 200).put("dspConfig", new JSONArray().put(a).put(new JSONObject().put("id", 3)).put(b)).toString();
        List<ImportSources.Item> l = ImportSources.items(list);
        assertEquals(2, l.size());
        assertEquals("One", l.get(0).parsed.name);
        assertEquals("Two", l.get(1).parsed.name);
        assertEquals(2, l.get(1).raw.getInt("id"));
        assertEquals(1, ImportSources.items(new JSONObject().put("dspConfig", a).toString()).size());
        assertEquals(1, ImportSources.items(a.toString()).size());
        assertTrue(ImportSources.items("not json").isEmpty());
        assertTrue(ImportSources.items(null).isEmpty());
        assertTrue(ImportSources.items("{\"status\":200}").isEmpty());
    }

    /** 1.0.3 Export tab: only the ticked configs, in the player's order; ids that aren't there are ignored. */
    @Test public void exportTakesOnlyThePickedConfigs() throws Exception {
        JSONObject a = config(1, "One", 1, false), b = config(2, "Two", 2, false), c = config(3, "Three", 3, false);
        String list = new JSONObject().put("dspConfig", new JSONArray().put(a).put(b).put(c)).toString();
        List<ImportSources.Item> all = ImportSources.items(list);
        List<ImportSources.Item> p = ImportSources.picked(all, new java.util.HashSet<>(java.util.Arrays.asList(3, 1, 99)));
        assertEquals(2, p.size());
        assertEquals("One", p.get(0).parsed.name);
        assertEquals("Three", p.get(1).parsed.name);
        assertTrue(ImportSources.picked(all, new java.util.HashSet<>()).isEmpty());
    }

    @Test public void neighboursSkipSelfAndNeedIpv4() {
        List<String> n = ImportSources.neighbours("192.168.1.208");
        assertEquals(253, n.size());
        assertFalse(n.contains("192.168.1.208"));
        assertTrue(n.contains("192.168.1.236"));
        assertTrue(n.contains("192.168.1.1") && n.contains("192.168.1.254"));
        assertTrue(ImportSources.neighbours(null).isEmpty());
        assertTrue(ImportSources.neighbours("fe80::1").isEmpty());
    }

    @Test public void typedAddresses() {
        assertTrue(ImportSources.validHost("192.168.1.236"));
        assertTrue(ImportSources.validHost(" 10.0.0.5 "));
        assertTrue(ImportSources.validHost("dmp-a6.local"));
        assertFalse(ImportSources.validHost("192.168.1.300"));
        assertFalse(ImportSources.validHost("192.168.1."));
        assertFalse(ImportSources.validHost("http://x"));
        assertFalse(ImportSources.validHost(""));
        assertFalse(ImportSources.validHost(null));
    }

    @Test public void filesNewestFirstOnlyThoseWithConfigs() throws Exception {
        File dl = Files.createTempDirectory("dl").toFile();
        File exports = new File(dl, "EverEQ/exports");
        assertTrue(exports.mkdirs());
        String list = new JSONObject().put("dspConfig", new JSONArray().put(config(1, "One", 1, false))).toString();
        File old = new File(exports, "20261214-100000.json"), recent = new File(dl, "mine.json"), junk = new File(dl, "other.json");
        Files.write(old.toPath(), list.getBytes(StandardCharsets.UTF_8));
        Files.write(recent.toPath(), list.getBytes(StandardCharsets.UTF_8));
        Files.write(junk.toPath(), "{\"hello\":1}".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dl, "notes.txt").toPath(), list.getBytes(StandardCharsets.UTF_8));
        assertTrue(old.setLastModified(1_000_000L));
        assertTrue(recent.setLastModified(2_000_000L));
        List<ImportSources.Source> s = ImportSources.fileSources(dl);
        assertEquals(2, s.size());
        assertEquals("mine.json", s.get(0).label);
        assertEquals("20261214-100000.json", s.get(1).label);
    }

    @Test public void exportNamesAreTheConfigNames() {
        assertEquals("Audiogram 50% (best) 2026-12-15.json", ImportSources.exportName("Audiogram 50% (best)", "2026-12-15"));
        assertEquals("a-b-c- d 2026-12-15.json", ImportSources.exportName("a/b:c? d", "2026-12-15"));
        assertEquals("EQ config 2026-12-15.json", ImportSources.exportName("  ", "2026-12-15"));
        assertTrue(ImportSources.exportName("x".repeat(90), "2026-12-15").length() <= 60 + 16);
    }

    @Test public void anExportFileHoldsOneConfigAndReadsBack() throws Exception {
        JSONObject c = config(12, "Audiogram 50% (best)", 4.5, false);
        List<ImportSources.Item> back = ImportSources.items(ImportSources.exportText(c));
        assertEquals(1, back.size());
        assertEquals("Audiogram 50% (best)", back.get(0).parsed.name);
        assertEquals(c.getJSONArray("audioTunningEQList").toString(), back.get(0).raw.getJSONArray("audioTunningEQList").toString());
    }

    @Test public void fileItemsListEveryConfigNewestFileFirstWithItsFile() throws Exception {
        File dl = Files.createTempDirectory("dl2").toFile();
        File exports = new File(dl, "EverEQ/exports");
        assertTrue(exports.mkdirs());
        File a = new File(exports, "My Tune 2026-12-14.json"), b = new File(exports, "Beta5 2026-12-15.json");
        Files.write(a.toPath(), ImportSources.exportText(config(1, "My Tune", 0, false)).getBytes(StandardCharsets.UTF_8));
        Files.write(b.toPath(), ImportSources.exportText(config(8, "Beta5", 1, false)).getBytes(StandardCharsets.UTF_8));
        assertTrue(a.setLastModified(1_000_000L));
        assertTrue(b.setLastModified(2_000_000L));
        List<ImportSources.Item> l = ImportSources.fileItems(dl);
        assertEquals(2, l.size());
        assertEquals("Beta5", l.get(0).parsed.name);
        assertEquals("Beta5 2026-12-15.json", l.get(0).file);
        assertEquals("My Tune 2026-12-14.json", l.get(1).file);
    }

    @Test public void playersAreRememberedWithoutTheNetwork() {
        List<ImportSources.Source> in = Arrays.asList(
            new ImportSources.Source("DMP-A6 · 192.168.1.236", "192.168.1.236", null),
            new ImportSources.Source("DMP-A8 · 192.168.1.40", "192.168.1.40", null));
        List<ImportSources.Source> back = ImportSources.remembered(ImportSources.remember(in));
        assertEquals(2, back.size());
        assertEquals("192.168.1.236", back.get(0).host);
        assertEquals("DMP-A6 · 192.168.1.236", back.get(0).label);
        assertTrue(ImportSources.remembered(null).isEmpty());
        assertTrue(ImportSources.remembered("garbage").isEmpty());
        assertTrue(ImportSources.remembered("not a host!\tx").isEmpty());
    }
}
