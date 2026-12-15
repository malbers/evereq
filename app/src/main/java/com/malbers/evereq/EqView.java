package com.malbers.evereq;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every EverEQ screen, drawn on one canvas like EverSignal: S1 configs, S2 audiogram entry, S3 result, S4 guided
 * entry, S5 check, Settings, and the notes / confirm dialog. Works by touch and by the remote: the arrows move a
 * focus ring between controls, OK presses, Back goes back. On S2 the arrows edit the audiogram (▲▼ = 5 dB).
 * The view holds what's on screen; MainActivity does the I/O (player reads, saving, updates).
 */
final class EqView extends View {
    interface Actions {
        void reloadConfigs();
        void exportAll();
        void saveResult();
        /** 1.0.2: create a NEW config on the player from the result (asks for a name first). */
        void putOnPlayer();
        /** 1.0.2 Import (I2): look for other players on the network; or take an address typed in. */
        void findPlayers();
        /** beta.1-6: the players found or typed before, from this player's own storage (no network). */
        List<ImportSources.Source> rememberedPlayers();
        void typeAddress();
        /** 1.0.2 Import (I1): the export files in Download (asks for file access the first time). */
        void readFiles();
        /** Read the configs of one source (a player or a file). */
        void readSource(ImportSources.Source s);
        /** Copy one config into a NEW config on this player (asks for a name first). */
        void importItem(ImportSources.Item item, String from);
        void runCheck();
        void openEverSignal();
        void inputChanged();
        void update();
        void checkUpdates();
        void toggleBeta();
        void finishApp();
        /** 1.0.2: Settings > Send feedback (the screen Settings was opened from goes in the details). */
        void feedback(Screen from);
        /** B8 + B9: the activity remembers the screen and runs the phone link while S4 is up. */
        void screenChanged(Screen s);
    }

    /** B8: the short link the S4 QR carries (null = no home network address found). */
    String phoneUrl;
    boolean phoneStarting;

    enum Screen {
        CONFIGS("Configs"), AUDIOGRAM("Audiogram"), RESULT("Calculate"), GUIDE("Guide"), CHECK("Check"), SETTINGS("Settings"),
        IMPORT("Import");
        final String label;
        Screen(String label) { this.label = label; }
    }

    static final String DISCLAIMER = "Not a hearing aid or medical advice. Start at a low volume.";

    private final Ui u;
    private final Actions a;
    Screen screen = Screen.CONFIGS;
    private Screen settingsFrom = Screen.CONFIGS;

    // S1
    List<EqConfigs.Config> configs;
    String configsError, readAt, model;
    boolean loading = true;
    private int sel, listFirst;
    private boolean showBands;
    private static final int LIST_MAX = 5;

    // S2 entry (kept by MainActivity in the app's own storage)
    Double[] left = new Double[9], right = new Double[9];
    int strength = 50;
    double bass = 3;
    boolean perEar = true;
    private String editCell = "cell:L:0";

    /** 1.0.2 (L2): select this config id when the list next arrives (a config EverEQ just made). */
    Integer selectId;
    /** 1.0.2 (L3/L4): the config on the Check screen was made by Put on player (not entered by hand), and when. */
    boolean madeHere;
    String madeAt;

    // 1.0.2 Import
    List<ImportSources.Source> players;
    /** E2: every config in the export files in Download (null = not read yet). */
    List<ImportSources.Item> fileItems;
    static final ImportSources.Source FILES = new ImportSources.Source(ImportSources.FILES_LABEL, null, null);
    boolean searching, filesReading;
    String importNote;
    ImportSources.Source src;
    List<ImportSources.Item> items;
    boolean itemsLoading;
    String itemsError;
    private int itemSel = -1, itemFirst;
    private static final int ITEM_MAX = 5;

    // S3-S5
    Audiogram.Result result;
    Check.Report report;
    String checkName, checkError, checkReadAt;
    boolean checking;
    List<EqConfigs.Config> checkPick;

    // Settings + updates
    boolean beta;
    String version = "";
    private String update;
    private int updateColor;
    static final int UPDATE_OFFER = Ui.GREEN, UPDATE_BUSY = Ui.ACCENT, UPDATE_FAILED = Ui.RED;
    private String checkStatus;
    private long checkStatusUntil;

    // dialog (release notes, update offer, confirm) and toast
    private String dlgTitle, dlgAction, dlgCancel, dlgQr;
    private List<String> dlgLines;
    private Runnable dlgRun;
    private float dlgScroll, dlgMax;
    private String toast;
    private long toastUntil;

    // remote focus
    private String focus;
    private boolean keyMode;

