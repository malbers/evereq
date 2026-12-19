package com.malbers.evereq;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 1.0.2 Import: where a config to copy can come from. Read-only everywhere; the copy itself goes through
 * {@link EqWrite} on THIS player only.
 *   I2 another player: an Eversolo on the home network answers the same API on port 9529; EverEQ looks for one on its
 *      own network (the /24 around this player's address) or takes an address typed in, then reads its config list.
 *      Nothing is ever sent to the other player but that one read.
 *   I1 a file: an EverEQ export (Download › EverEQ › exports, or any .json in Download › EverEQ or Download) holding
 *      one config or a whole list.
 */
final class ImportSources {
    private ImportSources() {}

    /** One config that can be imported, with where it came from. */
    static final class Item {
        final JSONObject raw;
        final EqConfigs.Config parsed;
        /** The file it came from (null for a player). */
        String file;
        /** 1.0.4 headphone lookup: raw holds only the bands, EQ GAIN and switches, to lay onto the new blank config. */
        boolean overlay;
        Item(JSONObject raw, EqConfigs.Config parsed) { this.raw = raw; this.parsed = parsed; }
    }

    /** beta.1-4 (E2): the one "Files in Download" source; its configs are every config in every export file. */
    static final String FILES_LABEL = "Files in Download";

    /** Every config in the export files, newest file first, each tagged with its file. Max 40 files, 2 MB a file. */
    static List<Item> fileItems(File download) {
        List<Item> out = new ArrayList<>();
        int n = 0;
        for (File f : files(download)) {
            if (n >= 40) break;
            if (f.length() > 2 * 1024 * 1024) continue;
            List<Item> in = items(read(f));
            if (in.isEmpty()) continue;
            n++;
            for (Item it : in) { it.file = f.getName(); out.add(it); }
        }
        return out;
    }

    /** E2: a config's own export file name, "Audiogram 50% (best) 2026-12-15.json"; characters a file can't hold → "-". */
    static String exportName(String config, String date) {
        String n = config == null ? "" : config.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "-").trim();
        if (n.isEmpty()) n = "EQ config";
        if (n.length() > 60) n = n.substring(0, 60).trim();
        return n + " " + date + ".json";
    }

    /** 1.0.3 Export tab: only the configs picked (by id), in the player's own order. */
    static List<Item> picked(List<Item> all, java.util.Set<Integer> ids) {
        List<Item> out = new ArrayList<>();
        for (Item it : all) if (ids.contains(it.parsed.id)) out.add(it);
        return out;
    }

    /** E2: one config as its own export file: {"dspConfig": {...}} (import reads it back as one config). */
    static String exportText(JSONObject config) {
        try {
            return new JSONObject().put("dspConfig", config).toString(2);
        } catch (Exception e) {
            return null;
        }
    }

    /** A source: another player ("DMP-A6 · 192.168.1.236") or a file. */
    static final class Source {
        final String label, host;
        final File file;
        Source(String label, String host, File file) { this.label = label; this.host = host; this.file = file; }
    }

    // ---------------------------------------------------------------- parsing (I1 and I2)

    /** Every config in a reply or file: {dspConfig:[...]}, {dspConfig:{...}} or one bare config. Empty if none. */
    static List<Item> items(String text) {
        List<Item> out = new ArrayList<>();
        if (text == null) return out;
        try {
            JSONObject root = new JSONObject(text.trim());
            JSONArray arr = root.optJSONArray("dspConfig");
            if (arr == null) {
                JSONObject one = root.optJSONObject("dspConfig");
                if (one == null && root.has("audioTunningEQList")) one = root;
                arr = new JSONArray();
                if (one != null) arr.put(one);
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject j = arr.optJSONObject(i);
                if (j == null || !j.has("audioTunningEQList")) continue;
                List<EqConfigs.Config> one = EqConfigs.parse(new JSONObject().put("dspConfig", new JSONArray().put(j)).toString());
                if (one != null && one.size() == 1) out.add(new Item(j, one.get(0)));
            }
        } catch (Exception ignored) { }
        return out;
    }

    // ---------------------------------------------------------------- I1 files

    /** The .json files EverEQ looks in, newest first: Download/EverEQ/exports, Download/EverEQ, Download. */
    static List<File> files(File download) {
        List<File> out = new ArrayList<>();
        for (File dir : new File[]{new File(download, "EverEQ/exports"), new File(download, "EverEQ"), download}) {
            File[] fs = dir.listFiles((d, n) -> n.toLowerCase(java.util.Locale.US).endsWith(".json"));
            if (fs != null) out.addAll(Arrays.asList(fs));
        }
        Collections.sort(out, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return out;
    }

    /** The files that hold at least one config, as sources. Reading stops at 40 files and 2 MB a file. */
    static List<Source> fileSources(File download) {
        List<Source> out = new ArrayList<>();
        for (File f : files(download)) {
            if (out.size() >= 40) break;
            if (f.length() > 2 * 1024 * 1024) continue;
            if (!items(read(f)).isEmpty()) out.add(new Source(f.getName(), null, f));
        }
        return out;
    }

    static String read(File f) {
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- I2 other players

    /** The other addresses on this player's /24 ("192.168.1.208" → .1 to .254 without .208). Empty if not IPv4. */
    static List<String> neighbours(String self) {
        List<String> out = new ArrayList<>();
        if (self == null || !self.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")) return out;
        String base = self.substring(0, self.lastIndexOf('.') + 1);
        int me = Integer.parseInt(self.substring(self.lastIndexOf('.') + 1));
        for (int i = 1; i <= 254; i++) if (i != me) out.add(base + i);
        return out;
    }

    /** A typed address is usable: an IPv4 address, or a plain host name. */
    static boolean validHost(String h) {
        if (h == null) return false;
        String t = h.trim();
        if (t.matches("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}")) {
            for (String p : t.split("\\.")) if (Integer.parseInt(p) > 255) return false;
            return true;
        }
        // a host name: has a letter (so a half-typed "192.168.1." isn't one) and doesn't end on a dot or dash
        return t.matches("[A-Za-z0-9][A-Za-z0-9.-]{0,62}") && t.matches(".*[A-Za-z].*") && !t.matches(".*[.-]$");
    }

    /**
     * Players on the network: every neighbour with port 9529 open (300 ms each, 48 at a time, ~2 s for a /24),
     * then the model read from each (read-only). Labels like "DMP-A6 · 192.168.1.236".
     */
    static List<Source> findPlayers(String self) {
        List<String> hosts = neighbours(self);
        List<String> open = Collections.synchronizedList(new ArrayList<>());
        ExecutorService ex = Executors.newFixedThreadPool(48);
        for (String h : hosts) ex.execute(() -> {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(h, EqApi.PORT), 300);
                open.add(h);
            } catch (Exception ignored) { }
        });
        ex.shutdown();
        try { ex.awaitTermination(15, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        List<String> sorted = new ArrayList<>(open);
        Collections.sort(sorted, (a, b) -> Integer.compare(last(a), last(b)));
        List<Source> out = new ArrayList<>();
        for (String h : sorted) out.add(new Source(label(h), h, null));
        return out;
    }

    static Source player(String host) { return new Source(label(host.trim()), host.trim(), null); }

    /** Remembered players as one prefs string: "host\tlabel" per line. Max 4, newest first. */
    static String remember(List<Source> players) {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Source s : players) {
            if (s.host == null || n++ >= 4) continue;
            if (b.length() > 0) b.append('\n');
            b.append(s.host.replace('\t', ' ').replace('\n', ' ')).append('\t').append(s.label.replace('\t', ' ').replace('\n', ' '));
        }
        return b.toString();
    }

    /** Remembered players back, without touching the network. Empty when there are none. */
    static List<Source> remembered(String saved) {
        List<Source> out = new ArrayList<>();
        if (saved == null || saved.isEmpty()) return out;
        for (String line : saved.split("\n")) {
            int t = line.indexOf('\t');
            if (t <= 0) continue;
            String host = line.substring(0, t).trim();
            if (validHost(host)) out.add(new Source(line.substring(t + 1).trim(), host, null));
        }
        return out;
    }

    private static String label(String host) {
        String m = null;
        try {
            JSONObject j = new JSONObject(new EqApi(host).model());
            m = first(j, "disModel");
            if (m == null || m.isEmpty()) m = first(j, "model");
        } catch (Exception ignored) { }
        return (m == null || m.isEmpty() ? "Eversolo" : m) + " · " + host;
    }

    private static int last(String ip) {
        try { return Integer.parseInt(ip.substring(ip.lastIndexOf('.') + 1)); } catch (Exception e) { return 999; }
    }

    private static String first(Object o, String key) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            Object v = j.opt(key);
            if (v instanceof String) return (String) v;
            for (java.util.Iterator<String> it = j.keys(); it.hasNext(); ) {
                String r = first(j.opt(it.next()), key);
                if (r != null) return r;
            }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) {
                String r = first(a.opt(i), key);
                if (r != null) return r;
            }
        }
        return null;
    }
}
