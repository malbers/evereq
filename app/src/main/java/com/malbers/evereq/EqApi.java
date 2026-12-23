package com.malbers.evereq;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * The player's local API (port 9529), READ-ONLY BY CONSTRUCTION. Every read EverEQ makes is here, and only a
 * plain get* route can be sent: names like add / save / delete / reset / set / import are refused before any
 * connection is opened. 1.0.2: the one exception, creating a NEW config, lives apart in {@link EqWrite}, which can
 * send exactly two routes (add, save) and nothing else.
 */
public final class EqApi {
    public static final int PORT = 9529;
    static final String PREFIX = "ZidooMusicControl/v2/";
    /** Every EQ config in full. Measured on fw 1.6.40. */
    public static final String CONFIG_LIST = "getDSPConfigList";
    /** The player's model and firmware (EverSignal reads the same). */
    public static final String MODEL = "ZidooControlCenter/getModel";

    private final String host;

    public EqApi(String host) { this.host = host; }

    /** Only "get" + letters and digits: no path tricks, no query, no write verb. */
    public static boolean readOnly(String route) {
        return route != null && route.startsWith("get") && route.length() > 3 && route.chars().allMatch(Character::isLetterOrDigit);
    }

    /** One read-only GET of a v2 route; throws if the route isn't read-only or the player doesn't answer. */
    public String get(String route) throws Exception {
        if (!readOnly(route)) throw new IllegalArgumentException("Refused: not a read-only route: " + route);
        return fetch("http://" + host + ":" + PORT + "/" + PREFIX + route);
    }

    /** The model call (a fixed path outside v2, read-only). */
    public String model() throws Exception {
        return fetch("http://" + host + ":" + PORT + "/" + MODEL);
    }

    static String fetch(String url) throws Exception { return fetch(url, 3000, 8000); }

    /** The same, with its own timeouts: the player is 127.0.0.1 (fast); the internet (AutoEq) is not. */
    static String fetch(String url, int connectMs, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("GET");
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 4 * 1024 * 1024) throw new java.io.IOException("reply too large");
            }
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