    EqView(Context ctx, Actions actions) {
        super(ctx);
        u = new Ui(ctx);
        a = actions;
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    // ================================================================ state from MainActivity

    void setConfigs(List<EqConfigs.Config> list, String error, String at) {
        configs = list; configsError = error; readAt = at; loading = false;
        if (list != null && sel >= list.size()) sel = 0;
        if (list != null && selectId != null) {   // L2: a config EverEQ just made
            for (int i = 0; i < list.size(); i++) if (list.get(i).id == selectId) { sel = i; listFirst = Math.max(0, i - LIST_MAX + 1); }
            selectId = null;
        }
        invalidate();
    }

    void setUpdate(String text, int color) { update = text; updateColor = color; invalidate(); }

    void checkStatus(String text, long ms) { checkStatus = text; checkStatusUntil = System.currentTimeMillis() + ms; invalidate(); postInvalidateDelayed(ms + 50); }

    void toast(String text, long ms) { toast = text; toastUntil = System.currentTimeMillis() + ms; invalidate(); postInvalidateDelayed(ms + 50); }

    void showNotes(String title, List<String> lines, String action, Runnable run) {
        dlgTitle = title; dlgLines = lines; dlgAction = action; dlgRun = run; dlgCancel = "Close"; dlgScroll = 0;
        focus = action != null ? "dlg:action" : "dlg:cancel";
        invalidate();
    }

    /** A confirm: the safe choice (Cancel) has the focus, so the remote's OK cancels. */
    void confirm(String title, String message, String action, Runnable run) {
        List<String> lines = new ArrayList<>();
        for (String l : message.split("\n")) lines.add(l);
        dlgTitle = title; dlgLines = lines; dlgAction = action; dlgRun = run; dlgCancel = "Cancel"; dlgScroll = 0;
        focus = "dlg:cancel";
        invalidate();
    }

    /** beta.1-4: a working pop-up with no buttons ("Importing …"); replaced by done() when the work ends. */
    void busy(String title, String message) {
        List<String> lines = new ArrayList<>();
        lines.add(message);
        dlgTitle = title; dlgLines = lines; dlgAction = null; dlgRun = null; dlgCancel = null; dlgQr = null; dlgScroll = 0;
        focus = null;
        invalidate();
    }

    /** beta.1-4 (Michael): the end of Put on player / Import: "Done!" (or what went wrong) and one OK. */
    void done(String title, List<String> lines) {
        dlgTitle = title; dlgLines = lines; dlgAction = null; dlgRun = null; dlgCancel = "OK"; dlgQr = null; dlgScroll = 0;
        focus = "dlg:cancel";
        invalidate();
    }

    boolean dialogOpen() { return dlgTitle != null; }

    private void closeDialog() { dlgTitle = null; dlgLines = null; dlgRun = null; dlgQr = null; focus = null; invalidate(); }

    /** B15: a short message with a QR to a web page (read on the phone), and Close. */
    void showQr(String title, String message, String url) {
        List<String> lines = new ArrayList<>();
        for (String l : message.split("\n")) lines.add(l);
        dlgTitle = title; dlgLines = lines; dlgAction = null; dlgRun = null; dlgCancel = "Close"; dlgQr = url; dlgScroll = 0;
        focus = "dlg:cancel";
        invalidate();
    }

    void go(Screen to) {
        if (to == Screen.SETTINGS && screen != Screen.SETTINGS) settingsFrom = screen;
        if (to == Screen.CONFIGS && screen != Screen.CONFIGS) { loading = true; a.reloadConfigs(); }   // L2: always fresh
        if (to == Screen.CHECK) reportScroll = 0;
        screen = to;
        focus = null;
        a.screenChanged(to);
        invalidate();
    }

    /** B9: back where you left off (the result rebuilt from the saved entry by the caller). */
    void restore(Screen to) {
        screen = to;
        focus = null;
        a.screenChanged(to);
        invalidate();
    }

    boolean hasEntry() { return Saved.any(left) || Saved.any(right); }

    private int filledCount() {
        int n = 0;
        for (Double v : left) if (v != null) n++;
        for (Double v : right) if (v != null) n++;
        return n;
    }

    /** The result from the current entry (no screen change). */
    void computeResult() {
        result = perEar ? Audiogram.perEar(left, right, strength, 10, bass) : Audiogram.average(left, right, strength, 10, bass);
        report = null; checkPick = null; checkError = null;
    }

    void calculate() {
        computeResult();
        go(Screen.RESULT);
    }

    // ================================================================ drawing

    @Override protected void onDraw(Canvas c) {
        u.begin(c, getWidth(), getHeight());
        switch (screen) {
            case CONFIGS: drawConfigs(); break;
            case AUDIOGRAM: drawAudiogram(); break;
            case RESULT: drawResult(); break;
            case GUIDE: drawGuide(); break;
            case CHECK: drawCheck(); break;
            case SETTINGS: drawSettings(); break;
            case IMPORT: drawImport(); break;
        }
        if (dlgTitle != null) drawDialog();
        if (toast != null && System.currentTimeMillis() < toastUntil) drawToast();
        if (keyMode) {
            if (focus == null || hit(focus) == null) focus = defaultFocus();
            Ui.Hit h = hit(focus);
            if (h != null) u.focusRing(h.r);
        }
    }

    private Ui.Hit hit(String key) {
        if (key == null) return null;
        for (Ui.Hit h : u.hits) if (key.equals(h.key)) return h;
        return null;
    }

    private String defaultFocus() {
        if (dlgTitle != null) return dlgRun != null && !"Cancel".equals(dlgCancel) ? "dlg:action" : "dlg:cancel";
        if (screen == Screen.AUDIOGRAM) return editCell;
        return "primary";
    }

    /** L1: the title with the Configs home button (every screen but the list itself). */
    private void head(String title) { u.header(title, () -> go(Screen.CONFIGS)); }

    /** Update pill + the right-hand header text (model, or what was read when). */
    private void headerRight(String text) {
        float xr = u.W - 20;
        if (update != null) {
            float w = u.measure(update, 14, u.h600) + 28;
            u.roundRect(xr - w, 19, w, 30, 15, Ui.TAG_BG);
            u.centered(update, xr - w, 19, w, 30, 14, u.h600, updateColor);
            u.hit(xr - w, 13, w, 42, "update", a::update);
            xr -= w + 14;
        }
        if (text != null) u.textRight(text, xr, 40, 14, u.m400, Ui.MID);
    }

    private static final float FOOT_Y = 420;

    private void footNote(String t, float maxW) { u.fitText(t, 20, 447, 14, u.h400, Ui.SUB, maxW); }

    /** Footer: note bottom left, buttons bottom right, primary (key "primary") furthest right. */
    private void footer(String note, String[] labels, String[] keys, Runnable[] runs) {
        float rw = u.rowWidth(labels);
        footNote(note, u.W - 40 - rw - 20);
        u.buttonRow(u.W - 20, FOOT_Y, labels, keys, runs);
    }

    // ---------------------------------------------------------------- S1 configs

    private void drawConfigs() {
        u.header("EQ configs on this player");
        headerRight(model);
        float y0 = 64;
        if (loading) {
            u.text("Reading the EQ configs…", 20, 100, 17, u.h500, Ui.BODY, 600);
        } else if (configs == null) {
            u.panel(20, y0, u.W - 40, 140);
            u.label("COULDN'T READ THE EQ CONFIGS", 36, y0 + 30, Ui.AMBER);
            u.para(configsError == null ? "The player didn't answer." : configsError, 36, y0 + 40, 16, u.h400, Ui.BODY, u.W - 80, 22);
            u.pill("Try again", 36, y0 + 96, false, "retry", () -> { loading = true; invalidate(); a.reloadConfigs(); });
        } else if (configs.isEmpty()) {
            u.text("No EQ configs on this player yet.", 20, 100, 17, u.h500, Ui.BODY, 600);
        } else {
            drawConfigList(y0);
            drawConfigPanel(configs.get(sel), 336, y0, u.W - 356, 348);
        }
        footer("Your configs are never changed or deleted.",
            new String[]{"Settings", "Import / export", showBands ? "Show curve" : "Show bands",
                hasEntry() ? "Last audiogram" : "New from audiogram"},
            new String[]{"settings", "import", "bands", "primary"},
            new Runnable[]{() -> go(Screen.SETTINGS), this::openImport,
                configs == null || configs.isEmpty() ? null : () -> { showBands = !showBands; invalidate(); },
                () -> go(Screen.AUDIOGRAM)});
    }

    private void drawConfigList(float y0) {
        int n = configs.size(), max = LIST_MAX;
        // B2: the window follows the remote's selection, and a finger can drag it
        if (keyMode && sel < listFirst) listFirst = sel;
        if (keyMode && sel >= listFirst + max) listFirst = sel - max + 1;
        listFirst = Math.max(0, Math.min(listFirst, Math.max(0, n - max)));
        int first = listFirst;
        for (int k = 0; k < Math.min(max, n); k++) {
            int i = first + k;
            EqConfigs.Config cf = configs.get(i);
            float y = y0 + k * 60;
            boolean on = i == sel;
            u.roundRect(20, y, 300, 52, 12, on ? Ui.PANEL_HI : Ui.PANEL);
            if (on) u.strokeRect(21, y + 1, 298, 50, 12, Ui.ACCENT, 2);
            else u.strokeRect(20.5f, y + 0.5f, 299, 51, 12, Ui.EDGE, 1);
            String g = listLabel(cf);
            float gw = u.measure(g, 13, u.m400);
            u.fitText(cf.name, 34, y + 32, 17, on ? u.h600 : u.h500, Ui.LIGHT, 300 - 28 - gw - 12);
            u.textRight(g, 306, y + 31, 13, u.m400, on ? Ui.ACCENT : Ui.SUB);
            final int idx = i;
            u.hit(20, y, 300, 52, "cfg:" + i, () -> { sel = idx; invalidate(); });
        }
        String more = n > max ? " · drag for more" : "";
        u.text(n + (n == 1 ? " config" : " configs") + " · read " + readAt + more, 22, y0 + Math.min(max, n) * 60 + 14, 13, u.m400, Ui.SUB, 300);
    }

    /** B1: what actually shapes the sound: the Parametric EQ GAIN when its bands are on, else what else is on. */
    static String listLabel(EqConfigs.Config cf) {
        boolean peq = cf.eqOnLeft || cf.eqOnRight;
        if (peq && !flat(cf)) return Check.db(cf.eqGainLeft);
        List<String> on = new ArrayList<>();
        if (cf.firOn) on.add("FIR");
        if (cf.graphicOn) on.add("Graphic");
        if (cf.loudnessOn) on.add("Loudness");
        if (!on.isEmpty()) return String.join(" + ", on);
        if (!peq && !flat(cf)) return "PEQ off";
        return "flat";
    }

    static boolean flat(EqConfigs.Config cf) {
        for (EqConfigs.PBand b : cf.left) if (Math.abs(b.gain) > 0.05) return false;
        for (EqConfigs.PBand b : cf.right) if (cf.independent && Math.abs(b.gain) > 0.05) return false;
        return true;
    }

    private void drawConfigPanel(EqConfigs.Config cf, float x, float y, float w, float h) {
        u.panel(x, y, w, h);
        boolean on = cf.eqOnLeft || cf.eqOnRight;
        String status = !on ? "Parametric EQ off" : cf.independent ? "Parametric EQ · L + R" : "Parametric EQ · one curve";
        u.badge(status, x + 16, y + 12, on ? Ui.AMBER : Ui.SUB);
        String name = cf.name.toUpperCase(Locale.ROOT);
        float nw = Math.min(u.labelWidth(name), w * 0.45f);
        u.label(name, x + w - 16 - nw, y + 33, Ui.ACCENT);
        float cy = y + 56, ch = h - 56 - 52;
        if (showBands) bandTable(cf, x + 16, cy, w - 32);
        else {
            // B3: bands set but Parametric EQ switched off: draw them dimmed, and say so
            boolean dim = !on && !flat(cf);
            curves(x + 16, cy, w - 32, ch, cf.left, cf.independent ? cf.right : null, dim);
            if (dim) u.text("Bands set, but Parametric EQ is switched off", x + 16, cy + 16, 14, u.h500, Ui.SUB, w - 32);
        }
        float ly = y + h - 18;
        float lx = x + 16;
        lx += legend("✕ Left", "solid", Ui.BLUE, lx, ly);
        if (cf.independent) lx += legend("○ Right", "dashed", Ui.ORANGE, lx, ly);
        String g = "EQ GAIN " + Check.db(cf.eqGainLeft) + (cf.independent && Math.abs(cf.eqGainLeft - cf.eqGainRight) > 0.05
            ? " / " + Check.db(cf.eqGainRight) : "");
        List<String> extra = new ArrayList<>();
        if (cf.graphicOn) extra.add("Graphic EQ on");
        if (cf.firOn) extra.add("FIR on");
        if (cf.loudnessOn) extra.add("Loudness on");
        if (!extra.isEmpty()) g += " · " + String.join(", ", extra);
        u.fitText(g, lx, ly, 14, u.m400, Ui.BODY, x + w - 16 - lx);
    }

    private float legend(String who, String how, int col, float x, float baseline) {
        u.text(who, x, baseline, 14, u.h700, col, 200);
        float w = u.measure(who, 14, u.h700);
        u.text(how, x + w + 5, baseline, 14, u.h400, Ui.BODY, 200);
        return w + 5 + u.measure(how, 14, u.h400) + 18;
    }

    private void bandTable(EqConfigs.Config cf, float x, float y, float w) {
        float c0 = x, c1 = x + 110, c2 = x + 110 + (w - 110) / 2;
        u.label("BAND", c0, y + 14, Ui.ACCENT);
        u.label(cf.independent ? "✕ LEFT  GAIN · Q" : "GAIN · Q", c1, y + 14, cf.independent ? Ui.BLUE : Ui.ACCENT);
        if (cf.independent) u.label("○ RIGHT  GAIN · Q", c2, y + 14, Ui.ORANGE);
        for (int i = 0; i < Math.min(10, cf.left.length); i++) {
            float ry = y + 38 + i * 22;
            EqConfigs.PBand l = cf.left[i];
            u.text(Check.hz(l.fc), c0, ry, 15, u.m400, Ui.BODY, 100);
            u.text(cell(l), c1, ry, 15, u.m400, Math.abs(l.gain) < 0.05 ? Ui.SUB : Ui.LIGHT, (w - 110) / 2);
            if (cf.independent && i < cf.right.length) {
                EqConfigs.PBand r = cf.right[i];
                u.text(cell(r), c2, ry, 15, u.m400, Math.abs(r.gain) < 0.05 ? Ui.SUB : Ui.LIGHT, (w - 110) / 2);
            }
        }
    }

    private static String cell(EqConfigs.PBand b) {
        String t = Check.db(b.gain) + " · Q " + Check.q(b.q);
        if (b.bypass) t += " · bypass";
        else if (b.type != EqConfigs.PEAK && Math.abs(b.gain) > 0.05) t += " · not Peak";
        return t;
    }

    /** Curves on a log frequency axis, 20 Hz to 20 kHz, with a 0 dB line. Lines 3 wide (judged on the player). */
    private void curves(float x, float y, float w, float h, Object leftBands, Object rightBands) {
        curves(x, y, w, h, leftBands, rightBands, false);
    }

    private void curves(float x, float y, float w, float h, Object leftBands, Object rightBands, boolean dim) {
        int n = 120;
        double[] f = Curve.freqs(n);
        double[] l = new double[n], r = rightBands == null ? null : new double[n];
        double top = 6, bottom = -3;
        for (int i = 0; i < n; i++) {
            l[i] = leftBands instanceof EqConfigs.PBand[] ? Curve.row(f[i], (EqConfigs.PBand[]) leftBands) : Curve.row(f[i], (Audiogram.Band[]) leftBands);
            top = Math.max(top, l[i]); bottom = Math.min(bottom, l[i]);
            if (r != null) {
                r[i] = rightBands instanceof EqConfigs.PBand[] ? Curve.row(f[i], (EqConfigs.PBand[]) rightBands) : Curve.row(f[i], (Audiogram.Band[]) rightBands);
                top = Math.max(top, r[i]); bottom = Math.min(bottom, r[i]);
            }
        }
        top = Math.ceil(top + 1); bottom = Math.floor(bottom - 1);
        float zeroY = (float) (y + h * (top / (top - bottom)));
        u.line(x, zeroY, x + w, zeroY, Ui.GRID, 2);
        u.text("0 dB", x + 2, zeroY + 16, 13, u.m400, Ui.SUB, 60);   // B13: just below the line (EverEQ never cuts)
        float[] xs = new float[n], ly = new float[n], ry = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = x + w * i / (float) (n - 1);
            ly[i] = (float) (y + h * ((top - l[i]) / (top - bottom)));
            if (r != null) ry[i] = (float) (y + h * ((top - r[i]) / (top - bottom)));
        }
        u.poly(xs, ly, dim ? 0x66A8BEDC : Ui.BLUE, 3, false);
        if (r != null) u.poly(xs, ry, dim ? 0x66EBB085 : Ui.ORANGE, 3, true);
        double[] ticks = {63, 125, 500, 2000, 8000};
        String[] names = {"63", "125", "500", "2k", "8k"};
        for (int i = 0; i < ticks.length; i++) {
            float tx = (float) (x + w * Math.log(ticks[i] / 20) / Math.log(1000));
            u.centered(names[i], tx - 30, y + h + 2, 60, 18, 13, u.m400, Ui.SUB);
        }
    }

