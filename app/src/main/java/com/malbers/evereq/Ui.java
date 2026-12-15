package com.malbers.evereq;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Drawing helpers and the EverSignal design system (handoff-simple-v4 Palette and Type, meter-v1 colours), copied from
 * EverSignal's ScreenView so the apps look like one family. Everything is laid out on a 480-tall design grid, scaled
 * to the screen; the width (W) is 900 or wider. Hits are tap targets; the ones with a key are also reachable with the
 * remote's arrows.
 */
final class Ui {
    // Palette (EverSignal)
    static final int BG = 0xFF0B0A0A, LIGHT = 0xFFF4F1EC, DARK_TEXT = 0xFF111111, ACCENT = 0xFFD9B48A,
        GREEN = 0xFF5FD08B, AMBER = 0xFFE7C15A, BLUE = 0xFFA8BEDC, ORANGE = 0xFFEBB085, RED = 0xFFE8806A,
        PANEL = 0xFF1A1715, PANEL_HI = 0xFF1C1916, DIALOG = 0xFF1B1A19;
    // LIGHT at 85 / 72 / 58 / 28 / 14 / 10 / 8 %
    static final int BODY = 0xD9F4F1EC, MID = 0xB8F4F1EC, SUB = 0x94F4F1EC, STROKE = 0x47F4F1EC, GRID = 0x24F4F1EC,
        TAG_BG = 0x1AF4F1EC, EDGE = 0x14F4F1EC;

    static final float H = 480;

    final Typeface h400, h500, h600, h700, m400, m500;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    Canvas c;
    float s = 1, ox, oy, W = 900;

    static final class Hit {
        final RectF r;
        final String key;
        final Runnable run;

        Hit(RectF r, String key, Runnable run) { this.r = r; this.key = key; this.run = run; }
    }

    final List<Hit> hits = new ArrayList<>();

    Ui(Context ctx) {
        h400 = hanken(ctx, 400);
        h500 = hanken(ctx, 500);
        h600 = hanken(ctx, 600);
        h700 = hanken(ctx, 700);
        m400 = font(ctx, "fonts/IBMPlexMono-Regular.ttf", Typeface.MONOSPACE);
        m500 = font(ctx, "fonts/IBMPlexMono-Medium.ttf", Typeface.MONOSPACE);
    }

