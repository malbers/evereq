package com.malbers.evereq;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Drawing helpers and EverEQ's own design system (1.0.3 redesign, design-system/tokens.json): dark only, Albert Sans
 * for words, IBM Plex Mono for numbers and the small uppercase labels, one action colour (accent), 4 px corners,
 * 40 px controls. Laid out on the mockups' grid: 400 tall, 742 or wider (EverEQ's area beside the Eversolo's own
 * rail), scaled to the screen. Hits are tap targets; the ones with a key are also reachable with the remote's arrows.
 */
final class Ui {
    // Colour tokens
    static final int BG = 0xFF0A0E13, S1 = 0xFF101720, S2 = 0xFF172231, LINE = 0xFF223041,
        INK = 0xFFE6EDF3, MUTED = 0xFF8D9CAD, ACCENT = 0xFF5FD0E0, ON_ACCENT = 0xFF06161A,
        EAR_L = 0xFF6AA9FF, EAR_R = 0xFFFF9F43, OK = 0xFF5AD19A, WARN = 0xFFFFC14D, DANGER = 0xFFFF7A7A;
    /** The accent at about 40 %: a disabled primary button. */
    static final int ACCENT_OFF = 0x665FD0E0;
    /** Status bar fills and edges (ok / warn / danger), from the mockups' ok bar. */
    static final int OK_BG = 0xFF0F2A22, OK_EDGE = 0xFF1E4A3A, WARN_BG = 0xFF2A2312, WARN_EDGE = 0xFF54441C,
        DANGER_BG = 0xFF2E1517, DANGER_EDGE = 0xFF5A2A2E;
    static final int SCRIM = 0xB8000000;   // 72 % black

    static final float H = 400, MIN_W = 742, PAD = 16, CTRL_H = 40, R = 4;

    /** Albert Sans 400 / 500 / 600, IBM Plex Mono 400 / 500. */
    final Typeface s400, s500, s600, m400, m500;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    Canvas c;
    float s = 1, ox, oy, W = MIN_W;

    static final class Hit {
        final RectF r;
        final String key;
        final Runnable run;

        Hit(RectF r, String key, Runnable run) { this.r = r; this.key = key; this.run = run; }
    }

    final List<Hit> hits = new ArrayList<>();