    // ---------------------------------------------------------------- S2 audiogram

    private static final String[] COL = {"250", "500", "1K", "1.5K", "2K", "3K", "4K", "6K", "8K"};
    private static final int N = Audiogram.FREQS.length;
    private static final float GRID_W = 540, LABEL_W = 70, GAP = 5;

    private void drawAudiogram() {
        head("Enter your audiogram");
        headerRight("dB HL · ▲▼ = 5 dB");
        float x = 20, y = 64, colW = (GRID_W - LABEL_W - (N - 1) * GAP) / N;
        for (int i = 0; i < N; i++) u.label(COL[i], x + LABEL_W + i * (colW + GAP) + colW / 2 - u.labelWidth(COL[i]) / 2, y + 13, Ui.ACCENT);
        cellRow("L", left, x, y + 22, colW);
        cellRow("R", right, x, y + 74, colW);
        // stepper: visible pills for touch and phone-mirror users (the remote's ▲▼ do the same)
        float sx = x + LABEL_W;
        sx += u.pill("−5 dB", sx, y + 132, false, "minus", () -> stepCell(-1)) + 8;
        sx += u.pill("+5 dB", sx, y + 132, false, "plus", () -> stepCell(1)) + 8;
        sx += u.pill("Not tested", sx, y + 132, false, "clear", this::clearCell) + 8;
        // B11: a fresh start is one tap, behind a confirm (Cancel focused)
        if (hasEntry()) u.pill("Clear all", sx, y + 132, false, "clearall", () -> confirm("Clear the whole audiogram?",
            "All " + filledCount() + " values on both ears are removed from EverEQ.\n\nYour EQ configs on the player are not touched.",
            "Clear all", () -> { java.util.Arrays.fill(left, null); java.util.Arrays.fill(right, null); a.inputChanged(); invalidate(); }));
        u.text("– not tested: " + (perEar ? "the other ear's value, or between the neighbours; the result says which."
                : "between the neighbours where it can."), x, y + 186, 13, u.h400, Ui.SUB, GRID_W);
        float py = y + 204;
        pillRow("STRENGTH", py, new String[]{"50% gentle", "100% full"}, strength == 50 ? 0 : 1,
            i -> { strength = i == 0 ? 50 : 100; a.inputChanged(); });
        pillRow("BASS LIFT", py + 44, new String[]{"+3 dB", "+2", "Off"}, bass == 3 ? 0 : bass == 2 ? 1 : 2,
            i -> { bass = i == 0 ? 3 : i == 1 ? 2 : 0; a.inputChanged(); });
        pillRow("EARS", py + 88, new String[]{"Each ear its own", "Average both"}, perEar ? 0 : 1,
            i -> { perEar = i == 0; a.inputChanged(); });
        audiogramChart(x + GRID_W + 16, 64, u.W - 20 - (x + GRID_W + 16), 348);
        footer(DISCLAIMER, new String[]{"Back", "Calculate"}, new String[]{"back", "primary"},
            new Runnable[]{() -> go(Screen.CONFIGS), this::calculate});
    }

    private interface IntRun { void run(int i); }