    private static Typeface hanken(Context ctx, int weight) {
        try {
            return new Typeface.Builder(ctx.getAssets(), "fonts/HankenGrotesk.ttf").setFontVariationSettings("'wght' " + weight).build();
        } catch (Exception e) {
            return Typeface.create(Typeface.SANS_SERIF, weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private static Typeface font(Context ctx, String path, Typeface fallback) {
        try { return Typeface.createFromAsset(ctx.getAssets(), path); } catch (Exception e) { return fallback; }
    }

    /** One frame: scale the 480-tall design to the view, clear the hits. */
    void begin(Canvas canvas, float w, float h) {
        c = canvas;
        s = h / H;
        if (w / s < 900) s = w / 900f;
        W = Math.max(900f, w / s);
        ox = (w - W * s) / 2f;
        oy = (h - H * s) / 2f;
        hits.clear();
        c.drawColor(BG);
    }

    float X(float d) { return ox + d * s; }
    float Y(float d) { return oy + d * s; }

    // ---------------------------------------------------------------- text

    void text(String t, float x, float baseline, float size, Typeface tf, int col, float maxW) {
        if (t == null) return;
        tp.setTypeface(tf); tp.setTextSize(size * s); tp.setColor(col); tp.setLetterSpacing(0);
        c.drawText(TextUtils.ellipsize(t, tp, maxW * s, TextUtils.TruncateAt.END).toString(), X(x), Y(baseline), tp);
    }

    void textRight(String t, float xr, float baseline, float size, Typeface tf, int col) {
        if (t == null) return;
        tp.setTypeface(tf); tp.setTextSize(size * s); tp.setColor(col); tp.setLetterSpacing(0);
        c.drawText(t, X(xr) - tp.measureText(t), Y(baseline), tp);
    }

    /** Shrinks the text (to 65%) before it would be cut. */
    void fitText(String t, float x, float baseline, float size, Typeface tf, int col, float maxW) {
        if (t == null || t.isEmpty()) return;
        tp.setTypeface(tf); tp.setColor(col); tp.setLetterSpacing(0);
        float sz = size;
        tp.setTextSize(sz * s);
        while (tp.measureText(t) > maxW * s && sz > size * 0.65f) { sz -= 0.5f; tp.setTextSize(sz * s); }
        c.drawText(TextUtils.ellipsize(t, tp, maxW * s, TextUtils.TruncateAt.END).toString(), X(x), Y(baseline), tp);
    }

    /** Small tan capitals with letter spacing: section labels. */
    void label(String t, float x, float baseline, int col) {
        tp.setTypeface(h600); tp.setTextSize(13 * s); tp.setColor(col); tp.setLetterSpacing(0.1f);
        c.drawText(t, X(x), Y(baseline), tp);
        tp.setLetterSpacing(0);
    }

    float labelWidth(String t) {
        tp.setTypeface(h600); tp.setTextSize(13 * s); tp.setLetterSpacing(0.1f);
        float w = tp.measureText(t) / s;
        tp.setLetterSpacing(0);
        return w;
    }

    void centered(String t, float x, float y, float w, float h, float size, Typeface tf, int col) {
        tp.setTypeface(tf); tp.setTextSize(size * s); tp.setColor(col); tp.setLetterSpacing(0);
        float tw = tp.measureText(t);
        Paint.FontMetrics fm = tp.getFontMetrics();
        c.drawText(t, X(x) + (w * s - tw) / 2f, Y(y) + (h * s - (fm.descent + fm.ascent)) / 2f, tp);
    }

    float measure(String t, float size, Typeface tf) {
        if (t == null) return 0;
        tp.setTypeface(tf); tp.setTextSize(size * s); tp.setLetterSpacing(0);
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

    /** Draws wrapped text; returns the y below the last line. */
    float para(String t, float x, float y, float size, Typeface tf, int col, float maxW, float lineH) {
        for (String l : wrap(t, size, tf, maxW)) { y += lineH; text(l, x, y - lineH * 0.28f, size, tf, col, maxW + 4); }
        return y;
    }

    // ---------------------------------------------------------------- shapes

    void roundRect(float x, float y, float w, float h, float r, int col) {
        p.reset(); p.setAntiAlias(true); p.setColor(col);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), r * s, r * s, p);
    }

    void strokeRect(float x, float y, float w, float h, float r, int col, float sw) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
        c.drawRoundRect(new RectF(X(x), Y(y), X(x + w), Y(y + h)), r * s, r * s, p);
    }

    /** A dark panel with the faint edge (EverSignal's explanation panel). */
    void panel(float x, float y, float w, float h) {
        roundRect(x, y, w, h, 12, PANEL);
        strokeRect(x + 0.5f, y + 0.5f, w - 1, h - 1, 12, EDGE, 1);
    }

    void line(float x1, float y1, float x2, float y2, int col, float sw) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStrokeWidth(sw * s); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(X(x1), Y(y1), X(x2), Y(y2), p);
    }

    void rect(float x, float y, float w, float h, int col) {
        p.reset(); p.setColor(col);
        c.drawRect(X(x), Y(y), X(x + w), Y(y + h), p);
    }

