package com.malbers.evereq;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;

/**
 * B8 (device test 12/14): while S4 is the current screen, EverEQ answers
 * ONE read-only page on the home network, http://<player>:<port>/<random key>, so the S4 QR carries a short link
 * (big modules, opens in Safari) instead of 20 bands of text (too dense for the A6's small screen).
 *
 * Rules: GET only; any path but the key -> 404; nothing else is served; no internet involved; the page and the key
 * change with every start; it stops when S4 is left or the app closes. The page holds the same band list as the
 * saved result file.
 */
final class PhoneLink {
    static final int FIRST_PORT = 9620, LAST_PORT = 9629;

    private final String key = newKey();
    private volatile String html = "";
    private ServerSocket server;
    private Thread loop;

    static String newKey() {
        byte[] b = new byte[9];
        new SecureRandom().nextBytes(b);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);   // 12 characters
    }

    String key() { return key; }

    void setPage(String page) { html = page == null ? "" : page; }

    boolean running() { return server != null && !server.isClosed(); }

    int port() { return running() ? server.getLocalPort() : -1; }

    /** Starts on the first free port 9620..9629 (or any port when tests pass 0). */
    synchronized void start(int onlyPort) throws IOException {
        if (running()) return;
        IOException last = null;
        int from = onlyPort > 0 ? onlyPort : (onlyPort == 0 ? 0 : FIRST_PORT), to = onlyPort >= 0 ? from : LAST_PORT;
        for (int p = from; p <= to; p++) {
            try { server = new ServerSocket(p, 8); last = null; break; } catch (IOException e) { last = e; }
        }
        if (last != null) throw last;
        final ServerSocket s = server;
        loop = new Thread(() -> {
            while (!s.isClosed()) {
                try (Socket c = s.accept()) {
                    c.setSoTimeout(3000);
                    InputStream in = c.getInputStream();
                    String line = readLine(in);
                    // read the headers up to the blank line (bounded) so the browser sees a clean close
                    for (int h = 0; h < 50 && !readLine(in).isEmpty(); h++) { }
                    OutputStream o = c.getOutputStream();
                    o.write(respond(line, key, html));
                    o.flush();
                } catch (IOException ignored) { }
            }
        }, "phone-link");
        loop.setDaemon(true);
        loop.start();
    }

    synchronized void stop() {
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        server = null;
    }

    /** The request line, at most 2 KB. */
    static String readLine(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        int ch;
        while ((ch = in.read()) >= 0 && ch != '\n' && b.length() < 2048) if (ch != '\r') b.append((char) ch);
        return b.toString();
    }

    /** The whole HTTP answer for one request line. Only "GET /<key>" gets the page. */
    static byte[] respond(String requestLine, String key, String page) {
        String[] p = requestLine == null ? new String[0] : requestLine.split(" ");
        boolean ok = p.length >= 2 && p[0].equals("GET") && p[1].equals("/" + key);
        String body = ok ? page : "<!doctype html><title>Not here</title>";
        String head = (ok ? "HTTP/1.1 200 OK" : "HTTP/1.1 404 Not Found") + "\r\n"
            + "Content-Type: text/html; charset=utf-8\r\n"
            + "Cache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Robots-Tag: noindex\r\n"
            + "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\nConnection: close\r\n\r\n";
        return (head + body).getBytes(StandardCharsets.UTF_8);
    }

    /** The player's address on the home network (IPv4, private range), wired preferred; null if none. */
    static String homeAddress() {
        String best = null;
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    if (ni.getName().startsWith("eth")) return a.getHostAddress();
                    if (best == null) best = a.getHostAddress();
                }
            }
        } catch (Exception ignored) { }
        return best;
    }

    String url(String host) { return "http://" + host + ":" + port() + "/" + key; }

    // ---------------------------------------------------------------- the page

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** One dark, big-type page: name, switches, EQ GAIN, the bands per row (EverSignal colours). */
    static String page(Audiogram.Result r) {
        StringBuilder b = new StringBuilder();
        b.append("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
            .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            .append("<meta name=\"robots\" content=\"noindex\"><title>EverEQ: ").append(esc(Guide.configName(r))).append("</title>")
            .append("<style>body{margin:0;background:#0B0A0A;color:#F4F1EC;font:17px/1.45 system-ui,sans-serif;padding:18px}")
            .append("h1{font-size:22px;margin:0 0 4px}.k{color:#D9B48A;font-size:13px;letter-spacing:.1em;text-transform:uppercase;margin:18px 0 6px}")
            .append("table{border-collapse:collapse;width:100%}td{padding:7px 6px;border-bottom:1px solid #2A2624;font-family:ui-monospace,monospace}")
            .append("td.n{color:#A39E97;width:2em}.f{color:#D8D4CE}.z{color:#77726C}.L{color:#A8BEDC}.R{color:#EBB085}")
            .append("p{color:#D8D4CE;margin:6px 0}.s{color:#A39E97;font-size:14px}</style></head><body>");
        b.append("<h1>").append(esc(Guide.configName(r))).append("</h1>");
        b.append("<p>Independent EQ <b>").append(r.perEar ? "ON" : "OFF").append("</b> · Parametric EQ <b>ON</b>")
            .append(r.perEar ? " (both rows)" : "").append("</p>");
        b.append("<p>EQ GAIN <b>").append(esc(Check.db(r.start))).append("</b>").append(r.perEar ? " on both rows" : "")
            .append(" · every band type <b>Peak</b> · ").append(Tinnitus.applied(r)
                ? "band 1: set <b>F</b> to <b>" + esc(Tinnitus.moveText(r)) + "</b>, leave every other <b>F</b> as it is"
                : "leave each <b>F</b> as it is").append("</p>");
        rows(b, r.perEar ? "L row" : "Bands", r.left, "L");
        if (r.perEar) rows(b, "R row", r.right, "R");
        b.append("<div class=\"k\">Then</div><p>Configure output EQ › your output › ON › pick <b>")
            .append(esc(Guide.configName(r))).append("</b>. Back in EverEQ: I'm done, check it.</p>");
        if (Tinnitus.applied(r)) b.append("<p class=\"s\">Tinnitus ").append(Tinnitus.word(r)).append(": ").append(esc(Tinnitus.WARNING)).append("</p>");
        b.append("<p class=\"s\">").append(esc(EqView.DISCLAIMER))
            .append(" This page is on your home network only, while EverEQ shows its steps.</p></body></html>");
        return b.toString();
    }

    private static void rows(StringBuilder b, String title, Audiogram.Band[] bands, String cls) {
        b.append("<div class=\"k ").append(cls).append("\">").append(esc(title)).append("</div><table>");
        for (int i = 0; i < bands.length; i++) {
            Audiogram.Band x = bands[i];
            boolean flat = Math.abs(x.gain) < 0.05;
            b.append("<tr").append(flat ? " class=\"z\"" : "").append("><td class=\"n\">").append(i + 1)
                .append("</td><td class=\"f\">").append(esc(Check.hz(x.fc))).append("</td><td>")
                .append(esc(Check.db(x.gain))).append("</td><td>Q ").append(esc(Check.q(x.q))).append("</td></tr>");
        }
        b.append("</table>");
    }
}
