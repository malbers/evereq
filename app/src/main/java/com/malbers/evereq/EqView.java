package com.malbers.evereq;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Every EverEQ screen, drawn on one canvas: configs (home), audiogram entry, the result, guided entry, the check,
 * import / export, settings, and the in-app sheets. 1.0.3 redesign: a 40 px header (back chip or the EVEREQ tag,
 * title, one line of metadata), the content, a 40 px footer (a reassurance caption left, at most one secondary and one
 * primary button right), status bars instead of "Done!" pop-ups, sheets instead of Android dialogs, lists that scroll.
 * Works by touch and by the remote: the arrows move a focus ring between controls, OK presses, Back goes back.
 * On the audiogram the arrows edit the cells (▲▼ = 5 dB). MainActivity does the I/O.
 */
final class EqView extends View {
    interface Actions {
        void reloadConfigs();
        /** 1.0.3: export the configs with these ids, one file each, to Download › EverEQ › exports. */
        void exportConfigs(Set<Integer> ids);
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
        /** 1.0.4 headphone lookup: the AutoEq index (from this player's cache, else one download). */
        void readAutoEqIndex();
        /** 1.0.4 headphone lookup: every AutoEq profile of one headphone, one small file each. */
        void readAutoEqProfiles(String name, List<AutoEq.Entry> entries);
        void runCheck();
        void openEverSignal();
        void inputChanged();
        void update();
        void checkUpdates();
        void toggleBeta();
        void finishApp();
        /** 1.0.2: Settings > Feedback (the screen Settings was opened from goes in the details). */
        void feedback(Screen from);
        /** B8 + B9: the activity remembers the screen and runs the phone link while the guide is up. */
        void screenChanged(Screen s);
    }

    /** B8: the short link the guide's QR carries (null = no home network address found). */
    String phoneUrl;
    boolean phoneStarting;

    enum Screen {
        CONFIGS("Configs"), AUDIOGRAM("Audiogram"), RESULT("Calculate"), GUIDE("Guide"), CHECK("Check"), SETTINGS("Settings"),
        IMPORT("Import"), APPS("Apps"), TINNITUS("Tinnitus");
        final String label;
        Screen(String label) { this.label = label; }
    }

    static final String DISCLAIMER = "Not a hearing aid or medical advice. Start at a low volume.";

    private final Ui u;
    private final Actions a;
    Screen screen = Screen.CONFIGS;
    private Screen settingsFrom = Screen.CONFIGS;

    // home
    List<EqConfigs.Config> configs;
    String configsError, readAt, model;
    boolean loading = true;
    private int sel;
    private boolean showBands;

    // audiogram entry (kept by MainActivity in the app's own storage)
    Double[] left = new Double[9], right = new Double[9];
    int strength = 50;
    double bass = 3;
    boolean perEar = true;
    /** 1.0.5 (experimental): the tinnitus filter, off unless picked on its own screen. */
    Tinnitus tinnitus = Tinnitus.NONE;
    private String editCell = "cell:L:0";

    /** 1.0.2 (L2): select this config id when the list next arrives (a config EverEQ just made). */
    Integer selectId;
    /** 1.0.2 (L3/L4): the config on the Check screen was made by Put on player (not entered by hand), and when. */
    boolean madeHere;
    String madeAt;

    // import / export
    List<ImportSources.Source> players;
    /** E2: every config in the export files in Download (null = not read yet). */
    List<ImportSources.Item> fileItems;
    static final ImportSources.Source FILES = new ImportSources.Source(ImportSources.FILES_LABEL, null, null);
    boolean searching, filesReading;
    ImportSources.Source src;
    List<ImportSources.Item> items;
    boolean itemsLoading;
    String itemsError;
    /** 1.0.4 headphone lookup (AutoEq): the index, what was typed, the matches, and the headphone picked (null = still searching). */
    static final String AUTOEQ_LABEL = "Headphone database (AutoEq)";
    static final ImportSources.Source AUTOEQ = new ImportSources.Source(AUTOEQ_LABEL, null, null);
    List<AutoEq.Entry> aeIndex;
    boolean aeLoading;
    String aeError, aeName, itemsNote;
    private String aeQuery = "";
    private List<String> aeMatches = new ArrayList<>();
    /** The real EditText is serving as the search box (drawn over the card); onDraw hides it when no search is on screen. */
    boolean searchOn;
    private boolean searchWanted;
    private int itemSel = -1;
    private boolean exportTab;
    /** 1.0.3: the configs left out of an export (all are in by default). */
    private final Set<Integer> exportOff = new HashSet<>();

    // result, guide, check
    Audiogram.Result result;
    Check.Report report;
    String checkName, checkError, checkReadAt;
    boolean checking;
    List<EqConfigs.Config> checkPick;

    // settings + updates
    boolean beta;
    String version = "";
    private String update;
    private int updateColor;
    static final int UPDATE_OFFER = Ui.OK, UPDATE_BUSY = Ui.ACCENT, UPDATE_FAILED = Ui.DANGER;
    private String checkStatus;
    private long checkStatusUntil;

    // 1.0.3 status bar (replaces the "Done!" pop-ups): shown at the top of one screen until you leave it
    private Screen barOn;
    private int barKind;
    private String barBold, barText;
    private List<String> barMore;

    // sheet (release notes, explainers, QR, confirm, name box, busy) and toast
    private String dlgTitle, dlgAction, dlgCancel, dlgQr;
    /** 1.0.5-beta.4: the version "Read on phone" opens (release notes only), and what closing the sheet goes back to. */
    private String dlgPhone;
    private Runnable dlgBack;
    private List<String> dlgLines;
    private Runnable dlgRun;
    private boolean dlgWide;
    private String toast;
    private long toastUntil;

    /** 1.0.3: the name box in a sheet is a real EditText laid over the canvas, so the player's keyboard works. */
    EditText input;
    private java.util.function.Function<String, String> inputOk;
    private java.util.function.Consumer<String> inputDone;
    private String inputError;
    private final RectF inputAt = new RectF();

    // remote focus
    private String focus;
    private boolean keyMode;