    /** A polyline through (xs, ys) in design units; NaN breaks the line (an untested point). */
    void poly(float[] xs, float[] ys, int col, float sw, boolean dashed) {
        p.reset(); p.setAntiAlias(true); p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
        p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND);
        if (dashed) p.setPathEffect(new DashPathEffect(new float[]{9 * s, 6 * s}, 0));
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
        p.setColor(stroke); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw * s);
        c.drawCircle(X(cx), Y(cy), r * s, p);
    }

    void cross(float cx, float cy, float half, int col, float sw) {
        line(cx - half, cy - half, cx + half, cy + half, col, sw);
        line(cx + half, cy - half, cx - half, cy + half, col, sw);
    }

    // ---------------------------------------------------------------- controls

    void hit(float x, float y, float w, float h, String key, Runnable r) {
        hits.add(new Hit(new RectF(X(x), Y(y), X(x + w), Y(y + h)), key, r));
    }

    static final float BTN_H = 44;

    float buttonWidth(String label) { return measure(label, 15, m500) + 34; }

    /** Outlined (secondary) or filled (primary) button, 44 tall, radius 10, IBM Plex Mono 500 15. */
    void button(String label, float x, float y, boolean primary, String key, Runnable r) {
        float w = buttonWidth(label);
        if (primary) {
            roundRect(x, y, w, BTN_H, 10, r == null ? MID : LIGHT);
            centered(label, x, y, w, BTN_H, 15, m500, DARK_TEXT);
        } else {
            strokeRect(x + 0.75f, y + 0.75f, w - 1.5f, BTN_H - 1.5f, 10, STROKE, 1.5f);
            centered(label, x, y, w, BTN_H, 15, m500, r == null ? SUB : LIGHT);
        }
        if (r != null) hit(x, y, w, BTN_H, key, r);
    }

    /** Buttons right-aligned in a row ending at xr; the last one is the primary (furthest right). */
    void buttonRow(float xr, float y, String[] labels, String[] keys, Runnable[] runs) {
        float total = 0;
        for (String l : labels) total += buttonWidth(l) + 8;
        float x = xr - total + 8;
        for (int i = 0; i < labels.length; i++) {
            button(labels[i], x, y, i == labels.length - 1, keys[i], runs[i]);
            x += buttonWidth(labels[i]) + 8;
        }
    }

    float rowWidth(String[] labels) {
        float total = 0;
        for (String l : labels) total += buttonWidth(l) + 8;
        return total - 8;
    }

    /** A visible pill: selected = filled light with dark text, else outlined. Returns its width. */
    float pill(String label, float x, float y, boolean selected, String key, Runnable r) {
        float w = measure(label, 15, selected ? h600 : h500) + 28, h = 32;
        if (selected) {
            roundRect(x, y, w, h, 16, LIGHT);
            centered(label, x, y, w, h, 15, h600, DARK_TEXT);
        } else {
            strokeRect(x + 0.75f, y + 0.75f, w - 1.5f, h - 1.5f, 16, STROKE, 1.5f);
            centered(label, x, y, w, h, 15, h500, LIGHT);
        }
        if (r != null) hit(x, y - 6, w, h + 12, key, r);   // 44 tall to the finger
        return w;
    }

    /** A status badge: tinted pill with a dot. */
    float badge(String label, float x, float y, int col) {
        float w = measure(label, 15, h700) + 40, h = 32;
        roundRect(x, y, w, h, 16, (col & 0x00FFFFFF) | 0x26000000);
        roundRect(x + 14, y + 12, 8, 8, 4, col);
        text(label, x + 30, y + 21.5f, 15, h700, col, w);
        return w;
    }

    /** The "EVEREQ" tag and the screen title, top left; returns where the title ends. */
    /** 1.0.2 (L1): every screen but the config list: a "Configs" home button (house icon) where the EVEREQ tag sits. */
    float header(String title, Runnable home) {
        if (home == null) return header(title);
        float tw = measure("Configs", 14, h600) + 50;
        roundRect(20, 17, tw, 34, 17, TAG_BG);
        float hx = 33, hy = 25;
        line(hx, hy + 8, hx + 8, hy, LIGHT, 2);
        line(hx + 8, hy, hx + 16, hy + 8, LIGHT, 2);
        line(hx + 3, hy + 7, hx + 3, hy + 17, LIGHT, 2);
        line(hx + 13, hy + 7, hx + 13, hy + 17, LIGHT, 2);
        line(hx + 3, hy + 17, hx + 13, hy + 17, LIGHT, 2);
        text("Configs", hx + 24, 39, 14, h600, LIGHT, 100);
        hit(20, 11, tw, 46, "home", home);
        text(title, 20 + tw + 12, 43, 26, h600, LIGHT, 480);
        return 20 + tw + 12 + measure(title, 26, h600);
    }

    float header(String title) {
        float tw = labelWidth("EVEREQ") + 24;
        roundRect(20, 20, tw, 28, 14, TAG_BG);
        tp.setTypeface(h600); tp.setTextSize(13 * s); tp.setColor(LIGHT); tp.setLetterSpacing(0.12f);
        c.drawText("EVEREQ", X(32), Y(38.5f), tp);
        tp.setLetterSpacing(0);
        text(title, 20 + tw + 12, 43, 26, h600, LIGHT, 500);
        return 20 + tw + 12 + measure(title, 26, h600);
    }

    /** The remote's focus ring around a hit (pixels), 3 wide: thin marks vanish on the player's screen. */
    void focusRing(RectF r) {
        p.reset(); p.setAntiAlias(true); p.setColor(ACCENT); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * s);
        float o = 3 * s;
        c.drawRoundRect(new RectF(r.left - o, r.top - o, r.right + o, r.bottom + o), 12 * s, 12 * s, p);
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
        roundRect(qx, qy, qs, qs, 10, 0xFFFFFFFF);
        Bitmap b = qrBitmap(text);
        if (b == null) { centered("QR code unavailable", qx, qy, qs, qs, 13, h500, DARK_TEXT); return; }
        float innerPx = (qs - 20) * s;
        int mod = Math.max(1, (int) Math.floor(innerPx / b.getWidth()));
        float sizePx = mod * b.getWidth();
        float left = (float) Math.floor(X(qx + qs / 2f) - sizePx / 2f), top = (float) Math.floor(Y(qy + qs / 2f) - sizePx / 2f);
        Paint qp = new Paint();
        qp.setFilterBitmap(false); qp.setAntiAlias(false);
        c.drawBitmap(b, null, new RectF(left, top, left + sizePx, top + sizePx), qp);
    }
}
