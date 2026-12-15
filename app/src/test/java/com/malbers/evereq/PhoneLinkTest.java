package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/** B8: one read-only page behind a random key, nothing else (MADE-UP audiogram). */
public class PhoneLinkTest {
    private static String answer(String line) {
        return new String(PhoneLink.respond(line, "KEY123", "<p>bands</p>"), StandardCharsets.UTF_8);
    }

    @Test public void onlyGetOfTheKeyGetsThePage() {
        assertTrue(answer("GET /KEY123 HTTP/1.1").startsWith("HTTP/1.1 200"));
        assertTrue(answer("GET /KEY123 HTTP/1.1").endsWith("<p>bands</p>"));
        for (String bad : new String[]{"GET / HTTP/1.1", "GET /KEY12 HTTP/1.1", "GET /KEY123/ HTTP/1.1",
                "GET /KEY123?x=1 HTTP/1.1", "POST /KEY123 HTTP/1.1", "GET /../KEY123 HTTP/1.1", "", "GET"}) {
            String a = answer(bad);
            assertTrue(bad, a.startsWith("HTTP/1.1 404"));
            assertFalse(bad, a.contains("bands"));
        }
    }

    @Test public void noCachingNoReferrer() {
        String a = answer("GET /KEY123 HTTP/1.1");
        assertTrue(a.contains("Cache-Control: no-store"));
        assertTrue(a.contains("Referrer-Policy: no-referrer"));
    }

    @Test public void keysAreRandomAndShort() {
        String a = PhoneLink.newKey(), b = PhoneLink.newKey();
        assertEquals(12, a.length());
        assertNotEquals(a, b);
        assertTrue(a.matches("[A-Za-z0-9_-]{12}"));
    }

    @Test public void pageHasTheBandsAndEscapes() {
        Double[] l = {10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0, 60.0, 70.0};
        Audiogram.Result r = Audiogram.perEar(l, l, 50, 10, 3);
        String p = PhoneLink.page(r);
        assertTrue(p.contains("Audiogram 50%"));
        assertTrue(p.contains("L row") && p.contains("R row"));
        assertTrue(p.contains("63 Hz"));
        assertTrue(p.contains("Not a hearing aid"));
        assertEquals("&lt;b&gt;", PhoneLink.esc("<b>"));
    }

    /** The real server: the page on the key, 404 elsewhere, and nothing after stop. */
    @Test public void serverAnswersThenStops() throws Exception {
        PhoneLink s = new PhoneLink();
        s.setPage("<p>made-up bands</p>");
        s.start(0);
        try {
            assertTrue(fetch(s.port(), "/" + s.key()).contains("made-up bands"));
            assertTrue(fetch(s.port(), "/nope").startsWith("HTTP/1.1 404"));
        } finally {
            s.stop();
        }
        assertFalse(s.running());
    }

    private static String fetch(int port, String path) throws Exception {
        try (Socket c = new Socket("127.0.0.1", port)) {
            OutputStream o = c.getOutputStream();
            o.write(("GET " + path + " HTTP/1.1\r\nHost: x\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            o.flush();
            InputStream in = c.getInputStream();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