    // scrolling areas (id -> offset), registered while drawing
    private final Map<String, Float> offs = new HashMap<>();
    private final Map<String, Integer> wantRow = new HashMap<>();
    private static final class Area {
        final String id; final RectF r; final float max;
        Area(String id, RectF r, float max) { this.id = id; this.r = r; this.max = max; }
    }
    private final List<Area> areas = new ArrayList<>();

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
            for (int i = 0; i < list.size(); i++) if (list.get(i).id == selectId) { sel = i; wantRow.put("cfg", i); }
            selectId = null;
        }
        invalidate();
    }

    void setUpdate(String text, int color) { update = text; updateColor = color; invalidate(); }

    void checkStatus(String text, long ms) { checkStatus = text; checkStatusUntil = System.currentTimeMillis() + ms; invalidate(); postInvalidateDelayed(ms + 50); }

    void toast(String text, long ms) { toast = text; toastUntil = System.currentTimeMillis() + ms; invalidate(); postInvalidateDelayed(ms + 50); }

    /** 1.0.3: a status bar at the top of that screen (ok / warn / danger), with an optional Details sheet. */
    void bar(Screen on, int kind, String bold, String text, List<String> more) {
        barOn = on; barKind = kind; barBold = bold; barText = text; barMore = more;
        invalidate();
    }

    void showNotes(String title, List<String> lines, String action, Runnable run) {
        openSheet(title, lines, action, run, "Close", null, true);
        focus = action != null ? "dlg:action" : "dlg:cancel";
    }

    /** 1.0.5-beta.4 (as in EverSignal): release notes with "Read on phone", a QR to that version's page on GitHub. */
    void showReleaseNotes(String title, List<String> lines, String action, Runnable run, String version) {
        showNotes(title, lines, action, run);
        dlgPhone = version;
    }

    /** The QR in place of the notes; Back or Close returns to them, scrolled where they were. */
    private void readOnPhone() {
        String title = dlgTitle, action = dlgAction, version = dlgPhone;
        List<String> lines = dlgLines;
        Runnable run = dlgRun;
        float at = off("dlg");
        showQr("Read on your phone", "Scan the code for the full release notes, with how to use what's new.\n\n"
            + "They open in your phone's browser, so you can translate them there too.", ReleaseNotes.releaseUrl(version));
        dlgBack = () -> {
            showReleaseNotes(title, lines, action, run, version);
            offs.put("dlg", at);
            focus = "dlg:phone";
        };
    }

    /** A confirm: the safe choice (Cancel) has the focus, so the remote's OK cancels. */
    void confirm(String title, String message, String action, Runnable run) {
        openSheet(title, split(message), action, run, "Cancel", null, false);
        focus = "dlg:cancel";
    }

    /** beta.1-4: a working sheet with no buttons ("Importing …"); replaced when the work ends. */
    void busy(String title, String message) {
        List<String> l = new ArrayList<>();
        l.add(message);
        openSheet(title, l, null, null, null, null, false);
        focus = null;
    }

    /** B15: a short message with a QR to a web page (read on the phone), and Close. */
    void showQr(String title, String message, String url) {
        openSheet(title, split(message), null, null, "Close", url, true);
        focus = "dlg:cancel";
    }

    /**
     * 1.0.3: a sheet with a NAME box (replaces the Android dialog): title, explanation, the box pre-filled with the
     * suggestion, Cancel and the action. ok returns a problem to show under the box, or null to close.
     */
    void ask(String title, String message, String value, String action, java.util.function.Function<String, String> check,
             java.util.function.Consumer<String> ok) {
        openSheet(title, split(message), action, () -> { }, "Cancel", null, false);
        inputOk = check; inputDone = ok; inputError = null;
        if (input != null) {
            input.setText(value);
            input.setVisibility(View.VISIBLE);
            input.selectAll();
            input.requestFocus();
            inputAt.setEmpty();
        }
        focus = "dlg:action";
    }

    private static List<String> split(String message) {
        List<String> lines = new ArrayList<>();
        for (String l : message.split("\n")) lines.add(l);
        return lines;
    }

    private void openSheet(String title, List<String> lines, String action, Runnable run, String cancel, String qr, boolean wide) {
        hideInput();
        dlgTitle = title; dlgLines = lines; dlgAction = action; dlgRun = run; dlgCancel = cancel; dlgQr = qr; dlgWide = wide;
        dlgPhone = null; dlgBack = null;
        offs.put("dlg", 0f);
        invalidate();
    }

    boolean dialogOpen() { return dlgTitle != null; }

    private void closeDialog() {
        hideInput();
        dlgTitle = null; dlgLines = null; dlgRun = null; dlgQr = null; dlgPhone = null; focus = null;
        Runnable back = dlgBack;
        dlgBack = null;
        if (back != null) back.run();
        invalidate();
    }

    /** Closes whatever sheet is open (MainActivity: the busy sheet when the work ends). */
    void closeSheet() { closeDialog(); }

    private void hideInput() {
        inputOk = null; inputDone = null; inputError = null;
        if (input != null && input.getVisibility() == View.VISIBLE) {
            input.setVisibility(View.GONE);
            android.view.inputmethod.InputMethodManager im =
                (android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.hideSoftInputFromWindow(input.getWindowToken(), 0);
            requestFocus();
        }
    }

    /** The sheet's action (also the keyboard's Done key). */
    void sheetConfirm() {
        if (dlgTitle == null) return;
        if (inputOk != null) {
            String text = input == null ? "" : input.getText().toString().trim();
            String problem = inputOk.apply(text);
            if (problem != null) { inputError = problem; invalidate(); return; }
            java.util.function.Consumer<String> done = inputDone;
            closeDialog();
            if (done != null) done.accept(text);
            return;
        }
        Runnable r = dlgRun;
        closeDialog();
        if (r != null) r.run();
    }

    /** ▼ from the name box: on to the sheet's buttons. */
    void focusSheetButtons() {
        requestFocus();
        keyMode = true;
        focus = "dlg:action";
        invalidate();
    }

    void go(Screen to) {
        if (to == Screen.SETTINGS && screen != Screen.SETTINGS && screen != Screen.APPS) settingsFrom = screen;
        if (to == Screen.CONFIGS && screen != Screen.CONFIGS) { loading = true; a.reloadConfigs(); }   // L2: always fresh
        if (to == Screen.CHECK) offs.put("report", 0f);
        if (barOn != null && to != barOn) barOn = null;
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

    /** Something to calculate from: an audiogram, or the tinnitus filter on its own. */
    boolean hasInput() { return hasEntry() || tinnitus.on(); }

    private int filledCount() {
        int n = 0;
        for (Double v : left) if (v != null) n++;
        for (Double v : right) if (v != null) n++;
        return n;
    }

    /** The result from the current entry (no screen change). */
    void computeResult() {
        result = Audiogram.calculate(left, right, perEar, strength, 10, bass, tinnitus);
        report = null; checkPick = null; checkError = null;
    }

    void calculate() {
        computeResult();
        checkName = null;   // 1.0.5: a new result is never checked against the config made from an earlier one
        go(Screen.RESULT);
    }

    // ================================================================ frame

    private static final float CT = 64, CB = 336, FOOT_Y = 344;
    private float xr() { return u.W - Ui.PAD; }

    @Override protected void onDraw(Canvas c) {
        u.begin(c, getWidth(), getHeight());
        areas.clear();
        searchWanted = false;
        switch (screen) {
            case CONFIGS: drawConfigs(); break;
            case AUDIOGRAM: drawAudiogram(); break;
            case RESULT: drawResult(); break;
            case GUIDE: drawGuide(); break;
            case CHECK: drawCheck(); break;
            case SETTINGS: drawSettings(); break;
            case IMPORT: drawImport(); break;
            case APPS: drawApps(); break;
            case TINNITUS: drawTinnitus(); break;
        }
        if (searchOn && !searchWanted) hideSearchInput();   // 1.0.4: the search box left the screen: the keyboard goes too
        if (toast != null && System.currentTimeMillis() < toastUntil) drawToast();
        if (dlgTitle != null) drawSheet();
        if (keyMode) {
            if (focus == null || hit(focus) == null) focus = defaultFocus();
            Ui.Hit h = hit(focus);
            if (h != null && !(input != null && input.hasFocus())) u.focusRing(h.r);
        }
    }

    private Ui.Hit hit(String key) {
        if (key == null) return null;
        for (Ui.Hit h : u.hits) if (key.equals(h.key)) return h;
        return null;
    }

    private String defaultFocus() {
        if (dlgTitle != null) {
            if (inputOk != null) return "dlg:action";
            return dlgRun != null && !"Cancel".equals(dlgCancel) ? "dlg:action" : "dlg:cancel";
        }
        if (screen == Screen.AUDIOGRAM) return editCell;
        if (hit("primary") != null) return "primary";
        for (Ui.Hit h : u.hits) if (h.key != null) return h.key;
        return null;
    }

    /** Where Back (and the back chip) goes from this screen. */
    private Screen backTarget() {
        switch (screen) {
            case AUDIOGRAM: case IMPORT: return Screen.CONFIGS;
            case RESULT: case TINNITUS: return Screen.AUDIOGRAM;
            case GUIDE: return Screen.RESULT;
            case CHECK: return madeHere ? Screen.RESULT : Screen.GUIDE;   // L4
            case SETTINGS: return settingsFrom;
            case APPS: return Screen.SETTINGS;
            default: return null;
        }
    }

    /** The back chip names the screen it goes to (Michael 12/16: the real previous screen). */
    static String chipLabel(Screen s) {
        switch (s) {
            case AUDIOGRAM: return "Audiogram";
            case RESULT: return "Results";
            case GUIDE: return "Steps";
            case CHECK: return "Check";
            case SETTINGS: return "Settings";
            case IMPORT: return "Import / export";
            default: return "Configs";
        }
    }

    /** Header with the back chip (every screen but home). Returns where the title ends. */
    private float head(String title) {
        Screen to = backTarget();
        String l = chipLabel(to == null ? Screen.CONFIGS : to);
        float cw = 12 + 16 + 6 + u.measure(l, 14, u.s600) + 16;
        u.strokeRect(Ui.PAD, 16, cw, Ui.CTRL_H, Ui.R, Ui.LINE, 1.5f);
        u.icon(Ui.Icon.CHEVRON_LEFT, Ui.PAD + 12, 28, 16, Ui.INK);
        u.middle(l, Ui.PAD + 34, 16, Ui.CTRL_H, 14, u.s600, Ui.INK, 200);
        u.hit(Ui.PAD, 16, cw, Ui.CTRL_H, "back", this::back);
        float tx = Ui.PAD + cw + 12;
        u.middle(title, tx, 16, Ui.CTRL_H, 20, u.s600, Ui.INK, 420);
        return tx + u.measure(title, 20, u.s600);
    }

    /** Home's header: the small EVEREQ label and the title. */
    private void headHome(String title) {
        u.label("EVEREQ", Ui.PAD, 40, Ui.MUTED);
        u.middle(title, Ui.PAD + u.labelWidth("EVEREQ") + 12, 16, Ui.CTRL_H, 20, u.s600, Ui.INK, 400);
    }

    /** The right side of the header: the update pill (when there is one) and one line of mono metadata, ending at xr. */
    private void headerRight(String text, float xr) {
        if (text != null) {
            u.middle(text, xr - u.measure(text, 12, u.m400), 16, Ui.CTRL_H, 12, u.m400, Ui.MUTED, 400);
            xr -= u.measure(text, 12, u.m400) + 12;
        }
        if (update != null) {
            float w = u.measure(update, 13, u.s600) + 24;
            u.strokeRect(xr - w, 21, w, 30, Ui.R, Ui.LINE, 1.5f);
            u.centered(update, xr - w, 21, w, 30, 13, u.s600, updateColor);
            u.hit(xr - w, 16, w, 40, "update", a::update);
        }
    }

    /** Footer: the caption bottom left (two lines at most), a secondary then the primary bottom right. */
    private void footer(String note, String sec, Ui.Icon secIcon, String secKey, Runnable secRun,
                        String pri, Ui.Icon priIcon, Runnable priRun) {
        footerMany(note, sec == null ? new String[0] : new String[]{sec}, new Ui.Icon[]{secIcon}, new String[]{secKey},
            new Runnable[]{secRun}, pri, priIcon, priRun);
    }

    /** Secondaries in reading order (the last one sits next to the primary). */
    private void footerMany(String note, String[] secs, Ui.Icon[] secIcons, String[] secKeys, Runnable[] secRuns,
                        String pri, Ui.Icon priIcon, Runnable priRun) {
        float x = xr();
        if (pri != null) { x -= u.buttonWidth(pri, priIcon); u.button(pri, priIcon, x, FOOT_Y, true, "primary", priRun); x -= 8; }
        for (int i = secs.length - 1; i >= 0; i--) {
            x -= u.buttonWidth(secs[i], secIcons[i]);
            u.button(secs[i], secIcons[i], x, FOOT_Y, false, secKeys[i], secRuns[i]);
            x -= 8;
        }
        if (note == null || note.isEmpty()) return;
        float maxW = x - Ui.PAD - 16;
        List<String> lines = u.wrap(note, 12, u.s400, maxW);
        if (lines.size() == 1) u.middle(note, Ui.PAD, FOOT_Y, Ui.CTRL_H, 12, u.s400, Ui.MUTED, maxW);
        else {
            u.text(lines.get(0), Ui.PAD, FOOT_Y + 17, 12, u.s400, Ui.MUTED, maxW);
            StringBuilder rest = new StringBuilder();
            for (int i = 1; i < lines.size(); i++) rest.append(i > 1 ? " " : "").append(lines.get(i));
            u.text(rest.toString(), Ui.PAD, FOOT_Y + 33, 12, u.s400, Ui.MUTED, maxW);
        }
    }

    /** The status bar for this screen, if any; returns the content top below it. */
    private float drawBar(float y) {
        if (barOn != screen || barText == null) return y;
        float w = xr() - Ui.PAD, pw = barMore != null ? u.pillWidth("Details") + 12 : 0;
        float h = u.statusBar(Ui.PAD, y, w - pw, barKind, barBold, barText);
        if (barMore != null) {
            float px = xr() - u.pillWidth("Details");
            final List<String> more = barMore;
            u.pill("Details", px, y + (h - 30) / 2, "bar:more", () -> showNotes(barBold != null ? barBold : "Details", more, null, null));
        }
        return y + h + 8;
    }

    // ---------------------------------------------------------------- scrolling

    private float off(String id) { Float f = offs.get(id); return f == null ? 0 : f; }

    /** Registers a scrolling area (for drag, wheel and remote), clamps and returns its offset. */
    private float scrollArea(String id, float x, float y, float w, float h, float content) {
        float max = Math.max(0, content - h);
        float o = Math.max(0, Math.min(off(id), max));
        offs.put(id, o);
        areas.add(new Area(id, new RectF(u.X(x), u.Y(y), u.X(x + w), u.Y(y + h)), max));
        return o;
    }

    /** Keeps row i of a list (rows every step, rowH tall) inside its area, when the remote asked for it. */
    private void keepVisible(String id, float step, float rowH, float areaH) {
        Integer i = wantRow.remove(id);
        if (i == null) return;
        float top = i * step, o = off(id);
        if (top < o) o = top;
        if (top + rowH > o + areaH) o = top + rowH - areaH;
        offs.put(id, o);
    }

    private void clip(float x, float y, float w, float h) {
        u.c.save();
        u.c.clipRect(u.X(x), u.Y(y), u.X(x + w), u.Y(y + h));
    }

    /** Only rows that show take taps and remote focus. */
    private void rowHit(float x, float y, float w, float h, float top, float bottom, String key, Runnable r) {
        float t = Math.max(y, top), b = Math.min(y + h, bottom);
        if (b - t >= Math.min(h, 24)) u.hit(x, t, w, b - t, key, r);
    }

    // ---------------------------------------------------------------- home: the configs

    private void drawConfigs() {
        headHome("EQ configs");
        float gx = xr() - 40;
        u.iconButton(Ui.Icon.GEAR, gx, 16, 40, "settings", () -> go(Screen.SETTINGS));
        headerRight(model, gx - 8);
        float y0 = drawBar(CT);
        if (loading) {
            u.text("Reading the EQ configs…", Ui.PAD, y0 + 24, 14, u.s500, Ui.MUTED, 600);
        } else if (configs == null) {
            float w = xr() - Ui.PAD;
            u.card(Ui.PAD, y0, w, 120);
            u.label("COULDN'T READ THE EQ CONFIGS", Ui.PAD + 16, y0 + 24, Ui.DANGER);
            u.para(configsError == null ? "The player didn't answer." : configsError, Ui.PAD + 16, y0 + 30, 14, u.s400, Ui.INK, w - 32, 20);
            u.pill("Try again", Ui.PAD + 16, y0 + 78, "retry", () -> { loading = true; invalidate(); a.reloadConfigs(); });
        } else if (configs.isEmpty()) {
            u.text("No EQ configs on this player yet.", Ui.PAD, y0 + 24, 14, u.s500, Ui.MUTED, 600);
        } else {
            drawConfigList(y0);
            drawConfigCard(configs.get(sel), Ui.PAD + 250 + 8, y0, xr() - (Ui.PAD + 250 + 8), CB - y0);
        }
        footer("Your configs are never changed or deleted.", "Import / export", Ui.Icon.SWAP, "import", this::openImport,
            "New from audiogram", Ui.Icon.PLUS, () -> go(Screen.AUDIOGRAM));
    }

    private static final float ROW = 40, STEP = 48;

    private void drawConfigList(float y0) {
        float x = Ui.PAD, w = 250;
        u.label("ON THIS PLAYER", x, y0 + 12, Ui.MUTED);
        float top = y0 + 24, bottom = CB - 24, h = bottom - top;
        int n = configs.size();
        keepVisible("cfg", STEP, ROW, h);
        float o = scrollArea("cfg", x, top, w, h, n * STEP - 8);
        clip(x - 4, top, w + 8, h);
        for (int i = 0; i < n; i++) {
            float y = top + i * STEP - o;
            if (y > bottom || y + ROW < top) continue;
            EqConfigs.Config cf = configs.get(i);
            boolean on = i == sel;
            u.row(x, y, w, ROW, on);
            String g = listLabel(cf);
            float gw = u.measure(g, 12, u.m400);
            u.middle(cf.name, x + 12, y, ROW, 14, on ? u.s600 : u.s400, Ui.INK, w - 24 - gw - 8);
            u.middle(g, x + w - 12 - gw, y, ROW, 12, u.m400, Ui.MUTED, gw + 2);
            final int idx = i;
            rowHit(x, y, w, ROW, top, bottom, "cfg:" + i, () -> { sel = idx; invalidate(); });
        }
        if (o < n * STEP - 8 - h - 1) u.fadeBottom(x - 4, bottom - 28, w + 8, 28, Ui.BG);
        u.c.restore();
        u.text(n + (n == 1 ? " config" : " configs") + " · read " + readAt, x, CB - 4, 12, u.m400, Ui.MUTED, w);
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

    private void drawConfigCard(EqConfigs.Config cf, float x, float y, float w, float h) {
        u.card(x, y, w, h);
        float ix = x + 16, iw = w - 32;
        float segW = u.segmentedWidth(new String[]{"Curve", "Bands"});
        u.segmented(x + w - 16 - segW, y + 12, 34, new String[]{"Curve", "Bands"}, showBands ? 1 : 0, "view:",
            i -> { showBands = i == 1; invalidate(); });
        u.text(cf.name, ix, y + 12 + 17, 16, u.s600, Ui.INK, iw - segW - 12);
        // legend: ✕ Left solid, ○ Right dashed, then EQ gain and what else is on
        float ly = y + 12 + 22 + 13, lx = ix;
        boolean on = cf.eqOnLeft || cf.eqOnRight;
        u.swatch(lx, ly - 4, 14, Ui.EAR_L, false);
        lx += 19;
        u.text("Left", lx, ly, 12.5f, u.s400, Ui.MUTED, 60);
        lx += u.measure("Left", 12.5f, u.s400) + 10;
        if (cf.independent) {
            u.swatch(lx, ly - 4, 14, Ui.EAR_R, true);
            lx += 19;
            u.text("Right", lx, ly, 12.5f, u.s400, Ui.MUTED, 60);
            lx += u.measure("Right", 12.5f, u.s400) + 6;
        }
        u.text("·", lx, ly, 12.5f, u.s400, Ui.MUTED, 10);
        lx += 10;
        u.text("EQ gain", lx, ly, 12.5f, u.s400, Ui.MUTED, 60);
        lx += u.measure("EQ gain", 12.5f, u.s400) + 5;
        String g = Check.db(cf.eqGainLeft) + (cf.independent && Math.abs(cf.eqGainLeft - cf.eqGainRight) > 0.05 ? " / " + Check.db(cf.eqGainRight) : "");
        u.text(g, lx, ly, 12.5f, u.m500, Ui.INK, Math.max(40, (x + w - 16 - segW - 12) - lx));
        lx += u.measure(g, 12.5f, u.m500) + 6;
        List<String> extra = new ArrayList<>();
        if (!on) extra.add("Parametric EQ off");
        if (cf.graphicOn) extra.add("Graphic EQ on");
        if (cf.firOn) extra.add("FIR on");
        if (cf.loudnessOn) extra.add("Loudness on");
        float cy = y + 12 + 22 + 18 + 12;
        if (!extra.isEmpty()) {
            // Q1 (device test 12/16): never under the Curve | Bands toggle: inline if it fits beside it, else its own line
            String ex = "· " + String.join(", ", extra);
            float room = (x + w - 16 - segW - 12) - lx;
            if (u.measure(ex, 12.5f, u.s400) <= room) u.text(ex, lx, ly, 12.5f, u.s400, on ? Ui.MUTED : Ui.WARN, room);
            else {
                u.text(String.join(", ", extra), ix, ly + 17, 12.5f, u.s400, on ? Ui.MUTED : Ui.WARN, iw);
                cy += 17;
            }
        }
        float ch = y + h - 12 - cy;
        if (showBands) bandTable(cf, ix, cy, iw, ch);
        else {
            boolean dim = !on && !flat(cf);   // B3: bands set but Parametric EQ switched off: dimmed, and say so
            curves(ix, cy, iw, ch, cf.left, cf.independent ? cf.right : null, dim, true);
            if (dim) u.text("Bands set, but Parametric EQ is switched off", ix, cy + 14, 13, u.s500, Ui.WARN, iw);
        }
    }

    private void bandTable(EqConfigs.Config cf, float x, float y, float w, float h) {
        float c0 = x, c1 = x + 100, c2 = x + 100 + (w - 100) / 2;
        u.label("BAND", c0, y + 12, Ui.MUTED);
        u.label(cf.independent ? "✕ LEFT  GAIN · Q" : "GAIN · Q", c1, y + 12, cf.independent ? Ui.EAR_L : Ui.MUTED);
        if (cf.independent) u.label("○ RIGHT  GAIN · Q", c2, y + 12, Ui.EAR_R);
        int n = Math.min(10, cf.left.length);
        float rh = Math.min(22, (h - 22) / Math.max(1, n));
        float colW = (w - 100) / 2 - 10;
        for (int i = 0; i < n; i++) {
            float ry = y + 22 + (i + 1) * rh - 5;
            EqConfigs.PBand l = cf.left[i];
            u.text(Check.hz(l.fc), c0, ry, 13, u.m400, Ui.MUTED, 96);
            gainBar(c1, ry, colW, l.gain, cf.independent ? Ui.EAR_L : Ui.ACCENT);
            u.text(cell(l), c1, ry, 13, u.m400, Math.abs(l.gain) < 0.05 ? Ui.MUTED : Ui.INK, (w - 100) / 2);
            if (cf.independent && i < cf.right.length) {
                EqConfigs.PBand r = cf.right[i];
                gainBar(c2, ry, colW, r.gain, Ui.EAR_R);
                u.text(cell(r), c2, ry, 13, u.m400, Math.abs(r.gain) < 0.05 ? Ui.MUTED : Ui.INK, (w - 100) / 2);
            }
        }
    }

    /**
     * Q2 (Michael, device test 12/16): a magnitude bar behind a gain, in that column's ear colour at low strength,
     * to scale 0 to 15 dB (the player's PEQ limit). 0.0 gets no bar. Size, never red or orange by size: orange is the
     * right ear and red is a failed check.
     */
    private void gainBar(float x, float baseline, float colW, double gain, int col) {
        double g = Math.min(15, Math.abs(gain));
        if (g < 0.05) return;
        float len = (float) (colW * g / 15.0);
        u.roundRect(x - 4, baseline - 12, Math.max(3, len + 4), 16, 2, (col & 0x00FFFFFF) | 0x3D000000);
    }

    private static String cell(EqConfigs.PBand b) {
        String t = Check.db(b.gain) + " · Q " + Check.q(b.q);
        if (b.bypass) t += " · bypass";
        else if (b.type != EqConfigs.PEAK && Math.abs(b.gain) > 0.05) t += " · not Peak";
        return t;
    }

    private static final double[] TICKS = {63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    private static final String[] TICK_NAMES = {"63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"};

    /**
     * Curves on a true log frequency axis (20 Hz to 20 kHz), ticks at their real positions, a 0 dB line with "0 dB" at
     * its right end just below it. Left solid, right dashed, both 2.25 wide.
     */
    private void curves(float x, float y, float w, float h, Object leftBands, Object rightBands, boolean dim, boolean full) {
        int n = 160;
        double[] f = Curve.freqs(n);
        double[] l = new double[n], r = rightBands == null ? null : new double[n];
        double top = 6, bottom = -1;
        for (int i = 0; i < n; i++) {
            l[i] = leftBands instanceof EqConfigs.PBand[] ? Curve.row(f[i], (EqConfigs.PBand[]) leftBands) : Curve.row(f[i], (Audiogram.Band[]) leftBands);
            top = Math.max(top, l[i]); bottom = Math.min(bottom, l[i]);
            if (r != null) {
                r[i] = rightBands instanceof EqConfigs.PBand[] ? Curve.row(f[i], (EqConfigs.PBand[]) rightBands) : Curve.row(f[i], (Audiogram.Band[]) rightBands);
                top = Math.max(top, r[i]); bottom = Math.min(bottom, r[i]);
            }
        }
        top = Math.ceil(top + 1); bottom = Math.floor(bottom - 0.5);
        float ph = h - 20;   // plot height (tick labels below)
        if (full) {
            for (double t : TICKS) {
                float tx = (float) (x + w * Math.log(t / 20) / Math.log(1000));
                u.line(tx, y, tx, y + ph, Ui.LINE, 1);
            }
            for (int db = 5; db < top; db += 5) {
                float gy = (float) (y + ph * ((top - db) / (top - bottom)));
                u.line(x, gy, x + w, gy, Ui.LINE, 1);
            }
        }
        float zeroY = (float) (y + ph * (top / (top - bottom)));
        u.line(x, zeroY, x + w, zeroY, 0x808D9CAD, 1.5f);
        if (full) u.textRight("0 dB", x + w - 2, zeroY + 13, 11, u.m400, Ui.MUTED);   // B13: right end, below the line
        float[] xs = new float[n], ly = new float[n], ry = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = x + w * i / (float) (n - 1);
            ly[i] = (float) (y + ph * ((top - l[i]) / (top - bottom)));
            if (r != null) ry[i] = (float) (y + ph * ((top - r[i]) / (top - bottom)));
        }
        u.poly(xs, ly, dim ? 0x666AA9FF : Ui.EAR_L, 2.25f, false);
        if (r != null) u.poly(xs, ry, dim ? 0x66FF9F43 : Ui.EAR_R, 2.25f, true);
        float lb = y + h - 3;
        if (full) {
            for (int i = 0; i < TICKS.length; i++) {
                float tx = (float) (x + w * Math.log(TICKS[i] / 20) / Math.log(1000));
                if (tx + 14 > x + w + 6) continue;
                u.centered(TICK_NAMES[i], tx - 20, lb - 13, 40, 16, 11, u.m400, Ui.MUTED);
            }
        } else {   // the small shape: 20 Hz at the left, 1 kHz and 8k at their places
            u.text("20 Hz", x, lb, 11, u.m400, Ui.MUTED, 60);
            float k1 = (float) (x + w * Math.log(1000 / 20.0) / Math.log(1000)), k8 = (float) (x + w * Math.log(8000 / 20.0) / Math.log(1000));
            u.centered("1 kHz", k1 - 25, lb - 13, 50, 16, 11, u.m400, Ui.MUTED);
            u.centered("8k", k8 - 20, lb - 13, 40, 16, 11, u.m400, Ui.MUTED);
        }
    }

    // ---------------------------------------------------------------- audiogram entry

    private static final String[] COL = {"250", "500", "1k", "1.5k", "2k", "3k", "4k", "6k", "8k"};
    private static final int N = Audiogram.FREQS.length;
    private static final float GX = Ui.PAD + 58, CELL_W = 40, CELL_H = 36, CELL_STEP = 46;

    private void drawAudiogram() {
        head("Enter your audiogram");
        headerRight("▲▼ = 5 dB", xr());
        float y = drawBar(CT);
        for (int i = 0; i < N; i++) u.centered(COL[i], GX + i * CELL_STEP, y, CELL_W, 16, 12, u.m400, Ui.MUTED);
        cellRow("L", left, y + 22);
        cellRow("R", right, y + 64);
        // the stepper: visible buttons for touch and phone-mirror users (the remote's ▲▼ do the same)
        float sx = GX, ty = y + 106;
        sx += tool("−5 dB", sx, ty, "minus", () -> stepCell(-1)) + 8;
        sx += tool("+5 dB", sx, ty, "plus", () -> stepCell(1)) + 8;
        sx += tool("Not tested", sx, ty, "clear", this::clearCell) + 8;
        // B11: a fresh start is one tap, behind a confirm (Cancel focused)
        tool("Clear all", sx, ty, "clearall", !hasEntry() ? null : () -> confirm("Clear the whole audiogram?",
            "All " + filledCount() + " values on both ears are removed from EverEQ.\n\nYour EQ configs on the player are not touched.",
            "Clear all", () -> { java.util.Arrays.fill(left, null); java.util.Arrays.fill(right, null); a.inputChanged(); invalidate(); }));
        float py = ty + 30 + 12, sh = Math.min(36, (CB - py - 2 * 6) / 3f);
        optionRow("STRENGTH", py, sh, new String[]{"50% gentle", "100% full"}, strength == 50 ? 0 : 1,
            i -> { strength = i == 0 ? 50 : 100; a.inputChanged(); });
        optionRow("BASS LIFT", py + sh + 6, sh, new String[]{"+3 dB", "+2 dB", "Off"}, bass == 3 ? 0 : bass == 2 ? 1 : 2,
            i -> { bass = i == 0 ? 3 : i == 1 ? 2 : 0; a.inputChanged(); });
        optionRow("EARS", py + 2 * (sh + 6), sh, new String[]{"Each ear its own", "Average both"}, perEar ? 0 : 1,
            i -> { perEar = i == 0; a.inputChanged(); });
        float cx = GX + N * CELL_STEP - 6 + 16;
        audiogramChart(cx, y, xr() - cx, CB - y);
        String tin = tinnitus.mode == Tinnitus.OFF ? "off" : !tinnitus.on() ? "no pitch set"
            : tinnitus.mode == Tinnitus.BOOST ? "boost" : "notch";
        footer(hasEntry() ? DISCLAIMER : DISCLAIMER + " No audiogram? Tap Tinnitus to use that filter on its own.",
            "Tinnitus: " + tin, null, "tinnitus", () -> go(Screen.TINNITUS), "Calculate", null, this::calculate);
    }

    // ---------------------------------------------------------------- the tinnitus filter (1.0.5, experimental)

    private void drawTinnitus() {
        head("Tinnitus filter");
        headerRight("experimental", xr());
        float y = drawBar(CT), h = CB - y, x = Ui.PAD, w = (xr() - x) * 0.5f - 4;
        u.card(x, y, w, h);
        u.label("FILTER", x + 16, y + 24, Ui.MUTED);
        u.segmented(x + 16, y + 34, 40, new String[]{"Off", "Notch", "Boost"}, tinnitus.mode, "tin:mode:",
            i -> setTinnitus(new Tinnitus(i, tinnitus.left, tinnitus.right)));
        u.label("YOUR TINNITUS PITCH", x + 16, y + 104, Ui.MUTED);
        if (perEar) {
            pitchRow("L", "✕ Left", Ui.EAR_L, tinnitus.left, x + 16, y + 116, p -> setTinnitus(new Tinnitus(tinnitus.mode, p, tinnitus.right)));
            pitchRow("R", "○ Right", Ui.EAR_R, tinnitus.right, x + 16, y + 164, p -> setTinnitus(new Tinnitus(tinnitus.mode, tinnitus.left, p)));
        } else pitchRow("B", "Both", Ui.INK, tinnitus.shared(), x + 16, y + 116, p -> setTinnitus(new Tinnitus(tinnitus.mode, p, p)));
        u.iconButton(Ui.Icon.HELP, x + w - 8 - 36, y + 6, 36, "tin:help", this::explainTinnitus);
        String alone = hasEntry() ? "" : " No audiogram needed. This works on its own.";   // beta.3 (Michael: "didn't realize that")
        u.para(tinnitus.mode == Tinnitus.OFF ? "Notch takes 15 dB out at your pitch. Boost adds up to 4 dB." + alone
            : !tinnitus.on() ? "Set a pitch, or nothing happens." + alone
            : !hasEntry() ? (tinnitus.mode == Tinnitus.NOTCH ? "Takes 15 dB out at your pitch." : "Adds up to 4 dB at your pitch.") + alone
            : tinnitus.mode == Tinnitus.NOTCH ? "Takes 15 dB out at your pitch. That undoes your hearing boost there too."
            : "Adds up to 4 dB at your pitch, never past +10 dB in total.",
            x + 16, y + 210, 13, u.s400, Ui.MUTED, w - 32, 18);

        float rx = x + w + 8, rw = xr() - rx;
        u.card(rx, y, rw, h);
        u.label("WHAT DOES YOURS SOUND LIKE?", rx + 16, y + 24, Ui.MUTED);
        float ty = y + 32;
        for (String[] s : Tinnitus.SOUNDS) {
            ty += 23;
            u.text(s[0], rx + 16, ty - 6, 13, u.m500, Ui.INK, 74);
            u.text(s[1], rx + 16 + 78, ty - 6, 13, u.s400, Ui.INK, rw - 32 - 78);
        }
        u.para(Tinnitus.CHECK_IT, rx + 16, ty + 6, 13, u.s400, Ui.MUTED, rw - 32, 18);
        u.pill("Test tones", rx + 16, y + h - 12 - 30, "tin:tones", () -> showQr("Find your pitch with test tones",
            "Scan the code: the tones are on EverEQ's page. Play them on your phone, a computer or this player.\n\n"
            + "Use headphones and turn this EQ off. Set a comfortable volume on the 3 kHz tone, then leave it alone. "
            + "Pick the tone closest to your ringing. Never turn it up for a tone you can't hear.", Tinnitus.TONES_URL));
        footer(Tinnitus.WARNING, null, null, null, null, "Done", null, () -> go(Screen.AUDIOGRAM));
    }

    private void explainTinnitus() {
        List<String> l = new ArrayList<>();
        l.add("# Notch");
        l.add("Takes 15 dB out of a narrow band (half an octave) at your pitch. With an audiogram, that undoes your hearing "
            + "boost around that pitch, so music sounds softer or duller there.");
        l.add("# Boost");
        l.add("Lifts that same band by up to 4 dB. With an audiogram, the total there never goes past +10 dB. EQ GAIN goes "
            + "down by what the boost adds.");
        l.add("# Good to know");
        l.add("• Only one ear? Leave the other on None.");
        l.add("• No audiogram? The filter works on its own, without the bass lift.");
        l.add("• Compare with your normal EQ: same song, same volume, a few minutes each. Then a minute of silence.");
        l.add("• Ringing in one ear only, in time with your heartbeat, or that came on suddenly? See a doctor.");
        l.add("• " + Tinnitus.WARNING);
        showNotes("The tinnitus filter", l, null, null);
    }

    private void setTinnitus(Tinnitus t) { tinnitus = t; a.inputChanged(); invalidate(); }

    /** One ear's pitch: the value between − and +, then None. */
    private void pitchRow(String key, String label, int col, Integer pitch, float x, float y, java.util.function.Consumer<Integer> set) {
        u.middle(label, x, y, 40, 14, u.s600, col, 60);
        float px = x + 64;
        pitchButton("−", px, y, "tin:" + key + ":minus", () -> set.accept(Tinnitus.step(pitch, -1)));
        u.card(px + 48, y, 84, 40);
        u.centered(pitch == null ? "None" : Check.hz(pitch), px + 48, y, 84, 40, 14, u.m500, pitch == null ? Ui.MUTED : Ui.INK);
        pitchButton("+", px + 140, y, "tin:" + key + ":plus", () -> set.accept(Tinnitus.step(pitch, 1)));
        tool("None", px + 192, y + 5, "tin:" + key + ":none", pitch == null ? null : () -> set.accept(null));
    }

    private void pitchButton(String label, float x, float y, String key, Runnable r) {
        u.strokeRect(x, y, 40, 40, Ui.R, Ui.LINE, 1.5f);
        u.centered(label, x, y, 40, 40, 18, u.s600, Ui.INK);
        u.hit(x, y, 40, 40, key, r);
    }

    /** A 30 px tool button (outlined, ink text). Disabled when r is null. */
    private float tool(String label, float x, float y, String key, Runnable r) {
        float w = u.measure(label, 14, u.s600) + 24;
        u.strokeRect(x, y, w, 30, Ui.R, Ui.LINE, 1.5f);
        u.centered(label, x, y, w, 30, 14, u.s600, r == null ? Ui.MUTED : Ui.INK);
        if (r != null) u.hit(x, y - 5, w, 40, key, r);
        return w;
    }

    private void optionRow(String label, float y, float h, String[] labels, int selected, Ui.IntRun run) {
        u.label(label, Ui.PAD, y + h / 2 + 4, Ui.MUTED);
        u.segmented(Ui.PAD + 92, y, h, labels, selected, "opt:" + label + ":", i -> { run.run(i); invalidate(); });
    }

    private void cellRow(String ear, Double[] vals, float y) {
        boolean l = ear.equals("L");
        u.middle(l ? "✕ Left" : "○ Right", Ui.PAD, y, CELL_H, 14, u.s600, l ? Ui.EAR_L : Ui.EAR_R, 56);
        for (int i = 0; i < N; i++) {
            float cx = GX + i * CELL_STEP;
            String key = "cell:" + ear + ":" + i;
            boolean edit = key.equals(editCell);
            if (edit) u.box(cx, y, CELL_W, CELL_H, Ui.S2, Ui.ACCENT, 2);
            else u.card(cx, y, CELL_W, CELL_H);
            Double v = vals[i];
            u.centered(v == null ? "–" : String.format(Locale.US, "%.0f", v), cx, y, CELL_W, CELL_H, 15, u.m500, v == null ? Ui.MUTED : Ui.INK);
            u.hit(cx - 3, y - 2, CELL_W + 6, CELL_H + 4, key, () -> { editCell = key; invalidate(); });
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
        u.card(x, y, w, h);
        u.label("YOUR AUDIOGRAM", x + 16, y + 24, Ui.MUTED);
        u.labelRight("dB HL", x + w - 16, y + 24, Ui.MUTED);
        float gx = x + 16, gw = w - 32, gy = y + 38, gh = h - 38 - 30;
        float y20 = hlY(20, gy, gh);
        u.rect(gx, gy, gw, y20 - gy, 0x1F5AD19A);
        u.text("normal range", gx + 4, gy + 14, 12, u.m400, Ui.OK, 120);
        for (int db = 20; db <= 100; db += 20) {
            float ly = hlY(db, gy, gh);
            u.line(gx, ly, gx + gw, ly, Ui.LINE, 1);
            u.textRight(String.valueOf(db), gx + gw, ly - 3, 11, u.m400, Ui.MUTED);
        }
        float[] xs = new float[N];
        for (int i = 0; i < N; i++) {
            xs[i] = gx + 10 + (gw - 30) * (float) (Math.log(Audiogram.FREQS[i] / 250.0) / Math.log(32));
            if (Audiogram.FREQS[i] == 500 || Audiogram.FREQS[i] == 1500 || Audiogram.FREQS[i] == 3000 || Audiogram.FREQS[i] == 6000) continue;
            String t = Audiogram.FREQS[i] >= 1000 ? (Audiogram.FREQS[i] / 1000) + "k" : String.valueOf(Audiogram.FREQS[i]);
            u.centered(t, xs[i] - 24, y + h - 26, 48, 16, 11, u.m400, Ui.MUTED);
        }
        float[] ly = new float[N], ry = new float[N];
        for (int i = 0; i < N; i++) {
            ly[i] = left[i] == null ? Float.NaN : hlY(left[i].floatValue(), gy, gh);
            ry[i] = right[i] == null ? Float.NaN : hlY(right[i].floatValue(), gy, gh);
        }
        u.poly(xs, ly, Ui.EAR_L, 2.25f, false);
        u.poly(xs, ry, Ui.EAR_R, 2.25f, true);
        for (int i = 0; i < N; i++) {
            if (!Float.isNaN(ry[i])) u.circle(xs[i], ry[i], 5.5f, Ui.S1, Ui.EAR_R, 2.25f);
            if (!Float.isNaN(ly[i])) u.cross(xs[i], ly[i], 4.5f, Ui.EAR_L, 2.25f);
        }
    }

    private static float hlY(float db, float gy, float gh) { return gy + gh * (db + 10) / 130f; }

    // ---------------------------------------------------------------- the result

    private void drawResult() {
        Audiogram.Result r = result;
        head("Your EQ, calculated");
        headerRight(!r.tested && Tinnitus.applied(r) ? "tinnitus " + Tinnitus.word(r) + " only · " + (r.perEar ? "per ear" : "both ears")
            : r.strength + "% · " + (r.bass > 0 ? "bass +" + Check.q(r.bass) : "no bass lift") + " · " + (r.perEar ? "per ear" : "ears averaged"), xr());
        float y = drawBar(CT), h = CB - y;
        float x = Ui.PAD, tw = 300;
        u.card(x, y, tw, h);
        float c0 = x + 16, c1 = x + 100, c2 = x + 167, c3 = x + 245;
        u.label("BAND", c0, y + 24, Ui.MUTED);
        if (r.perEar) {
            u.label("✕ LEFT", c1, y + 24, Ui.EAR_L);
            u.label("○ RIGHT", c2, y + 24, Ui.EAR_R);
        } else u.label("BOTH EARS", c1, y + 24, Ui.MUTED);
        u.label("Q", c3, y + 24, Ui.MUTED);
        // the note and Guide me (enter it by hand) at the bottom of the table
        String foot = "All Peak filters, F as it is. 63 and 125 Hz carry the bass lift.";
        if (Tinnitus.applied(r)) foot = "All Peak. Row 1 is your tinnitus " + Tinnitus.word(r) + " (experimental). Every other F as it is.";
        if (Tinnitus.held(r)) foot += " No tinnitus boost where your EQ is already at its +10 dB limit.";
        if (!r.notes.isEmpty()) {
            List<String> ns = new ArrayList<>();
            for (Audiogram.Note n : r.notes) ns.add(n.toString());
            foot += " Filled in: " + String.join(", ", ns) + ".";
        }
        float nw = tw - 32;
        float noteH = u.paraHeight(foot, 12, u.s400, nw, 16);
        float rowsTop = y + 32, rowsBottom = y + h - 12 - noteH - 6;
        float rh = (rowsBottom - rowsTop) / 10f;
        for (int i = 0; i < 10; i++) {
            float ry = rowsTop + (i + 1) * rh - rh * 0.3f;
            Audiogram.Band lb = r.left[i], rb = r.right[i];
            boolean flatRow = Math.abs(lb.gain) < 0.05 && Math.abs(rb.gain) < 0.05;
            // 1.0.5: the tinnitus band can sit at another pitch per ear, or be there for one ear only
            Integer pl = i == 0 ? Tinnitus.pitch(r.left) : null, pr = i == 0 ? Tinnitus.pitch(r.right) : null;
            boolean tin = pl != null || pr != null;
            String f = !tin ? Check.hz(lb.fc) : pl != null && pr != null && !pl.equals(pr)
                ? Tinnitus.shortHz(pl) + "/" + Tinnitus.shortHz(pr) : Check.hz(pl != null ? pl : pr);
            u.text(f, c0, ry, 13, u.m400, tin ? Ui.INK : Ui.MUTED, 80);
            gainBar(c1, ry, 54, lb.gain, r.perEar ? Ui.EAR_L : Ui.ACCENT);   // Q2
            u.text(Guide.plain(lb.gain) + (tin ? "" : mark(r, r.perEar ? "L" : "", lb.fc)), c1, ry, 13, u.m400, Math.abs(lb.gain) < 0.05 ? Ui.MUTED : Ui.INK, 66);
            if (r.perEar) {
                gainBar(c2, ry, 54, rb.gain, Ui.EAR_R);
                u.text(Guide.plain(rb.gain) + (tin ? "" : mark(r, "R", rb.fc)), c2, ry, 13, u.m400, Math.abs(rb.gain) < 0.05 ? Ui.MUTED : Ui.INK, 66);
            }
            u.text(Check.q(tin && pl == null ? rb.q : lb.q), c3, ry, 13, u.m400, flatRow ? Ui.MUTED : Ui.INK, 40);
        }
        u.para(foot, c0, y + h - 12 - noteH, 12, u.s400, Ui.MUTED, nw, 16);

        float rx = x + tw + 8, rw = xr() - rx;
        float gh = Math.min(130, h * 0.5f);
        u.card(rx, y, rw, gh);
        u.label("EQ GAIN · START HERE", rx + 16, y + 24, Ui.MUTED);
        u.iconButton(Ui.Icon.HELP, rx + rw - 8 - 36, y + 6, 36, "gain:start", this::explainStart);
        u.text(Check.db(r.start), rx + 16, y + 62, 28, u.m500, Ui.INK, rw - 32);
        u.text(r.perEar ? "Same on both rows: as loud as with EQ off." : "As loud as with EQ off.", rx + 16, y + 84, 14, u.s400, Ui.MUTED, rw - 32);
        u.divider(rx + 16, y + 96, rx + rw - 16);
        float sy = y + 96, sh = gh - 96;
        u.middle("Clip-safe: never clips, plays quieter", rx + 16, sy, sh, 14, u.s400, Ui.MUTED, rw - 32 - 80);
        String cs = Check.db(r.clipSafe);
        u.middle(cs, rx + rw - 16 - u.measure(cs, 14, u.m500), sy, sh, 14, u.m500, Ui.INK, 90);
        u.hit(rx, sy, rw, sh, "gain:safe", this::explainStart);   // Q7: one explainer for both

        float cy = y + gh + 8, ch = CB - cy;
        u.card(rx, cy, rw, ch);
        u.label("THE SHAPE", rx + 16, cy + 24, Ui.MUTED);
        float lx = rx + rw - 16;
        if (r.perEar) {
            lx -= u.measure("Right", 13, u.s400);
            u.text("Right", lx, cy + 24, 13, u.s400, Ui.MUTED, 60);
            lx -= 22; u.swatch(lx, cy + 20, 16, Ui.EAR_R, true); lx -= 14;
        }
        lx -= u.measure("Left", 13, u.s400);
        u.text("Left", lx, cy + 24, 13, u.s400, Ui.MUTED, 60);
        lx -= 22; u.swatch(lx, cy + 20, 16, Ui.EAR_L, false);
        curves(rx + 16, cy + 34, rw - 32, ch - 34 - 8, r.left, r.perEar ? r.right : null, false, false);
        // Q6 (Michael, device test 12/16): Guide me sits LEFT of Put on player, the one screen with two secondaries,
        // because putting it on yourself or entering it by hand is a choice of path
        footerMany("Your numbers stay on this player.", new String[]{"Save a copy", "Guide me"},
            new Ui.Icon[]{Ui.Icon.DOWNLOAD, null}, new String[]{"save", "guide"},
            new Runnable[]{a::saveResult, () -> go(Screen.GUIDE)}, "Put on player", null, a::putOnPlayer);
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
        l.add("• Take EQ GAIN down 1 dB" + rows + " and check again.");
        // Q7 (Michael, device test 12/16): clip-safe folded in here as a suggestion, not a screen of its own
        l.add("• Still HOT? Use clip-safe (" + Check.db(r.clipSafe) + "): it takes off the EQ's biggest boost plus 1 dB, "
            + "so even the loudest track can't clip. The catch: it plays quieter than START.");
        l.add("• Anywhere between START and clip-safe is fine. Move EQ GAIN" + rows + " 1 dB at a time and do the HOT "
            + "check after each step.");
        showNotes("EQ GAIN: start here, then adjust", l, null, null);
    }

    private static String mark(Audiogram.Result r, String ear, double fc) {
        if (r.borrowed(ear, fc)) return "*";
        if (r.between(ear, fc)) return "°";
        return "";
    }

    // ---------------------------------------------------------------- guided entry (Guide me)

    private void drawGuide() {
        Audiogram.Result r = result;
        head("Enter it on the Eversolo");
        headerRight("~10 min · on the Eversolo's EQ screen", xr());
        float y = drawBar(CT), h = CB - y;
        float qw = 224, x = Ui.PAD, w = xr() - qw - 8 - x;
        u.card(x, y, w, h);
        List<String> steps = Guide.steps(r);
        float tw = w - 32 - 28, content = 0;
        List<List<String>> wrapped = new ArrayList<>();
        for (String st : steps) { List<String> wl = u.wrap(st, 14, u.s400, tw); wrapped.add(wl); content += 20 + wl.size() * 20; }
        float top = y + 4, bottom = y + h - 4;
        float o = scrollArea("steps", x, top, w, bottom - top, content);
        clip(x, top, w, bottom - top);
        float sy = top + 2 - o;
        for (int i = 0; i < wrapped.size(); i++) {
            List<String> wl = wrapped.get(i);
            float sh = 20 + wl.size() * 20;
            u.text(String.valueOf(i + 1), x + 16, sy + 10 + 15, 13, u.m500, Ui.ACCENT, 20);
            float ly = sy + 10;
            for (String l : wl) { ly += 20; u.text(l, x + 44, ly - 5, 14, u.s400, Ui.INK, tw + 4); }
            if (i < wrapped.size() - 1) u.divider(x + 16, sy + sh, x + w - 16);
            sy += sh;
        }
        if (o < content - (bottom - top) - 1) u.fadeBottom(x, bottom - 24, w, 24, Ui.S1);
        u.c.restore();
        float qx = xr() - qw;
        u.card(qx, y, qw, h);
        u.label("FOLLOW ON YOUR PHONE", qx + 16, y + 24, Ui.MUTED);
        float qs = Math.min(qw - 32, h - 36 - 64);
        if (phoneUrl != null) {
            u.qrBox(phoneUrl, qx + (qw - qs) / 2, y + 34, qs);
            u.para("Scan with your phone camera: the band list opens in your browser. Home network only, nothing goes to the internet.",
                qx + 16, y + 34 + qs + 4, 12, u.s400, Ui.MUTED, qw - 32, 16);
        } else {
            u.para(phoneStarting ? "Starting…" : "No home network address found for the phone link. Save a copy on the previous "
                + "screen: the band list is in Download › EverEQ.", qx + 16, y + 40, 14, u.s400, Ui.INK, qw - 32, 20);
        }
        footer("Your result is kept. Leave and come back any time.", null, null, null, null,
            "I'm done, check it", null, () -> { madeHere = false; go(Screen.CHECK); a.runCheck(); });
    }

    // ---------------------------------------------------------------- the check

    private void drawCheck() {
        Audiogram.Result r = result;
        String name = checkName != null ? checkName : Guide.configName(r);
        head("Checked against the player");
        headerRight(checkReadAt == null ? name : name + " · read " + checkReadAt, xr());
        float y = drawBar(CT), h = CB - y;
        float x = Ui.PAD, rw = Math.max(260, (xr() - x) * 0.42f), lw = xr() - x - rw - 8;
        u.card(x, y, lw, h);
        if (checking) {
            u.text("Reading the configs on the player…", x + 16, y + 30, 14, u.s500, Ui.MUTED, lw - 32);
        } else if (checkError != null) {
            dotHead(x + 16, y + 12, "Couldn't check", Ui.DANGER);
            u.para(checkError, x + 16, y + 48, 14, u.s400, Ui.INK, lw - 32, 20);
            u.pill("Check again", x + lw - 16 - u.pillWidth("Check again"), y + 11, "again", a::runCheck);
        } else if (checkPick != null) {
            dotHead(x + 16, y + 12, "Config not found", Ui.WARN);
            float ty = u.para("No config named \"" + Guide.configName(r) + "\" on this player. Pick the one you entered:",
                x + 16, y + 46, 14, u.s400, Ui.INK, lw - 32, 20) + 10;
            float px = x + 16;
            for (int i = 0; i < checkPick.size(); i++) {
                EqConfigs.Config cf = checkPick.get(i);
                float pw = u.pillWidth(cf.name);
                if (px + pw > x + lw - 16) { px = x + 16; ty += 38; }
                if (ty > y + h - 34) break;
                u.pill(cf.name, px, ty, "pick:" + i, () -> {
                    checkName = cf.name; report = Check.compare(result, cf); checkPick = null; focus = null; invalidate();
                });
                px += pw + 8;
            }
        } else if (report != null) {
            drawReport(x, y, lw, h);
        }
        // the two steps EverEQ can't do or see from here
        float sx = x + lw + 8;
        u.card(sx, y, rw, h);
        u.label("TWO LAST STEPS", sx + 16, y + 24, Ui.MUTED);
        float by = step(sx, y + 38, rw, "1", "CAN'T CHECK FROM HERE", "Pick it for your output",
            "Configure output EQ › your output › " + name + ".");
        step(sx, by + 10, rw, "2", "HOT CHECK", "Play your loudest bass track",
            "Open EverSignal's Level page and play it loud. HOT lights? Take EQ gain down 1 dB, then Check again.");
        footer(madeHere ? "Created by EverEQ" + (madeAt != null ? " at " + madeAt : "") + "." : "Read-only check. Nothing changed.",
            "Open EverSignal", null, "eversignal", a::openEverSignal, "Done", null, () -> go(Screen.CONFIGS));
    }

    private void dotHead(float x, float y, String text, int col) {
        u.circle(x + 5, y + 15, 5, col, 0, 0);
        u.middle(text, x + 16, y, 30, 16, u.s600, col, 260);
    }

    /** One numbered step on the right of the check; returns the y below it. */
    private float step(float x, float y, float w, String n, String label, String title, String body) {
        u.circle(x + 16 + 12, y + 14, 12, 0x00000000, Ui.WARN, 1.5f);
        u.centered(n, x + 16, y + 2, 24, 24, 13, u.m500, Ui.WARN);
        float tx = x + 16 + 34, tw = w - 16 - 34 - 16;
        u.label(label, tx, y + 12, Ui.WARN);
        u.text(title, tx, y + 32, 15, u.s600, Ui.INK, tw);
        return u.para(body, tx, y + 36, 13, u.s400, Ui.MUTED, tw, 18);
    }

    private void drawReport(float x, float y, float w, float h) {
        Check.Report rep = report;
        boolean ok = rep.allMatch();
        dotHead(x + 16, y + 12, rep.headline(), ok ? Ui.OK : Ui.WARN);
        float px = x + w - 16 - u.pillWidth("Check again");
        u.pill("Check again", px, y + 12, "again", () -> { if (!madeHere) checkName = null; a.runCheck(); });
        if (!madeHere) {   // entered by hand: the steps are one tap away (was "Show the steps")
            float sw = u.pillWidth("Show the steps");
            u.pill("Show the steps", px - 8 - sw, y + 12, "steps", () -> go(Screen.GUIDE));
        }
        float top = y + 50, bottom = y + h - 6;
        u.divider(x + 16, top - 1, x + w - 16);
        float tw = w - 32 - 26, content = 0;
        List<List<String>> det = new ArrayList<>();
        for (Check.Line l : rep.lines) {
            List<String> d = new ArrayList<>();
            for (String s : l.details) d.addAll(u.wrap(s, 13, u.s400, tw));
            det.add(d);
            content += 36 + d.size() * 18 + (d.isEmpty() ? 0 : 6);
        }
        float o = scrollArea("report", x, top, w, bottom - top, content);
        clip(x, top, w, bottom - top);
        float ly = top - o;
        for (int i = 0; i < rep.lines.size(); i++) {
            Check.Line l = rep.lines.get(i);
            List<String> d = det.get(i);
            float lh = 36 + d.size() * 18 + (d.isEmpty() ? 0 : 6);
            int col = !l.ok ? Ui.DANGER : l.warn ? Ui.WARN : Ui.OK;
            if (l.ok && !l.warn) u.icon(Ui.Icon.CHECK, x + 16, ly + 9, 18, col);
            else u.icon(Ui.Icon.ALERT, x + 16, ly + 9, 18, col);
            u.middle(l.text, x + 16 + 26, ly, 36, 14, u.s400, Ui.INK, tw);
            float dy = ly + 30;
            for (String s : d) { dy += 18; u.text(s, x + 16 + 26, dy - 4, 13, u.s400, Ui.MUTED, tw + 4); }
            if (i < rep.lines.size() - 1) u.divider(x + 16, ly + lh, x + w - 16);
            ly += lh;
        }
        if (o < content - (bottom - top) - 1) u.fadeBottom(x, bottom - 24, w, 24, Ui.S1);
        u.c.restore();
    }

    // ---------------------------------------------------------------- import / export

    private void openImport() {
        itemSel = -1;
        go(Screen.IMPORT);   // beta.1-6: no network search until asked (most owners have one Eversolo)
        if (players == null) {   // ...but the ones found before are remembered
            List<ImportSources.Source> r = a.rememberedPlayers();
            if (!r.isEmpty()) players = r;
        }
    }

    void setItems(ImportSources.Source s, List<ImportSources.Item> list, String error) {
        if (s != src) return;   // an older read
        items = list; itemsError = error; itemsLoading = false; itemSel = list != null && list.size() == 1 ? 0 : -1;
        offs.put("items", 0f);
        invalidate();
    }

    /** The files were read: show their configs as the FILES source. */
    void showFiles(List<ImportSources.Item> list) {
        fileItems = list; filesReading = false;
        src = FILES; items = list; itemsError = null; itemsLoading = false;
        itemSel = list.size() == 1 ? 0 : -1;
        offs.put("items", 0f);
        invalidate();
    }

    void pickSource(ImportSources.Source s) {
        src = s; items = null; itemsError = null; itemsLoading = true; itemSel = -1; itemsNote = null;
        invalidate();
        a.readSource(s);
    }

    // ---- 1.0.4 headphone lookup (AutoEq)

    /** The "Headphone database" source row: search first, profiles after a headphone is picked. */
    void pickAutoEq() {
        src = AUTOEQ; items = null; itemsError = null; itemsLoading = false; itemSel = -1; itemsNote = null; aeName = null;
        if (aeIndex == null && !aeLoading) { aeLoading = true; aeError = null; a.readAutoEqIndex(); }
        invalidate();
    }

    /** The index arrived (or didn't). */
    void setAutoEqIndex(List<AutoEq.Entry> list, String error) {
        aeLoading = false; aeIndex = list; aeError = error;
        aeMatches = AutoEq.search(list, aeQuery, 30);
        invalidate();
    }

    /** What is typed in the search box: the matches follow every keystroke. */
    void searchTyped(String text) {
        String t = text == null ? "" : text;
        if (t.equals(aeQuery)) return;
        aeQuery = t;
        aeMatches = AutoEq.search(aeIndex, t, 30);
        offs.put("ae", 0f);
        invalidate();
    }

    /** A headphone was tapped: read all its profiles (the keyboard goes away with the search box). */
    private void pickHeadphone(String name) {
        aeName = name; items = null; itemsError = null; itemsLoading = true; itemSel = -1; itemsNote = null;
        offs.put("items", 0f);
        invalidate();
        a.readAutoEqProfiles(name, AutoEq.profiles(aeIndex, name));
    }

    private void backToSearch() {
        aeName = null; items = null; itemsError = null; itemsLoading = false; itemSel = -1; itemsNote = null;
        invalidate();
    }

    /** Lays the real EditText over the search box and shows it. */
    private void showSearchInput(float x, float y, float w, float h) {
        if (input == null) return;
        searchOn = true;
        placeInput(x, y, w, h);
        if (input.getVisibility() != View.VISIBLE) {
            input.setSelectAllOnFocus(false);
            input.setHint("Brand and model, e.g. focal clear");
            input.setText(aeQuery);
            input.setSelection(aeQuery.length());
            input.setVisibility(View.VISIBLE);
        }
    }

    /** Takes the EditText back from the search box (the keyboard goes with it). */
    private void hideSearchInput() {
        searchOn = false;
        if (input != null) input.setSelectAllOnFocus(true);
        hideInput();
    }

    /** The keyboard's Done key while searching: just put the keyboard away. */
    void searchDone() {
        if (input == null) return;
        android.view.inputmethod.InputMethodManager im =
            (android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    /** "DMP-A6 · 192.168.1.236" → {"DMP-A6", "192.168.1.236"}. */
    private static String[] playerLines(ImportSources.Source s) {
        int i = s.label.lastIndexOf(" · ");
        if (i > 0) return new String[]{s.label.substring(0, i), s.label.substring(i + 3)};
        return new String[]{s.label, s.host != null ? s.host : ""};
    }

    /** Two equal tabs across the left column: Import | Export. */
    private void tabs(float x, float y, float w) {
        u.box(x, y, w, Ui.CTRL_H, Ui.BG, Ui.LINE, 1.5f);
        float sw = (w - 6 - 2) / 2f;
        String[] t = {"Import", "Export"};
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 1) == exportTab;
            float sx = x + 3 + i * (sw + 2);
            if (on) u.roundRect(sx, y + 3, sw, Ui.CTRL_H - 6, 2, Ui.S2);
            u.centered(t[i], sx, y + 3, sw, Ui.CTRL_H - 6, 14, u.s600, on ? Ui.INK : Ui.MUTED);
            final boolean ex = i == 1;
            u.hit(sx, y, sw, Ui.CTRL_H, "tab:" + i, () -> { exportTab = ex; focus = null; invalidate(); });
        }
    }

    /** A source or destination row: icon, name, a mono line under it. */
    private void sourceRow(float x, float y, float w, Ui.Icon ic, String name, String sub, boolean on, String key, Runnable r) {
        u.row(x, y, w, 48, on);
        u.icon(ic, x + 12, y + 14, 20, on ? Ui.INK : Ui.MUTED);
        u.text(name, x + 44, y + 21, 15, u.s600, Ui.INK, w - 56);
        u.text(sub, x + 44, y + 38, 12, u.m400, Ui.MUTED, w - 56);
        if (r != null) u.hit(x, y, w, 48, key, r);
    }

    private void drawImport() {
        head("Import / export");
        headerRight(model, xr());
        float y = drawBar(CT);
        float x = Ui.PAD, w = 240;
        tabs(x, y, w);
        float rx = x + w + 8, rw = xr() - rx;
        if (exportTab) { drawExport(x, y, w, rx, rw); return; }

        u.label("FROM", x, y + 40 + 24, Ui.MUTED);
        float py = y + 40 + 32;
        String fsub = filesReading ? "Reading Download…" : fileItems == null ? "Tap to read"
            : fileItems.size() + (fileItems.size() == 1 ? " config" : " configs");
        sourceRow(x, py, w, Ui.Icon.FILE, ImportSources.FILES_LABEL, fsub, src == FILES, "files", a::readFiles);
        py += 56;
        sourceRow(x, py, w, Ui.Icon.DOWNLOAD, "Headphone database", aeLoading ? "Loading the list…" : "AutoEq · needs internet",
            src == AUTOEQ, "autoeq", this::pickAutoEq);
        py += 56;
        float pillY = CB - 30;
        if (searching) {
            u.middle("Looking on your network…", x + 4, py, 48, 14, u.s400, Ui.MUTED, w);
            py += 56;
        } else if (players != null) {
            if (players.isEmpty()) { u.middle("No other player found.", x + 4, py, 36, 14, u.s400, Ui.MUTED, w); py += 44; }
            for (int i = 0; i < players.size() && py + 48 <= pillY - 8; i++) {
                ImportSources.Source s = players.get(i);
                String[] pl = playerLines(s);
                sourceRow(x, py, w, Ui.Icon.PLAYER, pl[0], pl[1], s == src, "player:" + i, () -> pickSource(s));
                py += 56;
            }
        }
        float pw = u.pill(players == null ? "Find on network" : "Search again", x, pillY, "search",
            searching ? null : (Runnable) a::findPlayers);
        u.pill("Type an IP", x + pw + 8, pillY, "type", a::typeAddress);

        float h = CB - y;
        u.card(rx, y, rw, h);
        if (src == null) {
            u.label("PICK A SOURCE", rx + 16, y + 24, Ui.MUTED);
            u.rich("An EverEQ export file in Download, another Eversolo on your network, or a **headphone** from the AutoEq "
                + "database. You pick one, and it becomes a **new** config on this player. Nothing else changes.",
                rx + 16, y + 34, 14, Ui.MUTED, rw - 32, 20, true);
        } else if (src == AUTOEQ && aeName == null) {
            drawAutoEqSearch(rx, y, rw, h);
        } else {
            boolean ae = src == AUTOEQ;
            String head = ae ? aeName.toUpperCase(Locale.US) : src == FILES ? "FILES IN DOWNLOAD" : playerLines(src)[0].toUpperCase(Locale.US);
            if (ae && head.length() > 24) head = head.substring(0, 23) + "…";   // the "Other headphones" pill sits to its right
            u.label(head, rx + 16, y + 24, Ui.MUTED);
            if (ae) u.pill("‹ Other headphones", rx + rw - 16 - u.pillWidth("‹ Other headphones"), y + 8, "aeback", this::backToSearch);
            if (itemsLoading) u.text(ae ? "Fetching the profiles…" : "Reading its EQ configs…", rx + 16, y + 52, 14, u.s500, Ui.MUTED, rw - 32);
            else if (itemsError != null) u.para(itemsError, rx + 16, y + 34, 14, u.s400, Ui.INK, rw - 32, 20);
            else if (items != null && items.isEmpty()) u.para(ae ? "No profile for this headphone fits the player."
                    : src == FILES
                    ? "No EverEQ exports in Download. Export on the other player, then put the file in Download › EverEQ here."
                    : "No EQ configs there.", rx + 16, y + 34, 14, u.s400, Ui.MUTED, rw - 32, 20);
            else if (items != null) {
                int n = items.size();
                float top = y + 58 + (itemsNote != null ? 18 : 0), bottom = y + h - 8, lh = bottom - top, step = 38;
                boolean more = n * step - 2 > lh;
                String count = n + (n == 1 ? " config" : " configs") + (more ? " · scroll for more" : "");
                if (!ae) u.textRight(count, rx + rw - 16, y + 24, 12, u.m400, Ui.MUTED);
                u.text(ae ? "Pick one profile to add to this player." : "Pick one config to copy to this player.", rx + 16, y + 46, 14, u.s400, Ui.MUTED, rw - 32);
                if (itemsNote != null) u.text(itemsNote, rx + 16, y + 64, 12, u.s400, Ui.MUTED, rw - 32);
                keepVisible("items", step, 36, lh);
                float o = scrollArea("items", rx, top, rw, lh, n * step - 2);
                clip(rx, top, rw, lh);
                for (int i = 0; i < n; i++) {
                    float ry = top + i * step - o;
                    if (ry > bottom || ry + 36 < top) continue;
                    EqConfigs.Config cf = items.get(i).parsed;
                    boolean on = i == itemSel;
                    if (on) u.box(rx + 16, ry, rw - 32, 36, Ui.S2, Ui.ACCENT, 1.5f);
                    u.radio(rx + 16 + 18, ry + 18, on);
                    String g = listLabel(cf);
                    float gw = u.measure(g, 12, u.m400);
                    u.middle(cf.name, rx + 16 + 38, ry, 36, 15, on ? u.s600 : u.s400, Ui.INK, rw - 32 - 38 - gw - 24);
                    u.middle(g, rx + rw - 16 - 12 - gw, ry, 36, 12, u.m400, Ui.MUTED, gw + 2);
                    final int idx = i;
                    rowHit(rx + 16, ry, rw - 32, 36, top, bottom, "item:" + i, () -> { itemSel = idx; invalidate(); });
                }
                if (more && o < n * step - 2 - lh - 1) u.fadeBottom(rx + 1, bottom - 28, rw - 2, 28, Ui.S1);
                u.c.restore();
            }
        }
        boolean can = items != null && itemSel >= 0 && itemSel < items.size() && !itemsLoading;
        String from = can && src == FILES && items.get(itemSel).file != null ? "`" + items.get(itemSel).file + "`"
            : src != null ? src.label : "";
        boolean ae = src == AUTOEQ;
        footer(ae ? "Profiles from the AutoEq project. Only the one you pick is added, as a new config."
                : "Only the config you pick is copied, as a new config. Nothing on the other player changes.",   // C4
            null, null, null, null, ae ? "Import this profile" : "Import this config", null,
            can ? () -> a.importItem(items.get(itemSel), from) : null);
    }

    /** 1.0.4 headphone lookup: the search box (the real EditText laid over it) and the matches under it. */
    private void drawAutoEqSearch(float rx, float y, float rw, float h) {
        u.label("HEADPHONE DATABASE (AUTOEQ)", rx + 16, y + 24, Ui.MUTED);
        if (aeLoading) { u.text("Loading the headphone list…", rx + 16, y + 52, 14, u.s500, Ui.MUTED, rw - 32); return; }
        if (aeError != null) {
            float ty = u.para(aeError, rx + 16, y + 34, 14, u.s400, Ui.INK, rw - 32, 20);
            u.pill("Try again", rx + 16, ty + 8, "aeretry", () -> { aeLoading = true; aeError = null; a.readAutoEqIndex(); });
            return;
        }
        float bx = rx + 16, by = y + 36, bw = rw - 32;
        u.box(bx, by, bw, 40, Ui.BG, Ui.ACCENT, 2);
        searchWanted = dlgTitle == null;
        if (searchWanted) showSearchInput(bx, by, bw, 40);
        float top = by + 40 + 8, bottom = y + h - 8, lh = bottom - top, step = 38;
        String typed = aeQuery.trim();
        if (typed.isEmpty()) {
            u.para("Type a brand and a model. Over-ear headphones only.", bx, top + 6, 14, u.s400, Ui.MUTED, bw, 20);
            return;
        }
        if (aeMatches.isEmpty()) {
            u.para("No over-ear headphone matches that.", bx, top + 6, 14, u.s400, Ui.MUTED, bw, 20);
            return;
        }
        int n = aeMatches.size();
        float o = scrollArea("ae", rx, top, rw, lh, n * step - 2);
        clip(rx, top, rw, lh);
        for (int i = 0; i < n; i++) {
            float ry = top + i * step - o;
            if (ry > bottom || ry + 36 < top) continue;
            final String name = aeMatches.get(i);
            u.row(rx + 16, ry, rw - 32, 36, false);
            u.middle(name, rx + 16 + 12, ry, 36, 15, u.s400, Ui.INK, rw - 32 - 36);
            u.icon(Ui.Icon.CHEVRON_RIGHT, rx + rw - 16 - 28, ry + 10, 16, Ui.MUTED);
            rowHit(rx + 16, ry, rw - 32, 36, top, bottom, "ae:" + i, () -> pickHeadphone(name));
        }
        if (o < n * step - 2 - lh - 1) u.fadeBottom(rx + 1, bottom - 28, rw - 2, 28, Ui.S1);
        u.c.restore();
    }

    /** 1.0.3 Export tab: Files in Download only (a copy never goes to another player); pick which configs. */
    private void drawExport(float x, float y, float w, float rx, float rw) {
        u.label("TO", x, y + 40 + 24, Ui.MUTED);
        sourceRow(x, y + 40 + 32, w, Ui.Icon.DOWNLOAD, ImportSources.FILES_LABEL, "One .json file per config", true, "dest", null);
        float h = CB - y;
        u.card(rx, y, rw, h);
        u.label("CONFIGS ON THIS PLAYER", rx + 16, y + 24, Ui.MUTED);
        int picked = 0;
        if (configs == null) {
            u.para(loading ? "Reading the EQ configs…" : configsError != null ? configsError : "The player didn't answer.",
                rx + 16, y + 34, 14, u.s400, Ui.MUTED, rw - 32, 20);
        } else {
            int n = configs.size();
            for (EqConfigs.Config cf : configs) if (!exportOff.contains(cf.id)) picked++;
            boolean all = picked == n;
            String sl = all ? "Select none" : "Select all";
            u.pill(sl, rx + rw - 16 - u.pillWidth(sl), y + 10, "selall", () -> {
                if (picked(configs) == configs.size()) for (EqConfigs.Config cf : configs) exportOff.add(cf.id);
                else exportOff.clear();
                invalidate();
            });
            float top = y + 48, bottom = y + h - 8, lh = bottom - top, step = 34;
            keepVisible("exp", step, 34, lh);
            float o = scrollArea("exp", rx, top, rw, lh, n * step);
            clip(rx, top, rw, lh);
            for (int i = 0; i < n; i++) {
                float ry = top + i * step - o;
                if (ry > bottom || ry + step < top) continue;
                EqConfigs.Config cf = configs.get(i);
                boolean on = !exportOff.contains(cf.id);
                u.checkbox(rx + 16 + 8, ry + 8, on);
                String g = listLabel(cf);
                float gw = u.measure(g, 12, u.m400);
                u.middle(cf.name, rx + 16 + 38, ry, step, 15, u.s400, on ? Ui.INK : Ui.MUTED, rw - 32 - 38 - gw - 24);
                u.middle(g, rx + rw - 16 - 12 - gw, ry, step, 12, u.m400, Ui.MUTED, gw + 2);
                rowHit(rx + 16, ry, rw - 32, step, top, bottom, "exp:" + i, () -> {
                    if (!exportOff.remove(cf.id)) exportOff.add(cf.id);
                    invalidate();
                });
            }
            if (o < n * step - lh - 1) u.fadeBottom(rx + 1, bottom - 28, rw - 2, 28, Ui.S1);
            u.c.restore();
        }
        final int count = picked;
        footer("Saves copies only. Nothing on this player changes.", null, null, null, null,
            "Export " + count + (count == 1 ? " config" : " configs"), Ui.Icon.DOWNLOAD, count == 0 ? null : () -> {
                Set<Integer> ids = new HashSet<>();
                for (EqConfigs.Config cf : configs) if (!exportOff.contains(cf.id)) ids.add(cf.id);
                a.exportConfigs(ids);
            });
    }

    private int picked(List<EqConfigs.Config> l) {
        int n = 0;
        for (EqConfigs.Config cf : l) if (!exportOff.contains(cf.id)) n++;
        return n;
    }

    /** After an export: the result on this screen. */
    void exported(boolean ok, String text) {
        bar(Screen.IMPORT, ok ? Ui.BAR_OK : Ui.BAR_DANGER, null, text, null);
    }

    // ---------------------------------------------------------------- settings

    private void drawSettings() {
        head("Settings");
        headerRight("EverEQ " + version, xr());
        // Q4 (Michael, device test 12/16): no footer here, so both cards run to the bottom and the list gets a fifth
        // row, My other apps; "Not affiliated with Eversolo." moves into About on the right
        float y = drawBar(CT), h = FOOT_Y + Ui.CTRL_H - y;
        float x = Ui.PAD, w = Math.min(452, (xr() - x) * 0.62f), ax = x + w + 8, aw = xr() - ax;
        u.card(x, y, w, h);
        float rh = h / 5f;
        String st = checkStatus != null && System.currentTimeMillis() < checkStatusUntil ? checkStatus : null;
        String chk = st != null ? st : "Check now";
        float bw = u.buttonWidth(chk, null);
        settingRow(x, y, w, rh, "Updates", "Checks GitHub at most once a day when you open EverEQ. Nothing else is sent.", bw + 16);
        u.button(chk, null, x + w - 16 - bw, y + (rh - 40) / 2, false, "chk", a::checkUpdates);
        u.divider(x, y + rh, x + w);
        settingRow(x, y + rh, w, rh, "Beta updates", beta ? "On: also offers test builds before they're released. Expect rough edges."
            : "Off: only full releases.", 110);
        float sx = x + w - 16 - 40 - 8 - 52;
        u.toggle(sx, y + rh + (rh - 28) / 2, beta);
        u.middle(beta ? "ON" : "OFF", x + w - 16 - 40, y + rh, rh, 13, u.m400, Ui.MUTED, 40);
        u.hit(x, y + rh, w, rh, "beta", a::toggleBeta);
        u.divider(x, y + 2 * rh, x + w);
        settingRow(x, y + 2 * rh, w, rh, "Release notes", "What's new in each version of EverEQ.", 40);
        u.icon(Ui.Icon.CHEVRON_RIGHT, x + w - 16 - 20, y + 2 * rh + (rh - 20) / 2, 20, Ui.MUTED);
        u.hit(x, y + 2 * rh, w, rh, "notes", () -> showReleaseNotes("EverEQ release notes", ReleaseNotes.all(), null, null, BuildConfig.VERSION_NAME));
        u.divider(x, y + 3 * rh, x + w);
        settingRow(x, y + 3 * rh, w, rh, "Feedback", "A bug, an idea, or it works on your model? Scan a code to tell me.", 40);   // 1.0.2
        u.icon(Ui.Icon.CHEVRON_RIGHT, x + w - 16 - 20, y + 3 * rh + (rh - 20) / 2, 20, Ui.MUTED);
        u.hit(x, y + 3 * rh, w, rh, "feedback", () -> a.feedback(settingsFrom));
        u.divider(x, y + 4 * rh, x + w);
        settingRow(x, y + 4 * rh, w, rh, "My other apps", OtherApps.LABEL, 40);   // Q4
        u.icon(Ui.Icon.CHEVRON_RIGHT, x + w - 16 - 20, y + 4 * rh + (rh - 20) / 2, 20, Ui.MUTED);
        u.hit(x, y + 4 * rh, w, rh, "apps", () -> { appSel = OtherApps.FIRST; go(Screen.APPS); });

        u.card(ax, y, aw, h);
        u.label("ABOUT", ax + 16, y + 24, Ui.MUTED);
        float ty = u.para(DISCLAIMER, ax + 16, y + 34, 15, u.s400, Ui.INK, aw - 32, 21);
        u.para("Put on player only ever adds a new config. EverEQ never changes or deletes yours. Your audiogram stays "
            + "on this player.", ax + 16, ty + 8, 14, u.s400, Ui.MUTED, aw - 32, 20);
        // Q3 (Michael 12/16: "instead of my full name for now use my handle"); Q4: not affiliated moves here
        u.text("By @malbers", ax + 16, y + h - 12 - 18 - 5, 13, u.s400, Ui.MUTED, aw - 32);
        u.text("Not affiliated with Eversolo.", ax + 16, y + h - 12 - 5, 13, u.s400, Ui.MUTED, aw - 32);
    }

    // ---------------------------------------------------------------- my other apps (Q5: EverSignal's My free apps)

    private int appSel = OtherApps.FIRST;
    private final android.graphics.drawable.Drawable[] appIcons = new android.graphics.drawable.Drawable[OtherApps.APPS.length];
    private static final int[] APP_ICONS = {R.drawable.ic_app_eversignal, R.drawable.ic_app_addmycoverart, R.drawable.ic_app_fixmyrips};

    /**
     * Q5 (Michael, device test 12/16: "mirror the screen from eversignal"): EverSignal's My free apps in EverEQ's
     * look. Left: the heading and one tile per app (its real icon, name over caption, a Free pill), the picked one
     * outlined; right: the picked app's README as one big QR. One is always picked.
     */
    private void drawApps() {
        head("My other apps");
        float y = drawBar(CT), h = CB - y;
        float qw = 232, x = Ui.PAD, w = xr() - qw - 8 - x;
        u.card(x, y, w, h);
        float tx = x + 16, tw = w - 32;
        u.label("FREE APPS I MADE FOR THE EVERSOLO", tx, y + 24, Ui.MUTED);
        float top = y + 36, th = (y + h - 8 - top) / OtherApps.APPS.length;
        float pillW = u.measure("Free", 12, u.s600) + 18, capW = tw - 48 - 12 - 12 - pillW;
        for (int i = 0; i < OtherApps.APPS.length; i++) {
            OtherApps.App ap = OtherApps.APPS[i];
            float ty = top + i * th;
            boolean on = i == appSel;
            if (on) u.box(tx - 8, ty + 2, tw + 16, th - 4, Ui.S2, Ui.ACCENT, 1.5f);
            else if (i > 0 && i - 1 != appSel) u.divider(tx, ty, tx + tw);
            appIcon(i, tx, ty + (th - 48) / 2, 48);
            float nx = tx + 48 + 12;
            List<String> cl = u.wrap(ap.caption, 12, u.s400, capW);
            while (cl.size() > 3) cl.remove(cl.size() - 1);
            float block = 20 + cl.size() * 16, by = ty + (th - block) / 2;
            u.text(ap.name, nx, by + 15, 15, u.s600, Ui.INK, capW);
            float ly = by + 20;
            for (String l : cl) { ly += 16; u.text(l, nx, ly - 4, 12, u.s400, Ui.MUTED, capW + 4); }
            float px = tx + tw - pillW;
            u.box(px, ty + (th - 22) / 2, pillW, 22, Ui.OK_BG, Ui.OK_EDGE, 1);
            u.centered("Free", px, ty + (th - 22) / 2, pillW, 22, 12, u.s600, Ui.OK);
            final int idx = i;
            u.hit(tx - 8, ty, tw + 16, th, "app:" + i, () -> { appSel = idx; invalidate(); });
        }
        float qx = xr() - qw;
        u.card(qx, y, qw, h);
        float qs = Math.min(qw - 32, h - 16 - 60);
        u.qrBox(OtherApps.qrUrl(appSel), qx + (qw - qs) / 2, y + 12, qs);
        float py = u.para(OtherApps.qrCaption(appSel), qx + 16, y + 12 + qs + 4, 12, u.s400, Ui.INK, qw - 32, 16);
        u.para(OtherApps.HINT, qx + 16, py, 12, u.s400, Ui.MUTED, qw - 32, 16);
        footer("All free, and made for the same Eversolo.", null, null, null, null, null, null, null);
    }

    /** The app's own launcher icon: its background colour, its 108-unit foreground showing the middle 72. */
    private void appIcon(int i, float x, float y, float sz) {
        u.roundRect(x, y, sz, sz, 10, OtherApps.APPS[i].iconBg);
        if (appIcons[i] == null) {
            try { appIcons[i] = getContext().getDrawable(APP_ICONS[i]); } catch (Exception e) { appIcons[i] = null; }
        }
        if (appIcons[i] == null) return;
        float full = sz * 108f / 72f, off = (full - sz) / 2;
        u.c.save();
        android.graphics.Path clipPath = new android.graphics.Path();
        clipPath.addRoundRect(new RectF(u.X(x), u.Y(y), u.X(x + sz), u.Y(y + sz)), 10 * u.s, 10 * u.s, android.graphics.Path.Direction.CW);
        u.c.clipPath(clipPath);
        appIcons[i].setBounds(Math.round(u.X(x - off)), Math.round(u.Y(y - off)), Math.round(u.X(x - off + full)), Math.round(u.Y(y - off + full)));
        appIcons[i].draw(u.c);
        u.c.restore();
    }

    private void settingRow(float x, float y, float w, float h, String title, String desc, float rightW) {
        float tw = w - 32 - rightW;
        List<String> dl = u.wrap(desc, 13, u.s400, tw);
        float total = 22 + 2 + dl.size() * 18;
        float ty = y + (h - total) / 2;
        u.text(title, x + 16, ty + 17, 16, u.s600, Ui.INK, tw);
        float dy = ty + 24;
        for (String l : dl) { dy += 18; u.text(l, x + 16, dy - 5, 13, u.s400, Ui.MUTED, tw + 4); }
    }

    // ---------------------------------------------------------------- sheets + toast

    /** A release-note bullet's headline: up to the first "!" or "?" (60 characters at most), then the rest. */
    static final java.util.regex.Pattern HEADLINE = java.util.regex.Pattern.compile("^([^.!?]{1,60}[!?]) (.+)$");

    private void drawSheet() {
        float fx = -u.ox / u.s, fy = -u.oy / u.s, fw = u.W + 2 * u.ox / u.s, fh = Ui.H + 2 * u.oy / u.s;
        u.rect(fx, fy, fw, fh, Ui.SCRIM);
        u.hit(fx, fy, fw, fh, null, () -> { });   // nothing behind it
        if (dlgWide) drawWideSheet(); else drawNarrowSheet();
    }

    /** The 440 px sheet: title, a sentence or two, the NAME box (if any), Cancel and the action. */
    private void drawNarrowSheet() {
        float w = 440, x = (u.W - w) / 2, iw = w - 32;
        float msgH = 0;
        for (String l : dlgLines) msgH += l.isEmpty() ? 8 : u.rich(l, 0, 0, 14, Ui.MUTED, iw, 20, false);
        boolean in = inputOk != null;
        float inH = in ? 12 + 16 + 4 + 40 + (inputError != null ? 4 + u.paraHeight(inputError, 12, u.s400, iw, 16) : 0) : 0;
        boolean btns = dlgCancel != null;
        float h = 16 + 22 + 12 + msgH + inH + (btns ? 16 + 40 : 0) + 16;
        float y = in ? 24 : Math.max(16, (Ui.H - h) / 2);   // with the keyboard up, the sheet sits high
        u.box(x, y, w, h, Ui.S1, Ui.LINE, 1.5f);
        u.text(dlgTitle, x + 16, y + 16 + 17, 16, u.s600, Ui.INK, iw);
        float ty = y + 16 + 22 + 12;
        for (String l : dlgLines) {
            if (l.isEmpty()) { ty += 8; continue; }
            ty = u.rich(l, x + 16, ty, 14, Ui.MUTED, iw, 20, true);
        }
        if (in) {
            u.label("NAME", x + 16, ty + 12 + 12, Ui.MUTED);
            float by = ty + 12 + 16 + 4;
            u.box(x + 16, by, iw, 40, Ui.BG, Ui.ACCENT, 2);
            placeInput(x + 16, by, iw, 40);
            ty = by + 40;
            if (inputError != null) ty = u.para(inputError, x + 16, ty + 4, 12, u.s400, Ui.DANGER, iw, 16);
        }
        if (!btns) return;
        float bx = x + w - 16, by = y + h - 16 - 40;
        boolean act = dlgRun != null;
        if (act) {
            bx -= u.buttonWidth(dlgAction, null);
            u.button(dlgAction, null, bx, by, true, "dlg:action", this::sheetConfirm);
            bx -= 8;
            bx -= u.buttonWidth(dlgCancel, null);
            u.button(dlgCancel, null, bx, by, false, "dlg:cancel", this::closeDialog);
        } else {
            bx -= u.buttonWidth(dlgCancel, null);
            u.button(dlgCancel, null, bx, by, true, "dlg:cancel", this::closeDialog);
        }
    }

    /** The big sheet for release notes, explainers and QR codes: scrolls, one primary button. */
    private void drawWideSheet() {
        float w = Math.min(640, u.W - 64), x = (u.W - w) / 2, y = 16, h = Ui.H - 32;
        u.box(x, y, w, h, Ui.S1, Ui.LINE, 1.5f);
        u.text(dlgTitle, x + 16, y + 16 + 17, 16, u.s600, Ui.INK, w - 32);
        float top = y + 46, bottom = y + h - 16 - 40 - 12, cw = w - 32;
        if (dlgQr != null) {   // B15: the QR on the right, the words beside it
            float qs = Math.min(220, bottom - top);
            u.qrBox(dlgQr, x + w - 16 - qs, top, qs);
            cw = w - 32 - qs - 16;
        }
        List<Object[]> rows = new ArrayList<>();   // {text, size, typeface, colour, gapBefore}
        for (String l : dlgLines) {
            if (l.startsWith("# ")) rows.add(new Object[]{l.substring(2), 15f, u.s600, Ui.INK, 12f});
            else if (l.startsWith("## ")) rows.add(new Object[]{l.substring(3), 14f, u.s600, Ui.ACCENT, 8f});
            else if (l.isEmpty()) rows.add(new Object[]{"", 14f, u.s400, Ui.MUTED, 0f});
            else {
                boolean bullet = l.startsWith("• ");
                String body = bullet ? l.substring(2) : l;
                java.util.regex.Matcher hm = HEADLINE.matcher(body);
                if (bullet && hm.matches()) {   // 1.0.2: "Put on player!" bold on its own row, like a headline
                    rows.add(new Object[]{"• " + hm.group(1), 14f, u.s600, Ui.INK, 8f});
                    for (String wl : u.wrap(hm.group(2), 14, u.s400, cw - 14)) rows.add(new Object[]{"   " + wl, 14f, u.s400, Ui.MUTED, 0f});
                    continue;
                }
                List<String> wr = u.wrap(body, 14, u.s400, cw - (bullet ? 14 : 0));
                for (int i = 0; i < wr.size(); i++)
                    rows.add(new Object[]{(bullet ? (i == 0 ? "• " : "   ") : "") + wr.get(i), 14f, u.s400, bullet ? Ui.MUTED : Ui.INK, i == 0 ? 4f : 0f});
            }
        }
        float total = 0;
        for (Object[] r : rows) total += 20 + (float) r[4];
        float o = scrollArea("dlg", x, top, cw + 16, bottom - top, total);
        clip(x, top, w, bottom - top);
        float ly = top - o;
        for (Object[] r : rows) {
            ly += (float) r[4] + 20;
            if (ly > top - 4 && ly < bottom + 24) u.text((String) r[0], x + 16, ly - 6, (float) r[1], (android.graphics.Typeface) r[2], (int) r[3], cw);
        }
        if (o < total - (bottom - top) - 1) u.fadeBottom(x + 1, bottom - 28, cw + 16, 28, Ui.S1);
        u.c.restore();
        float bx = x + w - 16, by = y + h - 16 - 40;
        if (dlgRun != null) {
            bx -= u.buttonWidth(dlgAction, null);
            u.button(dlgAction, null, bx, by, true, "dlg:action", this::sheetConfirm);
            bx -= 8 + u.buttonWidth(dlgCancel, null);
            u.button(dlgCancel, null, bx, by, false, "dlg:cancel", this::closeDialog);
        } else if (dlgCancel != null) {
            bx -= u.buttonWidth(dlgCancel, null);
            u.button(dlgCancel, null, bx, by, true, "dlg:cancel", this::closeDialog);
        }
        if (dlgPhone != null) {
            bx -= 8 + u.buttonWidth("Read on phone", null);
            u.button("Read on phone", null, bx, by, false, "dlg:phone", this::readOnPhone);
        }
        if (o < total - (bottom - top) - 1) u.text("Scroll for more", x + 16, by + 25, 12, u.s400, Ui.MUTED, 200);
    }

    /** Lays the real EditText over the drawn NAME box (pixels), only when it moved. */
    private void placeInput(float x, float y, float w, float h) {
        if (input == null) return;
        RectF px = new RectF(u.X(x + 2), u.Y(y + 2), u.X(x + w - 2), u.Y(y + h - 2));
        if (px.equals(inputAt)) return;
        inputAt.set(px);
        final float s = u.s;
        post(() -> {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(px.width()), Math.round(px.height()));
            lp.leftMargin = Math.round(px.left);
            lp.topMargin = Math.round(px.top);
            input.setLayoutParams(lp);
            input.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 15 * s);
            int pad = Math.round(10 * s);
            input.setPadding(pad, 0, pad, 0);
            input.setTypeface(u.s400);
            if (input.getVisibility() == View.VISIBLE && !input.hasFocus()) input.requestFocus();
        });
    }

    private void drawToast() {
        float w = Math.min(u.measure(toast, 13, u.s500) + 32, u.W - 64);
        float x = (u.W - w) / 2, y = FOOT_Y - 46;
        u.box(x, y, w, 36, Ui.S2, Ui.LINE, 1.5f);
        u.middle(toast, x + 16, y, 36, 13, u.s500, Ui.INK, w - 32);
    }

    // ================================================================ input

    private float downX, downY, downOff;
    private Area dragArea;
    private boolean dragging;

    private Area areaAt(float px, float py) {
        for (int i = areas.size() - 1; i >= 0; i--) if (areas.get(i).r.contains(px, py)) return areas.get(i);
        return null;
    }

    /** B12: the mouse wheel (and a phone mirror's scroll) arrives as ACTION_SCROLL, not as a touch. */
    @Override public boolean onGenericMotionEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_SCROLL) return super.onGenericMotionEvent(e);
        float v = e.getAxisValue(MotionEvent.AXIS_VSCROLL);
        if (v == 0) return super.onGenericMotionEvent(e);
        Area ar = areaAt(e.getX(), e.getY());
        if (ar == null && dlgTitle != null) for (Area x : areas) if (x.id.equals("dlg")) ar = x;
        if (ar == null || ar.max <= 0) return super.onGenericMotionEvent(e);
        keyMode = false;
        offs.put(ar.id, Math.max(0, Math.min(ar.max, off(ar.id) + (v > 0 ? -48 : 48))));
        invalidate();
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); dragging = false;
                dragArea = areaAt(downX, downY);
                if (dlgTitle != null && dragArea != null && !dragArea.id.equals("dlg")) dragArea = null;
                downOff = dragArea == null ? 0 : off(dragArea.id);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragArea != null && dragArea.max > 0 && (dragging || Math.abs(e.getY() - downY) > 12 * u.s)) {
                    dragging = true;
                    keyMode = false;
                    offs.put(dragArea.id, Math.max(0, Math.min(dragArea.max, downOff - (e.getY() - downY) / u.s)));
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
        if (focus == null) { invalidate(); return true; }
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
        if (dlgTitle != null) {
            if (dy < 0 && inputOk != null && input != null) { keyMode = false; input.requestFocus(); invalidate(); return true; }
            Area d = null;
            for (Area x : areas) if (x.id.equals("dlg")) d = x;
            if (dy != 0 && d != null && d.max > 0) { offs.put("dlg", Math.max(0, Math.min(d.max, off("dlg") + dy * 48))); invalidate(); return true; }
        }
        if (focus.startsWith("cell:")) {
            if (dy != 0) { editCell = focus; stepCell(-dy); return true; }   // ▲ = +5 dB, ▼ = -5 dB
            if (moveCell(dx)) { invalidate(); return true; }
            // ▲▼ edit the cells, so the arrows can't leave the grid downwards: ▶ past the last cell goes to the
            // tools under it (from there ▼ reaches the options and the buttons, ▲ comes back to the cells)
            if (dx > 0 && focus.equals("cell:R:" + (N - 1))) { focus = "minus"; invalidate(); return true; }
        }
        if (dy != 0 && listStep("cfg:", "cfg", configs == null ? 0 : configs.size(), dy, i -> sel = i)) return true;
        if (dy != 0 && listStep("item:", "items", items == null ? 0 : items.size(), dy, i -> itemSel = i)) return true;
        if (dy != 0 && listStep("exp:", "exp", configs == null ? 0 : configs.size(), dy, null)) return true;
        String next = nearest(hit(focus), dx, dy);
        if (next == null && dy != 0) {   // B14: ▲▼ scroll a list that has nothing more to focus (the check)
            for (Area ar : areas) if (ar.max > 0 && !ar.id.equals("dlg")) {
                offs.put(ar.id, Math.max(0, Math.min(ar.max, off(ar.id) + dy * 48)));
                invalidate();
                return true;
            }
        }
        if (next != null) {
            focus = next;
            if (next.startsWith("cell:")) editCell = next;
            if (next.startsWith("cfg:")) sel = Integer.parseInt(next.substring(4));
        }
        invalidate();
        return true;
    }

    /** ▲▼ inside a scrolling list: the next row, scrolled into view (rows off screen have no hit to find). */
    private boolean listStep(String prefix, String area, int n, int dy, Ui.IntRun select) {
        if (!focus.startsWith(prefix)) return false;
        int i = Integer.parseInt(focus.substring(prefix.length())) + dy;
        if (i < 0 || i >= n) return false;
        if (select != null) select.run(i);
        focus = prefix + i;
        wantRow.put(area, i);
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
        Screen to = backTarget();
        if (to == null) a.finishApp(); else go(to);
    }

    // for MainActivity's save-name and the check
    String stamp() { return new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()); }
}