    private void pillRow(String label, float y, String[] labels, int selected, IntRun run) {
        u.label(label, 20, y + 21, Ui.ACCENT);
        float x = 116;
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            x += u.pill(labels[i], x, y, i == selected, "opt:" + label + ":" + i, () -> { run.run(k); invalidate(); }) + 8;
        }
    }

    private void cellRow(String ear, Double[] vals, float x, float y, float colW) {
        boolean l = ear.equals("L");
        u.text(l ? "✕ Left" : "○ Right", x, y + 28, 15, u.h700, l ? Ui.BLUE : Ui.ORANGE, LABEL_W);
        for (int i = 0; i < N; i++) {
            float cx = x + LABEL_W + i * (colW + GAP);
            String key = "cell:" + ear + ":" + i;
            boolean edit = key.equals(editCell);
            u.roundRect(cx, y, colW, 44, 10, edit ? Ui.PANEL_HI : Ui.PANEL);
            if (edit) u.strokeRect(cx + 1, y + 1, colW - 2, 42, 10, Ui.ACCENT, 2);
            Double v = vals[i];
            u.centered(v == null ? "–" : String.format(Locale.US, "%.0f", v), cx, y, colW, 44, 19, u.m500, v == null ? Ui.SUB : Ui.LIGHT);
            u.hit(cx, y, colW, 44, key, () -> { editCell = key; invalidate(); });
        }
    }

    private Double[] cellEar(String key) { return key.startsWith("cell:L") ? left : right; }

    private int cellIndex(String key) { return Integer.parseInt(key.substring(key.lastIndexOf(':') + 1)); }

    private void stepCell(int dir) {
        Double[] ear = cellEar(editCell);
        int i = cellIndex(editCell);
        ear[i] = Audiogram.step(ear[i], dir);
        a.inputChanged();
        invalidate();
    }

    private void clearCell() {
        cellEar(editCell)[cellIndex(editCell)] = null;
        a.inputChanged();
        invalidate();
    }

    /** The chart: 250 Hz .. 8 kHz across on a frequency scale, -10 .. 120 dB HL down (worse lower), normal shaded. */
    private void audiogramChart(float x, float y, float w, float h) {
        u.panel(x, y, w, h);
        u.label("YOUR AUDIOGRAM", x + 14, y + 24, Ui.ACCENT);
        float gx = x + 44, gw = w - 44 - 22, gy = y + 40, gh = h - 40 - 34;
        float y20 = hlY(20, gy, gh);
        u.rect(gx, gy, gw, y20 - gy, 0x1A5FD08B);
        u.text("normal range", gx + 6, gy + 16, 13, u.h500, Ui.GREEN, 120);
        for (int db = 0; db <= 120; db += 20) {
            float ly = hlY(db, gy, gh);
            u.line(gx, ly, gx + gw, ly, Ui.GRID, 1);
            u.textRight(String.valueOf(db), gx - 6, ly + 5, 13, u.m400, Ui.SUB);
        }
        float[] xs = new float[N];
        for (int i = 0; i < N; i++) {
            xs[i] = gx + 12 + (gw - 24) * (float) (Math.log(Audiogram.FREQS[i] / 250.0) / Math.log(32));
            if (Audiogram.FREQS[i] == 1500 || Audiogram.FREQS[i] == 3000 || Audiogram.FREQS[i] == 6000) continue;   // labels: octaves only
            String t = Audiogram.FREQS[i] >= 1000 ? (Audiogram.FREQS[i] / 1000) + "k" : String.valueOf(Audiogram.FREQS[i]);
            u.centered(t, xs[i] - 24, gy + gh + 6, 48, 18, 13, u.m400, Ui.SUB);
        }
        float[] ly = new float[N], ry = new float[N];
        for (int i = 0; i < N; i++) {
            ly[i] = left[i] == null ? Float.NaN : hlY(left[i].floatValue(), gy, gh);
            ry[i] = right[i] == null ? Float.NaN : hlY(right[i].floatValue(), gy, gh);
        }
        u.poly(xs, ly, Ui.BLUE, 3, false);
        u.poly(xs, ry, Ui.ORANGE, 3, true);
        for (int i = 0; i < N; i++) {
            if (!Float.isNaN(ry[i])) u.circle(xs[i], ry[i], 6, Ui.BG, Ui.ORANGE, 3);
            if (!Float.isNaN(ly[i])) u.cross(xs[i], ly[i], 5, Ui.BLUE, 3);
        }
    }

    private static float hlY(float db, float gy, float gh) { return gy + gh * (db + 10) / 130f; }

    // ---------------------------------------------------------------- S3 result

    private void drawResult() {
        Audiogram.Result r = result;
        head("Your EQ, calculated");
        headerRight(r.strength + "% · " + (r.bass > 0 ? "bass +" + Check.q(r.bass) : "no bass lift") + " · " + (r.perEar ? "per ear" : "ears averaged"));
        float x = 20, y = 64, tw = 390;
        u.panel(x, y, tw, 348);
        float c0 = x + 14, c1 = x + 104, c2 = x + 214, c3 = x + tw - 52;
        if (r.perEar) {
            u.label("BAND", c0, y + 22, Ui.ACCENT);
            u.label("✕ LEFT", c1, y + 22, Ui.BLUE);
            u.label("○ RIGHT", c2, y + 22, Ui.ORANGE);
        } else {
            u.label("BAND", c0, y + 22, Ui.ACCENT);
            u.label("BOTH EARS", c1, y + 22, Ui.ACCENT);
        }
        u.label("Q", c3, y + 22, Ui.ACCENT);
        for (int i = 0; i < 10; i++) {
            float ry = y + 48 + i * 25;
            Audiogram.Band lb = r.left[i], rb = r.right[i];
            boolean flatRow = Math.abs(lb.gain) < 0.05 && Math.abs(rb.gain) < 0.05;
            int col = flatRow ? Ui.SUB : Ui.LIGHT;
            u.text(Check.hz(lb.fc), c0, ry, 15, u.m400, col, 90);
            u.text(Guide.plain(lb.gain) + mark(r, r.perEar ? "L" : "", lb.fc), c1, ry, 15, u.m400, Math.abs(lb.gain) < 0.05 ? Ui.SUB : Ui.LIGHT, 100);
            if (r.perEar) u.text(Guide.plain(rb.gain) + mark(r, "R", rb.fc), c2, ry, 15, u.m400, Math.abs(rb.gain) < 0.05 ? Ui.SUB : Ui.LIGHT, 100);
            u.text(Check.q(lb.q), c3, ry, 15, u.m400, col, 50);
        }
        String foot = "All type Peak, F as it is. 63 and 125 Hz carry the bass lift.";
        if (!r.notes.isEmpty()) {
            List<String> ns = new ArrayList<>();
            for (Audiogram.Note n : r.notes) ns.add(n.toString());
            foot += " Filled in: " + String.join(", ", ns) + ".";
        }
        u.para(foot, c0, y + 300, 13, u.h400, Ui.SUB, tw - 28, 18);

        float rx = x + tw + 16, rw = u.W - 20 - rx, bw = (rw - 12) / 2;
        u.roundRect(rx, y, bw, 78, 12, Ui.PANEL_HI);
        u.strokeRect(rx + 1, y + 1, bw - 2, 76, 12, Ui.ACCENT, 2);
        String startLabel = u.labelWidth("EQ GAIN · START HERE") <= bw - 28 ? "EQ GAIN · START HERE" : "START HERE";   // 1.0.2
        u.label(startLabel, rx + 14, y + 22, Ui.ACCENT);
        u.text(Check.db(r.start), rx + 14, y + 52, 28, u.m500, Ui.LIGHT, bw - 28 - 30);
        u.fitText(r.perEar ? "Both rows · as loud as EQ off" : "As loud as EQ off", rx + 14, y + 70, 13, u.h400, Ui.BODY, bw - 28);   // B5
        infoBadge(rx + bw - 24, y + 43);
        u.hit(rx, y, bw, 78, "gain:start", this::explainStart);
        u.panel(rx + bw + 12, y, bw, 78);
        u.label("CLIP-SAFE", rx + bw + 26, y + 22, Ui.ACCENT);
        u.text(Check.db(r.clipSafe), rx + bw + 26, y + 52, 28, u.m500, Ui.MID, bw - 28 - 30);
        u.text("Never clips, plays quieter.", rx + bw + 26, y + 70, 13, u.h400, Ui.SUB, bw - 28);
        infoBadge(rx + 2 * bw + 12 - 24, y + 43);
        u.hit(rx + bw + 12, y, bw, 78, "gain:safe", this::explainClipSafe);

        float cy = y + 90, ch = 348 - 90;
        u.panel(rx, cy, rw, ch);
        u.label("THE SHAPE", rx + 14, cy + 22, Ui.ACCENT);
        curves(rx + 14, cy + 32, rw - 28, ch - 32 - 86, r.left, r.perEar ? r.right : null);
        float ty = cy + ch - 62;
        u.text("Next: the HOT check.", rx + 14, ty + 14, 14, u.h700, Ui.AMBER, rw - 28);
        u.para("Play your most bass-heavy track loud with EverSignal's Level page open. HOT lights? Take 1 dB more off. "
            + "Too quiet? Tap START HERE.", rx + 14, ty + 18, 14, u.h400, Ui.BODY, rw - 28, 19);
        // 1.0.2: Put on player is the primary (furthest right); Guide me stays for entering it by hand
        footer("Your numbers stay on this player.", new String[]{"Back", "Save to Download", "Guide me", "Put on player"},
            new String[]{"back", "save", "guide", "primary"},
            new Runnable[]{() -> go(Screen.AUDIOGRAM), a::saveResult, () -> go(Screen.GUIDE), a::putOnPlayer});
    }

    /** 1.0.2: a small "?" that says the tile opens an explainer (the whole tile is the tap target). */
    private void infoBadge(float cx, float cy) {
        u.circle(cx, cy, 11, Ui.PANEL, Ui.MID, 1.5f);
        u.centered("?", cx - 11, cy - 11, 22, 22, 14, u.h600, Ui.LIGHT);
    }

    /** 1.0.2 (Michael): make clear EQ GAIN can be raised, evenly on both rows, when it plays too quiet. */
    private void explainStart() {
        Audiogram.Result r = result;
        String rows = r.perEar ? " on both rows" : "";
        List<String> l = new ArrayList<>();
        l.add("# What EQ GAIN does");
        l.add("It turns the whole EQ up or down" + (r.perEar ? ", the same on both rows" : "") + ". It doesn't change the "
            + "shape, only how loud it plays.");
        l.add("# Why it starts below 0");
        l.add("Your EQ boosts the bands you hear less, and boosts can clip (HOT lights). START (" + Check.db(r.start)
            + ") takes off enough to play about as loud as with the EQ off. It's a starting point, not a rule.");
        l.add("# Too quiet? Play with it");
        l.add("• Raise EQ GAIN" + rows + ", 1 dB at a time." + (r.perEar ? " Always the same on both rows, or the balance "
            + "between your ears shifts." : ""));
        l.add("• After each step, play your most bass-heavy track loud with EverSignal's Level page open. HOT lights? "
            + "Go back down 1 dB.");
        l.add("• Keep it at 0 dB or below. Or simply turn up the player's volume: that never clips.");
        l.add("# Too loud, or HOT?");
        l.add("• Take EQ GAIN down 1 dB" + rows + " and check again. Clip-safe (" + Check.db(r.clipSafe) + ") never clips.");
        showNotes("EQ GAIN: start here, then adjust", l, null, null);
    }

    private void explainClipSafe() {
        Audiogram.Result r = result;
        String rows = r.perEar ? " on both rows" : "";
        List<String> l = new ArrayList<>();
        l.add("Clip-safe (" + Check.db(r.clipSafe) + ") takes off the EQ's biggest boost plus 1 dB, so even the loudest "
            + "track can't clip.");
        l.add("The catch: it plays quieter than START (" + Check.db(r.start) + ").");
        l.add("# Anywhere in between is fine");
        l.add("• Move EQ GAIN" + rows + " by the same amount, 1 dB at a time, until it's loud enough.");
        l.add("• After each step, the HOT check: your most bass-heavy track, loud, EverSignal's Level page open.");
        l.add("• Keep it at 0 dB or below.");
        showNotes("Clip-safe: never clips", l, null, null);
    }

    private static String mark(Audiogram.Result r, String ear, double fc) {
        if (r.borrowed(ear, fc)) return "*";
        if (r.between(ear, fc)) return "°";
        return "";
    }

    // ---------------------------------------------------------------- S4 guided entry

    private void drawGuide() {
        Audiogram.Result r = result;
        head("Enter it on the Eversolo");
        headerRight("~10 min · on the Eversolo's EQ screen");
        // B7: steps use the height; the QR (a short link now) gets a bigger box
        float qw = 280, sx = 20, sw = u.W - 20 - qw - 16 - sx, y = 64;
        List<String> steps = Guide.steps(r);
        for (int i = 0; i < steps.size(); i++) {
            List<String> lines = u.wrap(steps.get(i), 16, u.h400, sw - 56);
            float h = 20 + lines.size() * 22;
            u.panel(sx, y, sw, h);
            u.text(String.valueOf(i + 1), sx + 16, y + 27, 16, u.m500, Ui.ACCENT, 20);
            float ly = y + 27;
            for (String l : lines) { u.text(l, sx + 42, ly, 16, u.h400, Ui.LIGHT, sw - 56); ly += 22; }
            y += h + 8;
        }
        float qx = u.W - 20 - qw;
        u.panel(qx, 64, qw, 348);
        u.label("FOLLOW ON YOUR PHONE", qx + qw / 2 - u.labelWidth("FOLLOW ON YOUR PHONE") / 2, 88, Ui.ACCENT);
        if (phoneUrl != null) {
            u.qrBox(phoneUrl, qx + 25, 98, 230);
            u.para("Scan with your phone camera: the band list opens in your browser. Home network only, nothing goes to the internet.",
                qx + 16, 334, 13, u.h400, Ui.BODY, qw - 32, 18);
        } else {
            u.para(phoneStarting ? "Starting…" : "No home network address found for the phone link. Save the result on the previous "
                + "screen: the band list is in Download › EverEQ.", qx + 16, 110, 15, u.h400, Ui.BODY, qw - 32, 21);
        }
        footer("Your result is kept. Leave and come back any time.", new String[]{"Back", "I'm done, check it"},
            new String[]{"back", "primary"},
            new Runnable[]{() -> go(Screen.RESULT), () -> { madeHere = false; go(Screen.CHECK); a.runCheck(); }});
    }

    // ---------------------------------------------------------------- S5 check

    private void drawCheck() {
        Audiogram.Result r = result;
        String name = checkName != null ? checkName : Guide.configName(r);
        head("Checked against the player");
        headerRight(checkReadAt == null ? name : name + " · read " + checkReadAt);
        float rw = 290, lx = 20, lw = u.W - 20 - rw - 16 - lx, y = 64;
        if (checking) {
            u.text("Reading the configs on the player…", lx, y + 30, 17, u.h500, Ui.BODY, lw);
        } else if (checkError != null) {
            u.badge("Couldn't check", lx, y, Ui.AMBER);
            u.para(checkError, lx, y + 44, 16, u.h400, Ui.BODY, lw, 22);
        } else if (checkPick != null) {
            u.badge("Config not found", lx, y, Ui.AMBER);
            float ty = u.para("No config named \"" + Guide.configName(r) + "\" on this player. Pick the one you entered:",
                lx, y + 42, 16, u.h400, Ui.BODY, lw, 22) + 10;
            float px = lx;
            for (int i = 0; i < checkPick.size(); i++) {
                EqConfigs.Config cf = checkPick.get(i);
                float pw = u.measure(cf.name, 15, u.h500) + 28;
                if (px + pw > lx + lw) { px = lx; ty += 44; }
                if (ty > 370) break;
                u.pill(cf.name, px, ty, false, "pick:" + i, () -> {
                    checkName = cf.name; report = Check.compare(result, cf); checkPick = null; focus = null; invalidate();
                });
                px += pw + 8;
            }
        } else if (report != null) {
            drawReport(lx, y, lw);
        }
        float ry = 64;
        u.panel(lx + lw + 16, ry, rw, 132);
        u.label("CAN'T CHECK FROM HERE", lx + lw + 30, ry + 24, Ui.ACCENT);
        u.para("Which output uses it. On Configure output EQ, your output should be on with \"" + name + "\" picked.",
            lx + lw + 30, ry + 30, 14, u.h400, Ui.BODY, rw - 28, 19);
        ry += 144;
        u.panel(lx + lw + 16, ry, rw, 132);
        u.label("LAST STEP: HOT CHECK", lx + lw + 30, ry + 24, Ui.AMBER);
        u.para("Your most bass-heavy track, loud, with EverSignal's Level page open. HOT lights? EQ GAIN down 1 dB, check again.",
            lx + lw + 30, ry + 30, 14, u.h400, Ui.BODY, rw - 28, 19);
        if (madeHere) {   // L3: made by Put on player: no steps to show, Done goes home with the new config selected
            footer("Created by EverEQ" + (madeAt != null ? " at " + madeAt : "") + ". Next: Configure output EQ › your output › pick it.",
                new String[]{"Open EverSignal", "Check again", "Done"}, new String[]{"eversignal", "again", "primary"},
                new Runnable[]{a::openEverSignal, a::runCheck, () -> go(Screen.CONFIGS)});
        } else {
            footer("Read-only check. Nothing changed.", new String[]{"Open EverSignal", "Show the steps", "Check again", "Done"},
                new String[]{"eversignal", "steps", "again", "primary"},
                new Runnable[]{a::openEverSignal, () -> go(Screen.GUIDE), () -> { checkName = null; a.runCheck(); },
                    () -> go(Screen.CONFIGS)});
        }
    }

    private float reportScroll, reportMax;

    private void drawReport(float x, float y, float w) {
        Check.Report rep = report;
        u.badge(rep.headline(), x, y, rep.allMatch() ? Ui.GREEN : Ui.AMBER);
        // B14 (device test 12/14): the list is clipped above the footer and scrolls (drag, wheel, remote)
        float top = y + 44, bottom = FOOT_Y - 8;
        float total = 0;
        for (Check.Line l : rep.lines) {
            int det = 0;
            for (String d : l.details) det += u.wrap(d, 14, u.h400, w - 28).size();
            total += (l.details.isEmpty() ? 36 : 36 + det * 19 + 4) + 6;
        }
        reportMax = Math.max(0, total - (bottom - top));
        reportScroll = Math.max(0, Math.min(reportScroll, reportMax));
        if (reportMax > 0) u.textRight(reportScroll < reportMax ? "▼ more" : "▲", x + w, y + 22, 13, u.h500, Ui.SUB);
        u.c.save();
        u.c.clipRect(u.X(x - 4), u.Y(top), u.X(x + w + 4), u.Y(bottom));
        float ly = top - reportScroll;
        for (Check.Line l : rep.lines) {
            boolean open = !l.details.isEmpty();
            List<String> det = new ArrayList<>();
            for (String d : l.details) det.addAll(u.wrap(d, 14, u.h400, w - 28));
            float h = open ? 36 + det.size() * 19 + 4 : 36;
            if (open || (!l.ok)) {
                u.roundRect(x, ly, w, h, 12, Ui.PANEL_HI);
                u.strokeRect(x + 1, ly + 1, w - 2, h - 2, 12, Ui.AMBER, 2);
            } else u.panel(x, ly, w, h);
            int col = !l.ok ? Ui.AMBER : l.warn ? Ui.AMBER : Ui.GREEN;
            String glyph = !l.ok ? "✗" : l.warn ? "!" : "✓";
            u.text(glyph, x + 12, ly + 24, 15, u.m500, col, 20);
            u.fitText(l.text, x + 32, ly + 24, 15, u.h500, Ui.LIGHT, w - 44);
            float dy = ly + 24;
            for (String d : det) { dy += 19; u.text(d, x + 32, dy, 14, u.h400, Ui.BODY, w - 44); }
            ly += h + 6;
        }
        u.c.restore();
    }

    /** B12: the mouse wheel (and a phone mirror's scroll) arrives as ACTION_SCROLL, not as a touch. */
    @Override public boolean onGenericMotionEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_SCROLL) return super.onGenericMotionEvent(e);
        float v = e.getAxisValue(MotionEvent.AXIS_VSCROLL);
        if (v == 0) return super.onGenericMotionEvent(e);
        int step = v > 0 ? -1 : 1;   // wheel up = towards the top
        if (dlgTitle != null) dlgScroll = Math.max(0, Math.min(dlgMax, dlgScroll + step * 60));
        else if (screen == Screen.CONFIGS && configs != null && configs.size() > LIST_MAX) {
            keyMode = false;
            listFirst = Math.max(0, Math.min(configs.size() - LIST_MAX, listFirst + step));
        } else if (screen == Screen.CHECK) reportScroll = Math.max(0, Math.min(reportMax, reportScroll + step * 60));
        else return super.onGenericMotionEvent(e);
        invalidate();
        return true;
    }

    // ---------------------------------------------------------------- 1.0.2 Import / export

    private void openImport() {
        itemSel = -1; itemFirst = 0;
        go(Screen.IMPORT);   // beta.1-6: no network search until asked (most owners have one Eversolo)
        if (players == null) {   // ...but the ones found before are remembered
            List<ImportSources.Source> r = a.rememberedPlayers();
            if (!r.isEmpty()) players = r;
        }
    }

    void setItems(ImportSources.Source s, List<ImportSources.Item> list, String error) {
        if (s != src) return;   // an older read
        items = list; itemsError = error; itemsLoading = false; itemSel = list != null && list.size() == 1 ? 0 : -1; itemFirst = 0;
        invalidate();
    }

    /** The files were read: show their configs as the FILES source. */
    void showFiles(List<ImportSources.Item> list) {
        fileItems = list; filesReading = false;
        src = FILES; items = list; itemsError = null; itemsLoading = false;
        itemSel = list.size() == 1 ? 0 : -1; itemFirst = 0;
        invalidate();
    }

    void pickSource(ImportSources.Source s) {
        src = s; items = null; itemsError = null; itemsLoading = true; itemSel = -1;
        invalidate();
        a.readSource(s);
    }

    private void drawImport() {
        head("Import an EQ config");
        float x = 20, w = 300, y = 64;
        // beta.1-6 (Michael): files first, another player second, export last
        u.label("FROM A FILE", x, y + 14, Ui.ACCENT);
        float py = y + 26;
        if (filesReading) u.text("Reading Download…", x, py + 24, 15, u.h500, Ui.BODY, w);
        else u.pill(fileItems == null ? ImportSources.FILES_LABEL : ImportSources.FILES_LABEL + " (" + fileItems.size() + ")",
            x, py, src == FILES, "files", a::readFiles);
        py += 60;
        u.label("FROM ANOTHER EVERSOLO", x, py + 14, Ui.ACCENT);
        py += 26;
        if (searching) {
            u.text("Looking on your network…", x, py + 24, 15, u.h500, Ui.BODY, w);
            py += 40;
        } else if (players != null) {
            if (players.isEmpty()) { u.fitText("No other player found.", x, py + 24, 15, u.h400, Ui.SUB, w); py += 36; }
            for (int i = 0; i < Math.min(2, players.size()); i++) {
                ImportSources.Source s = players.get(i);
                u.pill(s.label, x, py, s == src, "player:" + i, () -> pickSource(s));
                py += 44;
            }
        }
        float pw = u.pill(players == null ? "Find on network" : "Search again", x, py, false, "search",
            searching ? null : (Runnable) a::findPlayers);
        u.pill("Type an address", x + pw + 8, py, false, "type", a::typeAddress);
        py += 60;
        u.label("SAVE A COPY", x, py + 14, Ui.ACCENT);   // C5: export lives apart from import
        py += 26;
        u.pill("Export all to Download", x, py, false, "export", a::exportAll);

        float rx = 336, rw = u.W - 20 - rx;
        u.panel(rx, y, rw, 348);
        if (src == null) {
            u.label("PICK A SOURCE", rx + 16, y + 26, Ui.ACCENT);
            u.para("An EverEQ export file in Download, or another Eversolo on your network. EverEQ reads its EQ configs, "
                + "you pick one, and it becomes a NEW config on this player. Nothing else changes.",
                rx + 16, y + 36, 15, u.h400, Ui.BODY, rw - 32, 21);
        } else {
            u.label(src.label.toUpperCase(java.util.Locale.US), rx + 16, y + 26, Ui.ACCENT);
            if (itemsLoading) u.text("Reading its EQ configs…", rx + 16, y + 60, 15, u.h500, Ui.BODY, rw - 32);
            else if (itemsError != null) u.para(itemsError, rx + 16, y + 40, 15, u.h400, Ui.BODY, rw - 32, 21);
            else if (items != null && items.isEmpty()) u.para(src == FILES
                    ? "No EverEQ exports in Download. Export on the other player, then put the file in Download › EverEQ here."
                    : "No EQ configs there.", rx + 16, y + 40, 15, u.h400, Ui.SUB, rw - 32, 21);
            else if (items != null)   // C1
                u.text("Tap one config to copy it to this player.", rx + 16, y + 52, 15, u.h600, Ui.LIGHT, rw - 32);
            if (items != null && !items.isEmpty() && !itemsLoading && itemsError == null) {
                int n = items.size();
                itemFirst = Math.max(0, Math.min(itemFirst, Math.max(0, n - ITEM_MAX)));
                for (int k = 0; k < Math.min(ITEM_MAX, n - itemFirst); k++) {
                    int i = itemFirst + k;
                    EqConfigs.Config cf = items.get(i).parsed;
                    float ry = y + 66 + k * 46;
                    boolean on = i == itemSel;
                    u.roundRect(rx + 12, ry, rw - 24, 40, 10, on ? Ui.PANEL_HI : Ui.PANEL);
                    if (on) u.strokeRect(rx + 13, ry + 1, rw - 26, 38, 10, Ui.ACCENT, 2);
                    u.circle(rx + 34, ry + 20, 8, on ? Ui.ACCENT : Ui.PANEL, on ? Ui.ACCENT : Ui.MID, 2);   // C2
                    if (on) u.circle(rx + 34, ry + 20, 3, Ui.DARK_TEXT, Ui.DARK_TEXT, 1);
                    String g = listLabel(cf);
                    float gw = u.measure(g, 13, u.m400);
                    u.fitText(cf.name, rx + 54, ry + 26, 16, on ? u.h600 : u.h500, Ui.LIGHT, rw - 24 - 56 - gw - 12);
                    u.textRight(g, rx + rw - 26, ry + 25, 13, u.m400, on ? Ui.ACCENT : Ui.SUB);
                    final int idx = i;
                    u.hit(rx + 12, ry, rw - 24, 40, "item:" + i, () -> { itemSel = idx; invalidate(); });
                }
                if (n > ITEM_MAX) {
                    float by = y + 66 + ITEM_MAX * 46 + 4;
                    u.text((itemFirst + 1) + "-" + Math.min(n, itemFirst + ITEM_MAX) + " of " + n, rx + 16, by + 20, 13, u.m400, Ui.SUB, 120);
                    u.pill("More ›", rx + rw - 16 - u.measure("More ›", 15, u.h500) - 28, by, false, "more",
                        () -> { itemFirst = itemFirst + ITEM_MAX >= n ? 0 : itemFirst + ITEM_MAX; invalidate(); });
                }
            }
        }
        boolean can = items != null && itemSel >= 0 && itemSel < items.size() && !itemsLoading;
        String pick = can ? items.get(itemSel).parsed.name : null;
        if (pick != null && pick.length() > 22) pick = pick.substring(0, 21).trim() + "…";
        String from = can && src == FILES && items.get(itemSel).file != null ? "the file " + items.get(itemSel).file
            : src != null ? src.label : "";
        footer("Only the config you pick is copied, as a new config. Nothing on the other player changes.",   // C4
            new String[]{"Back", can ? "Import \u201C" + pick + "\u201D" : "Pick a config"},   // C3
            new String[]{"back", "primary"},
            new Runnable[]{() -> go(Screen.CONFIGS), can ? () -> a.importItem(items.get(itemSel), from) : null});
    }

    // ---------------------------------------------------------------- Settings

    private void drawSettings() {
        head("Settings");
        headerRight("EverEQ " + version);
        float x = 20, w = u.W - 40, y = 64;
        String st = checkStatus != null && System.currentTimeMillis() < checkStatusUntil ? checkStatus : null;
        settingRow(x, y, w, "Updates", "Checks GitHub at most once a day when you open EverEQ. Nothing else is sent.");
        u.button(st != null ? st : "Check for updates", x + w - 16 - u.buttonWidth(st != null ? st : "Check for updates"), y + 8, false, "chk", a::checkUpdates);
        y += ROW_STEP;
        settingRow(x, y, w, "Beta updates", beta ? "On: also offers test builds before they're released. Expect rough edges."
            : "Off: only full releases.");
        drawSwitch(x + w - 16 - 52, y + 14, beta);
        y += ROW_STEP;
        settingRow(x, y, w, "Release notes", "What's new in each version of EverEQ.");
        u.button("Release notes", x + w - 16 - u.buttonWidth("Release notes"), y + 8, false, "notes",
            () -> showNotes("EverEQ release notes", ReleaseNotes.all(), null, null));
        y += ROW_STEP;
        settingRow(x, y, w, "Feedback", "A bug, an idea, or it works on your model? Scan a code to tell me.");   // 1.0.2
        u.button("Send feedback", x + w - 16 - u.buttonWidth("Send feedback"), y + 8, false, "feedback",
            () -> a.feedback(settingsFrom));
        y += ROW_STEP;
        u.panel(x, y, w, 76);
        u.text("About", x + 16, y + 24, 16, u.h600, Ui.LIGHT, w - 32);
        u.para(DISCLAIMER + " Put on player only ever adds a new config; EverEQ never changes or deletes yours. "
            + "Your audiogram stays here. By Michael Albers, youtube.com/@malbers. Not affiliated with Eversolo.",
            x + 16, y + 28, 13, u.h400, Ui.BODY, w - 32, 18);
        footer("", new String[]{"Back"}, new String[]{"primary"}, new Runnable[]{() -> go(settingsFrom)});
    }

    /** 1.0.2: rows 60 tall, 68 apart (were 64 / 76), to fit a fourth row (Feedback) above the footer. */
    private static final float ROW_H = 60, ROW_STEP = 68;

    private void settingRow(float x, float y, float w, String title, String desc) {
        u.panel(x, y, w, ROW_H);
        u.text(title, x + 16, y + 25, 17, u.h600, Ui.LIGHT, 300);
        u.fitText(desc, x + 16, y + 47, 14, u.h400, Ui.SUB, w - 32 - 220);
    }

    /** Switch: track 52 x 32, knob 26 inset 3 (EverSignal). Tap target 44 tall. */
    private void drawSwitch(float x, float y, boolean on) {
        u.roundRect(x, y, 52, 32, 16, on ? 0xFF4CC27A : 0x2EF4F1EC);
        u.circle(on ? x + 52 - 3 - 13 : x + 3 + 13, y + 16, 13, Ui.LIGHT, Ui.LIGHT, 0.1f);
        u.hit(x - 12, y + 16 - 22, 52 + 24, 44, "beta", a::toggleBeta);
    }

    // ---------------------------------------------------------------- dialog + toast

    /** A release-note bullet's headline: up to the first "!" or "?" (60 characters at most), then the rest. */
    static final java.util.regex.Pattern HEADLINE = java.util.regex.Pattern.compile("^([^.!?]{1,60}[!?]) (.+)$");

    private void drawDialog() {
        u.rect(-u.ox / u.s, -u.oy / u.s, u.W + 2 * u.ox / u.s, Ui.H + 2 * u.oy / u.s, 0xE6000000);
        u.hit(-u.ox / u.s, -u.oy / u.s, u.W + 2 * u.ox / u.s, Ui.H + 2 * u.oy / u.s, null, () -> { });   // nothing behind it
        float w = Math.min(680, u.W - 80), x = (u.W - w) / 2, y = 36, h = 408;
        u.roundRect(x, y, w, h, 14, Ui.DIALOG);
        u.fitText(dlgTitle, x + 24, y + 40, 20, u.h600, Ui.LIGHT, w - 48);
        float top = y + 58, bottom = y + h - 70, cw = w - 48;
        if (dlgQr != null) {   // B15: the QR on the right, the words beside it
            float qs = 230;
            u.qrBox(dlgQr, x + w - 24 - qs, top + 4, qs);
            cw = w - 48 - qs - 24;
        }
        List<Object[]> rows = new ArrayList<>();   // {text, size, typeface, colour, gapBefore}
        for (String l : dlgLines) {
            if (l.startsWith("# ")) rows.add(new Object[]{l.substring(2), 16f, u.h600, Ui.ACCENT, 10f});
            else if (l.startsWith("## ")) rows.add(new Object[]{l.substring(3), 15f, u.h600, Ui.LIGHT, 6f});
            else if (l.isEmpty()) rows.add(new Object[]{"", 15f, u.h400, Ui.BODY, 0f});
            else {
                boolean bullet = l.startsWith("• ");
                String body = bullet ? l.substring(2) : l;
                java.util.regex.Matcher hm = HEADLINE.matcher(body);
                if (bullet && hm.matches()) {   // 1.0.2: "Put on player!" bold on its own row, like a headline
                    rows.add(new Object[]{"• " + hm.group(1), 15f, u.h600, Ui.LIGHT, 8f});
                    for (String wl : u.wrap(hm.group(2), 15, u.h400, cw - 18)) rows.add(new Object[]{"  " + wl, 15f, u.h400, Ui.BODY, 0f});
                    continue;
                }
                List<String> wr = u.wrap(body, 15, u.h400, cw - (bullet ? 18 : 0));
                for (int i = 0; i < wr.size(); i++)
                    rows.add(new Object[]{(bullet ? (i == 0 ? "• " : "  ") : "") + wr.get(i), 15f, u.h400, Ui.BODY, i == 0 ? 4f : 0f});
            }
        }
        float total = 0;
        for (Object[] r : rows) total += 21 + (float) r[4];
        dlgMax = Math.max(0, total - (bottom - top));
        dlgScroll = Math.max(0, Math.min(dlgScroll, dlgMax));
        u.c.save();
        u.c.clipRect(u.X(x), u.Y(top), u.X(x + w), u.Y(bottom));
        float ly = top - dlgScroll;
        for (Object[] r : rows) {
            ly += (float) r[4] + 21;
            if (ly > top - 4 && ly < bottom + 24) u.text((String) r[0], x + 24, ly - 5, (float) r[1], (android.graphics.Typeface) r[2], (int) r[3], cw);
        }
        u.c.restore();
        if (dlgMax > 0) u.text(dlgScroll < dlgMax ? "▼ scroll for more" : "", x + 24, y + h - 40, 13, u.h400, Ui.SUB, 200);
        boolean act = dlgRun != null;
        if (dlgCancel == null) return;   // busy: no buttons until done()
        String[] labels = act ? new String[]{dlgCancel, dlgAction} : new String[]{dlgCancel};
        String[] keys = act ? new String[]{"dlg:cancel", "dlg:action"} : new String[]{"dlg:cancel"};
        Runnable[] runs = act ? new Runnable[]{this::closeDialog, () -> { Runnable r = dlgRun; closeDialog(); r.run(); }}
            : new Runnable[]{this::closeDialog};
        u.buttonRow(x + w - 20, y + h - 60, labels, keys, runs);
    }

    private void drawToast() {
        float w = Math.min(u.measure(toast, 15, u.h500) + 40, u.W - 80);
        float x = (u.W - w) / 2, y = 362;
        u.roundRect(x, y, w, 40, 20, 0xF02A2624);
        u.fitText(toast, x + 20, y + 26, 15, u.h500, Ui.LIGHT, w - 40);
    }

    // ================================================================ input

    private float downX, downY, downScroll;
    private int downFirst;
    private float downReport;
    private boolean dragging, downInList;

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); downScroll = dlgScroll; dragging = false;
                downFirst = listFirst;
                downReport = reportScroll;
                downInList = screen == Screen.CONFIGS && dlgTitle == null && configs != null && configs.size() > LIST_MAX
                    && downX >= u.X(20) && downX <= u.X(320) && downY >= u.Y(64) && downY <= u.Y(64 + LIST_MAX * 60);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (downInList && (dragging || Math.abs(e.getY() - downY) > 12 * u.s)) {   // B2: drag the config list
                    dragging = true;
                    keyMode = false;
                    int moved = Math.round((e.getY() - downY) / (60 * u.s));
                    listFirst = Math.max(0, Math.min(configs.size() - LIST_MAX, downFirst - moved));
                    invalidate();
                    return true;
                }
                if (screen == Screen.CHECK && dlgTitle == null && reportMax > 0 && downX < u.X(u.W - 326)
                        && (dragging || Math.abs(e.getY() - downY) > 12 * u.s)) {   // B14: drag the S5 list
                    dragging = true;
                    reportScroll = Math.max(0, Math.min(reportMax, downReport - (e.getY() - downY) / u.s));
                    invalidate();
                    return true;
                }
                if (dlgTitle != null && Math.abs(e.getY() - downY) > 12 * u.s) {
                    dragging = true;
                    dlgScroll = Math.max(0, Math.min(dlgMax, downScroll - (e.getY() - downY) / u.s));
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging || Math.hypot(e.getX() - downX, e.getY() - downY) > 16 * u.s) return true;
                keyMode = false;
                for (int i = u.hits.size() - 1; i >= 0; i--) {
                    Ui.Hit h = u.hits.get(i);
                    if (h.r.contains(e.getX(), e.getY())) {
                        if (h.key != null) focus = h.key;
                        h.run.run();
                        invalidate();
                        return true;
                    }
                }
                return true;
            default:
                return true;
        }
    }

    /** The remote. Returns false for keys EverEQ leaves to Android. */
    boolean key(int code) {
        boolean wasKey = keyMode;
        keyMode = true;
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) { back(); invalidate(); return true; }
        if (focus == null || hit(focus) == null) focus = defaultFocus();
        if (!wasKey && code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER) { invalidate(); return true; }  // first press shows the ring
        int dx = 0, dy = 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER: {
                Ui.Hit h = hit(focus);
                if (h != null) {
                    // OK on a cell = next cell, like Enter; on the last cell it goes to Calculate
                    if (focus.startsWith("cell:")) { if (!moveCell(1)) focus = "primary"; }
                    else h.run.run();
                }
                invalidate();
                return true;
            }
            default:
                return false;
        }
        if (dlgTitle != null && dy != 0 && dlgMax > 0) { dlgScroll = Math.max(0, Math.min(dlgMax, dlgScroll + dy * 60)); invalidate(); return true; }
        if (focus.startsWith("cell:")) {
            if (dy != 0) { editCell = focus; stepCell(-dy); return true; }   // ▲ = +5 dB, ▼ = -5 dB
            if (moveCell(dx)) { invalidate(); return true; }
            // ▲▼ edit the cells, so the arrows can't leave the grid downwards: ▶ past the last cell goes to the
            // pills under it (from there ▼ reaches the options and the buttons, ▲ comes back to the cells)
            if (dx > 0 && focus.equals("cell:R:" + (N - 1))) { focus = "minus"; invalidate(); return true; }
        }
        if (screen == Screen.CONFIGS && dy != 0 && focus.startsWith("cfg:") && configs != null) {
            int n = sel + dy;
            if (n >= 0 && n < configs.size()) { sel = n; focus = "cfg:" + n; invalidate(); return true; }
        }
        String next = nearest(hit(focus), dx, dy);
        if (next == null && screen == Screen.CHECK && dy != 0 && reportMax > 0) {   // B14: ▲▼ scroll the list
            reportScroll = Math.max(0, Math.min(reportMax, reportScroll + dy * 60));
            invalidate();
            return true;
        }
        if (next != null) {
            focus = next;
            if (next.startsWith("cell:")) editCell = next;
            if (next.startsWith("cfg:")) sel = Integer.parseInt(next.substring(4));
        }
        invalidate();
        return true;
    }

    /** ◀ ▶ across the cells; the L row's end runs on into the R row. False at the grid's ends. */
    private boolean moveCell(int dx) {
        if (dx == 0) return false;
        int i = cellIndex(focus) + dx;
        boolean l = focus.startsWith("cell:L");
        if (i >= 0 && i < N) focus = "cell:" + (l ? "L" : "R") + ":" + i;
        else if (i == N && l) focus = "cell:R:0";
        else if (i == -1 && !l) focus = "cell:L:" + (N - 1);
        else return false;
        editCell = focus;
        return true;
    }

    /** The closest control in that direction, favouring ones in line with this one. */
    private String nearest(Ui.Hit from, int dx, int dy) {
        if (from == null) return null;
        float fx = from.r.centerX(), fy = from.r.centerY();
        String best = null;
        float bestScore = Float.MAX_VALUE;
        for (Ui.Hit h : u.hits) {
            if (h.key == null || h.key.equals(from.key)) continue;
            if (dlgTitle != null && !h.key.startsWith("dlg:")) continue;
            float hx = h.r.centerX(), hy = h.r.centerY();
            float along = dx != 0 ? (hx - fx) * dx : (hy - fy) * dy;
            if (along <= 4) continue;
            float across = dx != 0 ? Math.abs(hy - fy) : Math.abs(hx - fx);
            boolean overlap = dx != 0 ? h.r.bottom > from.r.top && h.r.top < from.r.bottom
                                      : h.r.right > from.r.left && h.r.left < from.r.right;
            float score = along + (overlap ? 0 : across * 2.5f);
            if (score < bestScore) { bestScore = score; best = h.key; }
        }
        return best;
    }

    void back() {
        if (dlgTitle != null) { closeDialog(); return; }
        switch (screen) {
            case CONFIGS: a.finishApp(); break;
            case AUDIOGRAM: go(Screen.CONFIGS); break;
            case RESULT: go(Screen.AUDIOGRAM); break;
            case GUIDE: go(Screen.RESULT); break;
            case CHECK: go(madeHere ? Screen.RESULT : Screen.GUIDE); break;   // L4
            case IMPORT: go(Screen.CONFIGS); break;
            case SETTINGS: go(settingsFrom); break;
        }
    }

    // for MainActivity's save-name and the check
    String stamp() { return new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()); }
}