    Ui(Context ctx) {
        s400 = font(ctx, "fonts/AlbertSans-Regular.ttf", Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        s500 = font(ctx, "fonts/AlbertSans-Medium.ttf", Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        s600 = font(ctx, "fonts/AlbertSans-SemiBold.ttf", Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        m400 = font(ctx, "fonts/IBMPlexMono-Regular.ttf", Typeface.MONOSPACE);
        m500 = font(ctx, "fonts/IBMPlexMono-Medium.ttf", Typeface.MONOSPACE);
    }

    private static Typeface font(Context ctx, String path, Typeface fallback) {
        try { return Typeface.createFromAsset(ctx.getAssets(), path); } catch (Exception e) { return fallback; }
    }

    /** One frame: scale the 400-tall design to the view, clear the hits. */
    void begin(Canvas canvas, float w, float h) {
        c = canvas;
        s = h / H;
        if (w / s < MIN_W) s = w / MIN_W;
        W = Math.max(MIN_W, w / s);
        ox = (w - W * s) / 2f;
        oy = (h - H * s) / 2f;
        hits.clear();
        c.drawColor(BG);
    }

    float X(float d) { return ox + d * s; }
    float Y(float d) { return oy + d * s; }

    // ---------------------------------------------------------------- text

    private void paint(float size, Typeface tf, int col, float spacing) {
        tp.setTypeface(tf); tp.setTextSize(size * s); tp.setColor(col); tp.setLetterSpacing(spacing);
    }

    /** One line, cut with an ellipsis at maxW (config names never shrink, they end in "…"). */
    void text(String t, float x, float baseline, float size, Typeface tf, int col, float maxW) {
        if (t == null) return;
        paint(size, tf, col, 0);
        c.drawText(TextUtils.ellipsize(t, tp, maxW * s, TextUtils.TruncateAt.END).toString(), X(x), Y(baseline), tp);
    }

    void textRight(String t, float xr, float baseline, float size, Typeface tf, int col) {
        if (t == null) return;
        paint(size, tf, col, 0);
        c.drawText(t, X(xr) - tp.measureText(t), Y(baseline), tp);
    }

    /** Small uppercase mono label (11/16, 500, 0.08em): the only uppercase text in the app. */
    void label(String t, float x, float baseline, int col) {
        paint(11, m500, col, 0.08f);
        c.drawText(t, X(x), Y(baseline), tp);
        tp.setLetterSpacing(0);
    }

    void labelRight(String t, float xr, float baseline, int col) {
        float w = labelWidth(t);
        label(t, xr - w, baseline, col);
    }

    float labelWidth(String t) {
        paint(11, m500, MUTED, 0.08f);
        float w = tp.measureText(t) / s;
        tp.setLetterSpacing(0);
        return w;
    }

    void centered(String t, float x, float y, float w, float h, float size, Typeface tf, int col) {
        paint(size, tf, col, 0);
        float tw = tp.measureText(t);
        Paint.FontMetrics fm = tp.getFontMetrics();
        c.drawText(t, X(x) + (w * s - tw) / 2f, Y(y) + (h * s - (fm.descent + fm.ascent)) / 2f, tp);
    }

    /** Text vertically centred in a band, from x. */
    void middle(String t, float x, float y, float h, float size, Typeface tf, int col, float maxW) {
        paint(size, tf, col, 0);
        Paint.FontMetrics fm = tp.getFontMetrics();
        String e = TextUtils.ellipsize(t, tp, maxW * s, TextUtils.TruncateAt.END).toString();
        c.drawText(e, X(x), Y(y) + (h * s - (fm.descent + fm.ascent)) / 2f, tp);
    }

    float measure(String t, float size, Typeface tf) {
        if (t == null) return 0;
        paint(size, tf, INK, 0);
        return tp.measureText(t) / s;
    }

    /** Word-wraps to maxW. */
    List<String> wrap(String line, float size, Typeface tf, float maxW) {
        List<String> out = new ArrayList<>();
        if (line == null) return out;
        String cur = "";
        for (String word : line.split(" ")) {
            String next = cur.isEmpty() ? word : cur + " " + word;
            if (!cur.isEmpty() && measure(next, size, tf) > maxW) { out.add(cur); cur = word; }
            else cur = next;
        }
        out.add(cur);
        return out;
    }

    /** Draws wrapped text from the top y; returns the y below the last line. */
    float para(String t, float x, float y, float size, Typeface tf, int col, float maxW, float lineH) {
        for (String l : wrap(t, size, tf, maxW)) { y += lineH; text(l, x, y - lineH * 0.3f, size, tf, col, maxW + 4); }
        return y;
    }

    float paraHeight(String t, float size, Typeface tf, float maxW, float lineH) { return wrap(t, size, tf, maxW).size() * lineH; }

    /**
     * Rich text: **bold** runs in INK 600, `mono` runs in IBM Plex Mono, the rest in the base style. Word-wrapped;
     * returns the y below the last line (draw = false only measures).
     */
    float rich(String t, float x, float y, float size, int col, float maxW, float lineH, boolean draw) {
        List<String[]> words = new ArrayList<>();   // {word, style}  style: n = normal, b = bold, m = mono
        String style = "n";
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == '*' && i + 1 < t.length() && t.charAt(i + 1) == '*') {
                flushWords(cur, style, words); style = style.equals("b") ? "n" : "b"; i++; continue;
            }
            if (ch == '`') { flushWords(cur, style, words); style = style.equals("m") ? "n" : "m"; continue; }
            if (ch == ' ') { flushWords(cur, style, words); words.add(new String[]{" ", style}); continue; }
            cur.append(ch);
        }
        flushWords(cur, style, words);
        float lx = 0, ly = y + lineH;
        float space = measure(" ", size, s400);
        boolean lineStart = true;
        for (String[] wd : words) {
            if (wd[0].equals(" ")) { if (!lineStart) lx += space; continue; }
            Typeface tf = wd[1].equals("b") ? s600 : wd[1].equals("m") ? m400 : s400;
            float sz = wd[1].equals("m") ? size - 1 : size;
            float w = measure(wd[0], sz, tf);
            if (!lineStart && lx + w > maxW) { lx = 0; ly += lineH; }
            if (draw) {
                paint(sz, tf, wd[1].equals("b") ? INK : col, 0);
                c.drawText(wd[0], X(x + lx), Y(ly - lineH * 0.3f), tp);
            }
            lx += w;
            lineStart = false;
        }
        return ly;
    }

    private static void flushWords(StringBuilder cur, String style, List<String[]> words) {
        if (cur.length() > 0) { words.add(new String[]{cur.toString(), style}); cur.setLength(0); }
    }

    // ---------------------------------------------------------------- shapes

    void roundRect(float x, float y, float w, float h, float r, int col) {
        p.reset(); p.setAntiAlias(true); p.setColor(col);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), r * s, r * s, p);
    }

    void strokeRect(float x, float y, float w, float h, float r, int col, float sw) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
        float i = sw / 2f;
        c.drawRoundRect(new RectF(X(x + i), Y(y + i), X(x + w - i), Y(y + h - i)), r * s, r * s, p);
    }

    /** A card or row: surface-1, hairline edge, 4 px corners. */
    void card(float x, float y, float w, float h) { box(x, y, w, h, S1, LINE, 1); }

    void box(float x, float y, float w, float h, int fill, int edge, float sw) {
        roundRect(x, y, w, h, R, fill);
        if (edge != 0) strokeRect(x, y, w, h, R, edge, sw);
    }

    /** A selectable row: surface-2 and an accent edge when selected. */
    void row(float x, float y, float w, float h, boolean selected) {
        if (selected) box(x, y, w, h, S2, ACCENT, 1.5f);
        else card(x, y, w, h);
    }

    void line(float x1, float y1, float x2, float y2, int col, float sw) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStrokeWidth(sw * s); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(X(x1), Y(y1), X(x2), Y(y2), p);
    }

    /** A divider inside a card (1.5 wide: thinner ones vanish on the player's own screen). */
    void divider(float x1, float y, float x2) { line(x1, y, x2, y, LINE, 1.5f); }

    void rect(float x, float y, float w, float h, int col) {
        p.reset(); p.setColor(col);
        c.drawRect(X(x), Y(y), X(x + w), Y(y + h), p);
    }

    /** Fades the bottom of a scrolling list into its card colour: there is more below. */
    void fadeBottom(float x, float y, float w, float h, int col) {
        p.reset();
        p.setShader(new LinearGradient(0, Y(y), 0, Y(y + h), col & 0x00FFFFFF, col, Shader.TileMode.CLAMP));
        c.drawRect(X(x), Y(y), X(x + w), Y(y + h), p);
        p.setShader(null);
    }

    /** A polyline through (xs, ys) in design units; NaN breaks the line (an untested point). */
    void poly(float[] xs, float[] ys, int col, float sw, boolean dashed) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
        p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(dashed ? Paint.Cap.BUTT : Paint.Cap.ROUND);
        if (dashed) p.setPathEffect(new DashPathEffect(new float[]{6 * s, 5 * s}, 0));
        Path path = new Path();
        boolean open = false;
        for (int i = 0; i < xs.length; i++) {
            if (Float.isNaN(ys[i])) { open = false; continue; }
            if (!open) { path.moveTo(X(xs[i]), Y(ys[i])); open = true; } else path.lineTo(X(xs[i]), Y(ys[i]));
        }
        c.drawPath(path, p);
    }

    void circle(float cx, float cy, float r, int fill, int stroke, float sw) {
        p.reset(); p.setAntiAlias(true); p.setColor(fill);
        c.drawCircle(X(cx), Y(cy), r * s, p);
        if (sw > 0) {
            p.setColor(stroke); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
            c.drawCircle(X(cx), Y(cy), r * s, p);
        }
    }

    void cross(float cx, float cy, float half, int col, float sw) {
        line(cx - half, cy - half, cx + half, cy + half, col, sw);
        line(cx + half, cy - half, cx - half, cy + half, col, sw);
    }

    /** The ear swatch for a legend: a short solid (left) or dashed (right) line. */
    void swatch(float x, float cy, float w, int col, boolean dashed) {
        poly(new float[]{x, x + w}, new float[]{cy, cy}, col, 2.5f, dashed);
    }

    // ---------------------------------------------------------------- icons (24-unit boxes, stroked like the mockups)

    enum Icon { PLUS, SWAP, DOWNLOAD, GEAR, CHEVRON_LEFT, CHEVRON_RIGHT, CHECK, HELP, FILE, PLAYER, ALERT }

    /** An icon of size sz (design units) with its top left at (x, y). */
    void icon(Icon ic, float x, float y, float sz, int col) {
        float k = sz / 24f;
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.4f, 1.9f * k) * s);   // the mockups' 1.8-in-24 stroke, never thinner than 1.4
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();
        switch (ic) {
            case PLUS: seg(path, x, y, k, 12, 5, 12, 19); seg(path, x, y, k, 5, 12, 19, 12); break;
            case SWAP:
                seg(path, x, y, k, 7, 4, 7, 20); seg(path, x, y, k, 7, 20, 4, 17); seg(path, x, y, k, 7, 20, 10, 17);
                seg(path, x, y, k, 17, 20, 17, 4); seg(path, x, y, k, 17, 4, 14, 7); seg(path, x, y, k, 17, 4, 20, 7);
                break;
            case DOWNLOAD:
                seg(path, x, y, k, 12, 4, 12, 15); seg(path, x, y, k, 12, 15, 8, 11); seg(path, x, y, k, 12, 15, 16, 11);
                seg(path, x, y, k, 5, 19, 19, 19);
                break;
            case CHEVRON_LEFT: seg(path, x, y, k, 15, 6, 9, 12); seg(path, x, y, k, 9, 12, 15, 18); break;
            case CHEVRON_RIGHT: seg(path, x, y, k, 9, 6, 15, 12); seg(path, x, y, k, 15, 12, 9, 18); break;
            case CHECK: seg(path, x, y, k, 20, 6, 9, 17); seg(path, x, y, k, 9, 17, 4, 12); break;
            case FILE:
                path.moveTo(X(x + 6 * k), Y(y + 3 * k)); path.lineTo(X(x + 14 * k), Y(y + 3 * k));
                path.lineTo(X(x + 19 * k), Y(y + 8 * k)); path.lineTo(X(x + 19 * k), Y(y + 21 * k));
                path.lineTo(X(x + 6 * k), Y(y + 21 * k)); path.close();
                seg(path, x, y, k, 14, 3, 14, 8); seg(path, x, y, k, 14, 8, 19, 8);
                break;
            case PLAYER:
                path.addRoundRect(new RectF(X(x + 3 * k), Y(y + 5 * k), X(x + 21 * k), Y(y + 16 * k)), 1.5f * k * s, 1.5f * k * s, Path.Direction.CW);
                seg(path, x, y, k, 12, 16, 12, 19); seg(path, x, y, k, 8, 20, 16, 20);
                break;
            case HELP:
                c.drawCircle(X(x + 12 * k), Y(y + 12 * k), 9.5f * k * s, p);
                path.moveTo(X(x + 9.5f * k), Y(y + 9.5f * k));
                path.cubicTo(X(x + 9.5f * k), Y(y + 6.5f * k), X(x + 14.5f * k), Y(y + 6.5f * k), X(x + 14.5f * k), Y(y + 9.5f * k));
                path.cubicTo(X(x + 14.5f * k), Y(y + 11.5f * k), X(x + 12 * k), Y(y + 11.8f * k), X(x + 12 * k), Y(y + 13.8f * k));
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(X(x + 12 * k), Y(y + 17 * k), 1.1f * k * s, p);
                return;
            case ALERT:
                c.drawCircle(X(x + 12 * k), Y(y + 12 * k), 9.5f * k * s, p);
                seg(path, x, y, k, 12, 7.5f, 12, 13);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(X(x + 12 * k), Y(y + 16.5f * k), 1.1f * k * s, p);
                return;
            case GEAR: {
                c.drawCircle(X(x + 12 * k), Y(y + 12 * k), 3 * k * s, p);
                for (int i = 0; i < 8; i++) {   // eight teeth on a ring
                    double a = Math.PI / 4 * i;
                    float cx = x + 12 * k, cy = y + 12 * k;
                    seg(path, 0, 0, 1, cx + (float) Math.cos(a) * 7.2f * k, cy + (float) Math.sin(a) * 7.2f * k,
                        cx + (float) Math.cos(a) * 9.6f * k, cy + (float) Math.sin(a) * 9.6f * k);
                }
                c.drawCircle(X(x + 12 * k), Y(y + 12 * k), 6.6f * k * s, p);
                break;
            }
        }
        c.drawPath(path, p);
    }

    private void seg(Path path, float x, float y, float k, float x1, float y1, float x2, float y2) {
        path.moveTo(X(x + x1 * k), Y(y + y1 * k));
        path.lineTo(X(x + x2 * k), Y(y + y2 * k));
    }

    // ---------------------------------------------------------------- controls

    void hit(float x, float y, float w, float h, String key, Runnable r) {
        hits.add(new Hit(new RectF(X(x), Y(y), X(x + w), Y(y + h)), key, r));
    }

    float buttonWidth(String label, Icon ic) { return measure(label, 14, s600) + 32 + (ic != null ? 24 : 0); }

    /**
     * A 40 px button, 4 px corners, Albert Sans 600 14 in sentence case. Primary = accent fill (one per screen),
     * secondary = outlined. A primary with no action is drawn disabled (accent at 40 %).
     */
    float button(String label, Icon ic, float x, float y, boolean primary, String key, Runnable r) {
        float w = buttonWidth(label, ic);
        int fg;
        if (primary) {
            roundRect(x, y, w, CTRL_H, R, r == null ? ACCENT_OFF : ACCENT);
            fg = ON_ACCENT;
        } else {
            strokeRect(x, y, w, CTRL_H, R, LINE, 1.5f);
            fg = r == null ? MUTED : INK;
        }
        float tx = x + 16;
        if (ic != null) { icon(ic, tx, y + 12, 16, fg); tx += 24; }
        middle(label, tx, y, CTRL_H, 14, s600, fg, w);
        if (r != null) hit(x, y, w, CTRL_H, key, r);
        return w;
    }

    /** A small outlined pill for an inline action (never bare text: it has to look like a button). */
    float pill(String label, float x, float y, String key, Runnable r) {
        float w = measure(label, 13, s600) + 24, h = 30;
        strokeRect(x, y, w, h, R, LINE, 1.5f);
        centered(label, x, y, w, h, 13, s600, r == null ? MUTED : ACCENT);
        if (r != null) hit(x, y - 5, w, h + 10, key, r);   // 40 tall to the finger
        return w;
    }

    float pillWidth(String label) { return measure(label, 13, s600) + 24; }

    interface IntRun { void run(int i); }

    float segmentedWidth(String[] labels) {
        float total = 6 + 2 * (labels.length - 1);
        for (String l : labels) total += measure(l, 14, s600) + 28;
        return total;
    }

    /** A segmented control: track on bg with a hairline edge, segments with 2 px corners, the active one on surface-2. */
    float segmented(float x, float y, float h, String[] labels, int selected, String keyPrefix, IntRun run) {
        float pad = 3, gap = 2, total = pad * 2 + gap * (labels.length - 1);
        float[] ws = new float[labels.length];
        for (int i = 0; i < labels.length; i++) { ws[i] = measure(labels[i], 14, s600) + 28; total += ws[i]; }
        box(x, y, total, h, BG, LINE, 1.5f);
        float sx = x + pad;
        for (int i = 0; i < labels.length; i++) {
            boolean on = i == selected;
            if (on) roundRect(sx, y + pad, ws[i], h - 2 * pad, 2, S2);
            centered(labels[i], sx, y + pad, ws[i], h - 2 * pad, 14, s600, on ? INK : MUTED);
            final int k = i;
            if (run != null) hit(sx, y, ws[i], Math.max(h, CTRL_H), keyPrefix + i, () -> run.run(k));
            sx += ws[i] + gap;
        }
        return total;
    }

    /** A round icon button (gear, help): 40 across, hairline edge. */
    void iconButton(Icon ic, float x, float y, float d, String key, Runnable r) {
        circle(x + d / 2, y + d / 2, d / 2 - 0.75f, 0x00000000, LINE, 1.5f);
        icon(ic, x + d / 2 - 9, y + d / 2 - 9, 18, INK);
        if (r != null) hit(x, y, d, d, key, r);
    }

    /** Switch: 52 x 28 track, accent when on. Returns its width. */
    void toggle(float x, float y, boolean on) {
        roundRect(x, y, 52, 28, 14, on ? ACCENT : S2);
        if (!on) strokeRect(x, y, 52, 28, 14, LINE, 1.5f);
        circle(on ? x + 52 - 14 : x + 14, y + 14, 10, on ? ON_ACCENT : MUTED, 0, 0);
    }

    void checkbox(float x, float y, boolean on) {
        if (on) {
            roundRect(x, y, 18, 18, 3, ACCENT);
            icon(Icon.CHECK, x + 2, y + 2, 14, ON_ACCENT);
        } else strokeRect(x, y, 18, 18, 3, MUTED, 1.5f);
    }

    void radio(float cx, float cy, boolean on) {
        if (on) { circle(cx, cy, 9, 0x00000000, ACCENT, 2); circle(cx, cy, 4.5f, ACCENT, 0, 0); }
        else circle(cx, cy, 9, 0x00000000, INK, 2);
    }

    /** The remote's focus ring around a hit (pixels): accent, 2 wide, just outside. */
    void focusRing(RectF r) {
        p.reset(); p.setAntiAlias(true); p.setColor(ACCENT); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * s);
        float o = 3 * s;
        c.drawRoundRect(new RectF(r.left - o, r.top - o, r.right + o, r.bottom + o), 6 * s, 6 * s, p);
    }

    // ---------------------------------------------------------------- status bar

    static final int BAR_OK = 0, BAR_WARN = 1, BAR_DANGER = 2;

    float barHeight(String bold, String text, float w) {
        float lines = richLines((bold == null ? "" : "**" + bold + "** ") + text, w - 12 - 24 - 12);
        return Math.max(36, 10 + lines * 18);
    }

    private float richLines(String t, float maxW) { return (rich(t, 0, 0, 13, INK, maxW, 18, false)) / 18f; }

    /** The status bar at the top of the content: a mark, the name in bold, the sentence. Returns its height. */
    float statusBar(float x, float y, float w, int kind, String bold, String text) {
        float h = barHeight(bold, text, w);
        int bg = kind == BAR_OK ? OK_BG : kind == BAR_WARN ? WARN_BG : DANGER_BG;
        int edge = kind == BAR_OK ? OK_EDGE : kind == BAR_WARN ? WARN_EDGE : DANGER_EDGE;
        int col = kind == BAR_OK ? OK : kind == BAR_WARN ? WARN : DANGER;
        box(x, y, w, h, bg, edge, 1.5f);
        icon(kind == BAR_OK ? Icon.CHECK : Icon.ALERT, x + 12, y + 10, 16, col);
        rich((bold == null ? "" : "**" + bold + "** ") + text, x + 36, y + (h - (h > 36 ? h - 10 : 18)) / 2f, 13, INK, w - 36 - 12, 18, true);
        return h;
    }

    // ---------------------------------------------------------------- QR

    private String qrFor;
    private Bitmap qr;

    /** The QR code as a 1-pixel-per-module bitmap, drawn scaled without smoothing. Rebuilt only when the text changes. */
    Bitmap qrBitmap(String text) {
        if (text.equals(qrFor)) return qr;
        qrFor = text;
        qr = null;
        try {
            Map<com.google.zxing.EncodeHintType, Object> hints = new EnumMap<>(com.google.zxing.EncodeHintType.class);
            hints.put(com.google.zxing.EncodeHintType.MARGIN, 0);
            hints.put(com.google.zxing.EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L);
            hints.put(com.google.zxing.EncodeHintType.CHARACTER_SET, "UTF-8");
            com.google.zxing.common.BitMatrix mx = new com.google.zxing.qrcode.QRCodeWriter()
                .encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0, hints);
            int w = mx.getWidth(), h = mx.getHeight();
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = mx.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
            qr = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        } catch (Exception e) {
            qr = null;
        }
        return qr;
    }

    /** A white rounded box of size qs with the code centred in whole-pixel modules. */
    void qrBox(String text, float qx, float qy, float qs) {
        roundRect(qx, qy, qs, qs, R, 0xFFFFFFFF);
        Bitmap b = qrBitmap(text);
        if (b == null) { centered("QR code unavailable", qx, qy, qs, qs, 12, s500, ON_ACCENT); return; }
        float innerPx = (qs - 16) * s;
        int mod = Math.max(1, (int) Math.floor(innerPx / b.getWidth()));
        float sizePx = mod * b.getWidth();
        float left = (float) Math.floor(X(qx + qs / 2f) - sizePx / 2f), top = (float) Math.floor(Y(qy + qs / 2f) - sizePx / 2f);
        Paint qp = new Paint();
        qp.setFilterBitmap(false); qp.setAntiAlias(false);
        c.drawBitmap(b, null, new RectF(left, top, left + sizePx, top + sizePx), qp);
    }
}
