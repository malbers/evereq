package com.malbers.evereq;

import android.app.Activity;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * EverEQ: audiogram -> Parametric EQ for the Eversolo, entered by hand, checked by reading it back.
 * READ-ONLY on the player (EqApi refuses anything but get* routes). Its own files go to Download/EverEQ only.
 * The update check, update pill, what's-new offer and installer cleanup are EverSignal's, pointed at malbers/evereq.
 */
public class MainActivity extends Activity implements EqView.Actions {
    static final String OUR_DIR = Environment.DIRECTORY_DOWNLOADS + "/EverEQ";
    private static final String USER_AGENT = "EverEQ/" + BuildConfig.VERSION_NAME + " ( https://youtube.com/@malbers )";
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final EqApi api = new EqApi("127.0.0.1");
    private EqView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new EqView(this, this);
        view.version = BuildConfig.VERSION_NAME;
        view.beta = prefs().getBoolean("beta", false);
        view.left = Saved.decode(prefs().getString("in_L", null));
        view.right = Saved.decode(prefs().getString("in_R", null));
        view.strength = prefs().getInt("strength", 50) == 100 ? 100 : 50;
        float bass = prefs().getFloat("bass", 3f);
        view.bass = bass == 2f ? 2 : bass == 0f ? 0 : 3;
        view.perEar = prefs().getBoolean("per_ear", true);
        view.tinnitus = new Tinnitus(prefs().getInt("tin_mode", 0), prefs().getInt("tin_L", 0), prefs().getInt("tin_R", 0));
        setContentView(root());
        view.requestFocus();
        immersive();
        restoreScreen();
        reloadConfigs();
        readModel();
        showUpdate();
        checkForUpdate();
        whatsNewAfterUpdate();
        offerInstallerCleanup();
    }

    /**
     * 1.0.3: the canvas, plus the sheets' NAME box: a real EditText (so the player's on-screen keyboard works) that
     * EqView lays over the box it draws. Hidden until a sheet asks for a name.
     */
    private View root() {
        FrameLayout box = new FrameLayout(this);
        box.addView(view, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(EqWrite.NAME_MAX)});
        e.setTextColor(Ui.INK);
        e.setHighlightColor(0x665FD0E0);
        e.setBackgroundColor(0x00000000);
        e.setGravity(android.view.Gravity.CENTER_VERTICAL);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setHintTextColor(Ui.MUTED);
        // 1.0.4: the same box is the headphone search while the Import screen shows it; Done then just puts the keyboard away
        e.setOnEditorActionListener((v, id, ev) -> { if (view.searchOn && !view.dialogOpen()) view.searchDone(); else view.sheetConfirm(); return true; });
        e.setOnKeyListener((v, code, ev) -> {
            if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (view.searchOn && !view.dialogOpen()) return false;
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) { view.focusSheetButtons(); return true; }   // on to Cancel / the action
            if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) { view.sheetConfirm(); return true; }
            return false;
        });
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) {
                if (view.searchOn && !view.dialogOpen()) view.searchTyped(s.toString());
            }
        });
        e.setVisibility(View.GONE);
        box.addView(e, new FrameLayout.LayoutParams(1, 1));
        view.input = e;
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        return box;
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        // back from the Eversolo's EQ screen: refresh the list (and the check, if that's where we were)
        if (view != null && view.screen == EqView.Screen.CONFIGS) reloadConfigs();
    }

    @Override protected void onDestroy() {
        stopLink();
        super.onDestroy();
    }

    /** B9 (device test 12/14): reopen where you left off; the result is rebuilt from the saved entry. */
    private void restoreScreen() {
        EqView.Screen to;
        try { to = EqView.Screen.valueOf(prefs().getString("screen", "CONFIGS")); } catch (Exception e) { to = EqView.Screen.CONFIGS; }
        if ((to == EqView.Screen.RESULT || to == EqView.Screen.GUIDE || to == EqView.Screen.CHECK) && view.hasInput()) {
            view.computeResult();
            view.checkName = prefs().getString("check_name", null);
            view.restore(to);
            if (to == EqView.Screen.CHECK) runCheck();
        } else if (to == EqView.Screen.AUDIOGRAM || to == EqView.Screen.TINNITUS) {
            view.restore(to);
        }
    }

    @Override public void screenChanged(EqView.Screen s) {
        prefs().edit().putString("screen", s.name()).apply();
        if (s == EqView.Screen.GUIDE) startLink(); else stopLink();
    }

    // ---- B8: the S4 phone link (home network only, while S4 is the current screen)

    private PhoneLink link;

    private void startLink() {
        stopLink();
        if (view.result == null) return;
        final PhoneLink l = new PhoneLink();
        l.setPage(PhoneLink.page(view.result));
        link = l;
        view.phoneUrl = null;
        view.phoneStarting = true;
        background("phone-link-start", () -> {
            String url = null;
            try {
                String host = PhoneLink.homeAddress();
                if (host != null) { l.start(-1); url = l.url(host); }
            } catch (Exception ignored) { }
            final String u = url;
            ui.post(() -> {
                if (link != l) { l.stop(); return; }   // left S4 meanwhile
                view.phoneStarting = false;
                view.phoneUrl = u;
                view.invalidate();
            });
        });
    }

    private void stopLink() {
        if (link != null) link.stop();
        link = null;
        if (view != null) { view.phoneUrl = null; view.phoneStarting = false; }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (view != null && view.key(code)) return true;
        return super.onKeyDown(code, e);
    }

    @Override public void onBackPressed() { view.back(); }

    private SharedPreferences prefs() { return getSharedPreferences("prefs", MODE_PRIVATE); }

    private static String now(String fmt) { return new SimpleDateFormat(fmt, Locale.US).format(new Date()); }

    private void background(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    // ================================================================ the player (read-only)

    @Override public void reloadConfigs() {
        background("configs", () -> {
            List<EqConfigs.Config> list = null;
            String err = null;
            try {
                list = EqConfigs.parse(api.get(EqApi.CONFIG_LIST));
                if (list == null) err = "The player's reply wasn't an EQ config list. EverEQ was built on firmware 1.6.40, which reports them.";
            } catch (Exception e) {
                err = "The player didn't answer (" + e.getClass().getSimpleName() + "). EverEQ runs on the Eversolo itself and asks its own API.";
            }
            final List<EqConfigs.Config> l = list;
            final String er = err;
            ui.post(() -> view.setConfigs(l, er, now("HH:mm")));
        });
    }

    private void readModel() {
        background("model", () -> {
            try {
                JSONObject j = new JSONObject(api.model());
                String m = find(j, "disModel");
                if (m == null || m.isEmpty()) m = find(j, "model");
                String fw = find(j, "firmware");
                String t = (m == null ? "Eversolo" : m) + (fw == null || fw.isEmpty() ? "" : " · fw " + fw);
                final String raw = find(j, "model"), dis = find(j, "disModel");
                ui.post(() -> { view.model = t; fbModel = raw; fbDisModel = dis; fbFirmware = fw; view.invalidate(); });
            } catch (Exception ignored) { }
        });
    }

    /** The first string under this key, anywhere in the reply. */
    private static String find(Object o, String key) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            Object v = j.opt(key);
            if (v instanceof String) return (String) v;
            for (java.util.Iterator<String> it = j.keys(); it.hasNext(); ) {
                String r = find(j.opt(it.next()), key);
                if (r != null) return r;
            }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) {
                String r = find(a.opt(i), key);
                if (r != null) return r;
            }
        }
        return null;
    }

    /**
     * Export (beta.1-4, E2; 1.0.3: the configs picked on the Export tab): ONE FILE PER CONFIG, named after it with
     * the date ("Audiogram 50% (best) 2026-12-15.json"), in Download/EverEQ/exports. Never overwrites: Android adds
     * " (1)" to a name taken the same day. The configs are read fresh from the player, so the files hold its own JSON.
     */
    @Override public void exportConfigs(java.util.Set<Integer> ids) {
        view.toast("Exporting…", 3000);
        background("export", () -> {
            String msg;
            boolean ok = false;
            try {
                String body = api.get(EqApi.CONFIG_LIST);
                List<ImportSources.Item> picked = ImportSources.picked(ImportSources.items(body), ids);
                if (picked.isEmpty()) throw new java.io.IOException("none of those configs are in the player's reply");
                String date = now("yyyy-MM-dd");
                for (ImportSources.Item it : picked)
                    saveOurs(ImportSources.exportName(it.parsed.name, date), ImportSources.exportText(it.raw), "exports", "application/json");
                msg = "Saved " + picked.size() + (picked.size() == 1 ? " config" : " configs") + ", one file each, to Download › EverEQ › exports.";
                ok = true;
                ui.post(() -> view.fileItems = null);   // re-read on the next look
            } catch (Exception e) {
                msg = "Couldn't export: " + e.getMessage();
            }
            final String m = msg;
            final boolean good = ok;
            ui.post(() -> view.exported(good, m));
        });
    }

    /** S5: read the configs again and compare the named one with the result. */
    @Override public void runCheck() {
        view.checking = true; view.report = null; view.checkError = null; view.checkPick = null;
        view.invalidate();
        final Audiogram.Result r = view.result;
        final String want = view.checkName != null ? view.checkName : Guide.configName(r);
        background("check", () -> {
            List<EqConfigs.Config> list = null;
            String err = null;
            try {
                list = EqConfigs.parse(api.get(EqApi.CONFIG_LIST));
                if (list == null) err = "The player's reply wasn't an EQ config list.";
            } catch (Exception e) {
                err = "The player didn't answer (" + e.getClass().getSimpleName() + ").";
            }
            final List<EqConfigs.Config> l = list;
            final String er = err;
            ui.post(() -> {
                view.checking = false;
                view.checkReadAt = now("HH:mm");
                if (er != null) view.checkError = er;
                else {
                    EqConfigs.Config c = EqConfigs.find(l, want);
                    if (c != null) {
                        view.checkName = c.name;
                        prefs().edit().putString("check_name", c.name).apply();
                        view.report = Check.compare(r, c);
                    }
                    else view.checkPick = l;
                }
                view.invalidate();
            });
        });
    }

    // ================================================================ 1.0.2: Put on player (EqWrite)

    /** Read the config names (so the suggested name is free), then ask for a name. */
    @Override public void putOnPlayer() {
        final Audiogram.Result r = view.result;
        if (r == null) return;
        background("names", () -> {
            List<String> names = new ArrayList<>();
            String err = null;
            try {
                List<EqConfigs.Config> l = EqConfigs.parse(api.get(EqApi.CONFIG_LIST));
                if (l == null) err = "The player's reply wasn't an EQ config list.";
                else for (EqConfigs.Config c : l) names.add(c.name);
            } catch (Exception e) {
                err = "The player didn't answer (" + e.getClass().getSimpleName() + ").";
            }
            final String er = err;
            ui.post(() -> {
                if (er != null) view.bar(EqView.Screen.RESULT, Ui.BAR_DANGER, null, er, null);
                else askName(r, names, EqWrite.suggestName(r, names));
            });
        });
    }

    /** Put on player's name sheet (1.0.3: in-app, was an Android dialog). A taken or empty name shows under the box. */
    private void askName(Audiogram.Result r, List<String> names, String text) {
        view.ask("Put on player", "Makes a **new** EQ config on this player with these bands"
                + (r.perEar ? ": Independent EQ on (L and R rows) and" : " and") + " EQ gain " + Check.db(r.start)
                + ". Your other configs are not changed.",
            text, "Create config", n -> EqWrite.nameProblem(n, names), n -> create(r, n));
    }

    /** Add a blank config, save the result into it, read it back and show the check (S5). */
    private void create(Audiogram.Result r, String name) {
        view.busy("Putting it on the player", "Creating " + name + " and saving the bands…");
        background("put", () -> {
            boolean added = false;
            EqConfigs.Config made = null;
            String err = null;
            try {
                EqWrite w = new EqWrite("127.0.0.1");
                JSONObject blank = w.add(name);
                added = true;
                int id = blank.getInt("id");
                w.save(EqWrite.fill(blank, r));
                List<EqConfigs.Config> l = EqConfigs.parse(api.get(EqApi.CONFIG_LIST));
                if (l != null) for (EqConfigs.Config c : l) if (c.id == id) made = c;
                if (made == null) err = "Created " + name + ", but it isn't in the player's list. Look on its EQ screen.";
            } catch (Exception e) {
                String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                err = added ? "Made an empty config " + name + " but couldn't save the bands (" + why + "). "
                        + "Delete it on the player's EQ screen, then try again."
                    : "Couldn't create the config: " + why;
            }
            final EqConfigs.Config c = made;
            final String er = err;
            ui.post(() -> {
                view.closeSheet();
                if (er != null) { view.bar(EqView.Screen.RESULT, Ui.BAR_DANGER, null, er, null); return; }
                view.checkName = c.name;
                prefs().edit().putString("check_name", c.name).apply();
                view.madeHere = true; view.madeAt = now("HH:mm"); view.selectId = c.id;   // L3 + L2
                view.checking = false; view.checkError = null; view.checkPick = null;
                view.checkReadAt = now("HH:mm");
                view.report = Check.compare(r, c);
                view.go(EqView.Screen.CHECK);
                // 1.0.3: a status bar on the check replaces the "Done!" pop-up; the next step is on the screen
                boolean all = view.report.allMatch();
                view.bar(EqView.Screen.CHECK, all ? Ui.BAR_OK : Ui.BAR_WARN, c.name, all ? "is on this player."
                    : "is on this player, but " + view.report.headline().toLowerCase(Locale.US) + ": see the list.", null);
            });
        });
    }

    // ================================================================ 1.0.2 Import (ImportSources + EqWrite)

    @Override public void findPlayers() {
        view.searching = true;
        view.invalidate();
        background("find", () -> {
            List<ImportSources.Source> found = ImportSources.findPlayers(PhoneLink.homeAddress());
            ui.post(() -> {
                view.searching = false;
                view.players = found;
                if (!found.isEmpty()) prefs().edit().putString("import_players", ImportSources.remember(found)).apply();   // remember
                view.invalidate();
            });
        });
    }

    @Override public List<ImportSources.Source> rememberedPlayers() {
        return ImportSources.remembered(prefs().getString("import_players", null));
    }

    @Override public void typeAddress() {
        String last = prefs().getString("import_host", null);
        String self = PhoneLink.homeAddress();
        String start = last != null ? last : self != null ? self.substring(0, self.lastIndexOf('.') + 1) : "192.168.1.";
        view.ask("Another player's address", "The other Eversolo's address on your network, e.g. `192.168.1.236` "
                + "(Settings › Network on that player).", start, "Read",
            h -> ImportSources.validHost(h) ? null : "That isn't an address like 192.168.1.236.", h -> {
                prefs().edit().putString("import_host", h.trim()).apply();
                background("typed", () -> {
                    ImportSources.Source s = ImportSources.player(h);
                    ui.post(() -> {
                        List<ImportSources.Source> l = view.players == null ? new ArrayList<>() : new ArrayList<>(view.players);
                        l.removeIf(x -> s.host.equals(x.host));
                        l.add(0, s);
                        view.players = l;
                        prefs().edit().putString("import_players", ImportSources.remember(l)).apply();   // remember
                        view.pickSource(s);
                    });
                });
            });
    }

    private static final int FILES_REQUEST = 21;
    private static final String READ = android.Manifest.permission.READ_EXTERNAL_STORAGE;

    @Override public void readFiles() {
        if (checkSelfPermission(READ) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{READ}, FILES_REQUEST);
            return;
        }
        view.filesReading = true;
        view.invalidate();
        background("files", () -> {
            File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            List<ImportSources.Item> l = ImportSources.fileItems(dl);
            ui.post(() -> view.showFiles(l));
        });
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != FILES_REQUEST) return;
        if (checkSelfPermission(READ) == android.content.pm.PackageManager.PERMISSION_GRANTED) readFiles();
        else view.toast("Without file access EverEQ can't read the export files. Copying from another player still works.", 7000);
    }

    @Override public void readSource(ImportSources.Source s) {
        background("source", () -> {
            List<ImportSources.Item> l = null;
            String err = null;
            try {
                String text = s.host != null ? new EqApi(s.host).get(EqApi.CONFIG_LIST) : ImportSources.read(s.file);
                if (text == null) err = "Couldn't read " + s.label + ".";
                else l = ImportSources.items(text);
            } catch (Exception e) {
                err = "Couldn't reach " + s.label + " (" + e.getClass().getSimpleName() + "). Is it on, on the same network?";
            }
            final List<ImportSources.Item> items = l;
            final String er = err;
            ui.post(() -> view.setItems(s, items, er));
        });
    }

    // ================================================================ 1.0.4 headphone lookup (AutoEq)

    private static final long INDEX_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000;

    /**
     * The AutoEq index: this player's saved copy when it is under a week old (no network), else one download, saved
     * for next time. If the download fails, an older saved copy is better than nothing.
     */
    @Override public void readAutoEqIndex() {
        background("autoeq-index", () -> {
            File f = new File(getCacheDir(), "autoeq-index.md");
            List<AutoEq.Entry> list = null;
            String err = null;
            try {
                String text = null;
                if (f.isFile() && System.currentTimeMillis() - f.lastModified() < INDEX_MAX_AGE_MS) text = ImportSources.read(f);
                if (text == null || AutoEq.parseIndex(text).isEmpty()) {
                    try {
                        text = EqApi.fetch(AutoEq.INDEX_URL, 10000, 30000);
                        if (!AutoEq.parseIndex(text).isEmpty())
                            java.nio.file.Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
                    } catch (Exception net) {
                        String old = f.isFile() ? ImportSources.read(f) : null;
                        if (old == null) throw net;
                        text = old;
                    }
                }
                list = AutoEq.parseIndex(text);
                if (list.isEmpty()) err = "AutoEq's headphone list wasn't in the form EverEQ expects. Try again later.";
            } catch (Exception e) {
                err = "Couldn't get the headphone list (" + e.getClass().getSimpleName() + "). Is this player online?";
            }
            final List<AutoEq.Entry> l = list == null || list.isEmpty() ? null : list;
            final String er = err;
            ui.post(() -> view.setAutoEqIndex(l, er));
        });
    }

    /** Every profile of one headphone: one small text file each. A profile the player can't hold is left out, and said so. */
    @Override public void readAutoEqProfiles(String name, List<AutoEq.Entry> entries) {
        background("autoeq-profiles", () -> {
            List<ImportSources.Item> out = new ArrayList<>();
            int skipped = 0, unreachable = 0;
            String why = null;
            for (AutoEq.Entry e : entries) {
                try {
                    ImportSources.Item it = AutoEq.item(EqApi.fetch(e.url(), 8000, 15000), AutoEq.configName(e));
                    out.add(it);
                } catch (IllegalArgumentException bad) {
                    skipped++;
                    if (why == null) why = bad.getMessage();
                } catch (Exception net) {
                    unreachable++;
                }
            }
            String err = null;
            if (out.isEmpty() && unreachable > 0) err = "Couldn't reach AutoEq (is this player online?). Try again.";
            String note = skipped > 0 ? (skipped == 1 ? "1 profile left out: " : skipped + " profiles left out: ") + (why == null ? "the player can't hold it." : why)
                : unreachable > 0 ? unreachable + (unreachable == 1 ? " profile" : " profiles") + " couldn't be read." : null;
            final String er = err, nt = note;
            final List<ImportSources.Item> items = out;
            ui.post(() -> {
                if (!name.equals(view.aeName)) return;   // the owner went back and picked another headphone meanwhile
                view.itemsNote = items.isEmpty() ? null : nt;
                view.setItems(EqView.AUTOEQ, items, er);
            });
        });
    }

    @Override public void importItem(ImportSources.Item item, String from) {
        background("names", () -> {
            List<String> names = new ArrayList<>();
            String err = null;
            try {
                List<EqConfigs.Config> l = EqConfigs.parse(api.get(EqApi.CONFIG_LIST));
                if (l == null) err = "This player's reply wasn't an EQ config list.";
                else for (EqConfigs.Config c : l) names.add(c.name);
            } catch (Exception e) {
                err = "This player didn't answer (" + e.getClass().getSimpleName() + ").";
            }
            final String er = err;
            ui.post(() -> {
                if (er != null) view.bar(EqView.Screen.IMPORT, Ui.BAR_DANGER, null, er, null);
                else askImportName(item, from, names, EqWrite.freeName(item.parsed.name, names));
            });
        });
    }

    /** 1.0.3: the in-app Import sheet; `from` names the source file in mono. */
    private void askImportName(ImportSources.Item item, String from, List<String> names, String text) {
        view.ask("Import a config", "Copies “" + item.parsed.name + "” from " + from + " into a **new** EQ config on this "
                + "player. Your other configs are not changed.",
            text, "Import", n -> EqWrite.nameProblem(n, names), n -> doImport(item, from.replace("`", ""), n));
    }

    /** Add a blank config here, pour the original into it, read it back and compare. Then home, with it selected. */
    private void doImport(ImportSources.Item item, String from, String name) {
        view.busy("Importing", "Copying " + name + " from " + from + "…");
        background("import", () -> {
            boolean added = false;
            int id = -1;
            EqWrite.Copy cp = null;
            List<String> diffs = null;
            String err = null;
            try {
                EqWrite w = new EqWrite("127.0.0.1");
                JSONObject blank = w.add(name);
                added = true;
                id = blank.getInt("id");
                cp = item.overlay ? EqWrite.overlay(blank, item.raw) : EqWrite.copy(blank, item.raw);
                w.save(cp.config);
                JSONObject back = null;
                for (ImportSources.Item it : ImportSources.items(api.get(EqApi.CONFIG_LIST)))
                    if (it.parsed.id == id) back = it.raw;
                if (back == null) err = "Imported " + name + ", but it isn't in this player's list. Look on its EQ screen.";
                else diffs = EqWrite.compareCopy(cp.config, back);
            } catch (Exception e) {
                String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                err = added ? "Made an empty config " + name + " but couldn't copy the settings (" + why + "). "
                        + "Delete it on the player's EQ screen, then try again."
                    : "Couldn't import: " + why;
            }
            final String er = err;
            final int newId = id;
            final EqWrite.Copy c = cp;
            final List<String> d = diffs;
            ui.post(() -> {
                view.closeSheet();
                if (er != null) { view.bar(EqView.Screen.IMPORT, Ui.BAR_DANGER, null, er, null); return; }
                // 1.0.3: home with the new config selected and a status bar (was a "Done!" pop-up); what differs,
                // and EverEQ's notes on the copy, stay one tap away under Details
                List<String> more = new ArrayList<>();
                more.add("Copied from " + from + ".");
                if (d.isEmpty()) more.add("Everything matches the original: the bands on both rows, EQ GAIN and the switches.");
                else {
                    more.add("# Differs from the original");
                    for (int i = 0; i < Math.min(8, d.size()); i++) more.add("• " + d.get(i));
                    if (d.size() > 8) more.add("• … and " + (d.size() - 8) + " more");
                }
                for (String n : c.notes) more.add("• " + n);
                more.add("");
                more.add("Next: Configure output EQ › your output › pick " + name + ".");
                view.selectId = newId;
                view.go(EqView.Screen.CONFIGS);
                boolean same = d.isEmpty();
                view.bar(EqView.Screen.CONFIGS, same ? Ui.BAR_OK : Ui.BAR_WARN, name,
                    (same ? "is on this player. Everything matches the original."
                        : "is on this player, but " + d.size() + (d.size() == 1 ? " thing differs" : " things differ") + " from the original.")
                    + " Next: pick it under Configure output EQ.", (same && c.notes.isEmpty()) ? null : more);
            });
        });
    }

    // ================================================================ saving (Download/EverEQ only)

    @Override public void saveResult() {
        final Audiogram.Result r = view.result;
        StringBuilder t = new StringBuilder("EverEQ result, " + now("yyyy-MM-dd HH:mm") + "\n");
        t.append(r.strength).append("%, ").append(r.bass > 0 ? "bass lift +" + Check.q(r.bass) + " dB" : "no bass lift")
            .append(", ").append(r.perEar ? "each ear its own curve" : "both ears averaged").append("\n");
        if (Tinnitus.applied(r)) t.append("Tinnitus ").append(Tinnitus.nameTag(r)).append(" (experimental)").append(r.tested ? "" : ", no audiogram").append("\n");
        t.append("EQ GAIN: START ").append(Guide.plain(r.start)).append(" dB, clip-safe ").append(Guide.plain(r.clipSafe)).append(" dB\n\n");
        int i = 1;
        for (String s : Guide.steps(r)) if (!s.startsWith("Scan the code")) t.append(i++).append(". ").append(s).append('\n');   // no QR in a text file
        t.append('\n').append(Guide.qrText(r)).append('\n');
        background("save", () -> {
            String msg;
            boolean ok = false;
            try {
                String name = "result-" + now("yyyyMMdd-HHmmss") + ".txt";
                saveOurs(name, t.toString(), null, "text/plain");
                msg = "Saved a copy to Download › EverEQ › `" + name + "`.";
                ok = true;
            } catch (Exception e) {
                msg = "Couldn't save: " + e.getMessage();
            }
            final String m = msg;
            final boolean good = ok;
            ui.post(() -> view.bar(EqView.Screen.RESULT, good ? Ui.BAR_OK : Ui.BAR_DANGER, null, m, null));
        });
    }

    /**
     * Every file EverEQ writes goes to Download/EverEQ (EverSignal's rule). The A6's storage can lag behind a folder
     * it just made, so: try, wait, try again, and once more (EverSignal's saveOurs). Through MediaStore, so no storage
     * permission is needed.
     */
    private String saveOurs(String name, String text, String sub, String mime) throws Exception {
        String rel = sub == null || sub.isEmpty() ? OUR_DIR : OUR_DIR + "/" + sub;
        Exception first = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                if (attempt > 0) Thread.sleep(600L * attempt);
                saveText(name, text, rel, mime);
                return rel;
            } catch (Exception e) { if (first == null) first = e; }
        }
        throw first;
    }

    private void saveText(String name, String text, String rel, String mime) throws Exception {
        android.content.ContentResolver cr = getContentResolver();
        Uri u = null;
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, rel);
            cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
            u = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new java.io.IOException("Android gave no file");
            try (java.io.OutputStream o = cr.openOutputStream(u, "w")) {
                if (o == null) throw new java.io.IOException("Android gave no stream");
                o.write(text.getBytes(StandardCharsets.UTF_8));
            }
            android.content.ContentValues done = new android.content.ContentValues();
            done.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(u, done, null, null);
        } catch (Exception e) {
            if (u != null) { try { cr.delete(u, null, null); } catch (Exception ignored) { } }
            throw e;
        }
    }

    // ================================================================ small actions

    @Override public void inputChanged() {
        prefs().edit().putString("in_L", Saved.encode(view.left)).putString("in_R", Saved.encode(view.right))
            .putInt("strength", view.strength).putFloat("bass", (float) view.bass).putBoolean("per_ear", view.perEar)
            .putInt("tin_mode", view.tinnitus.mode).putInt("tin_L", view.tinnitus.left == null ? 0 : view.tinnitus.left)
            .putInt("tin_R", view.tinnitus.right == null ? 0 : view.tinnitus.right).apply();
    }

    @Override public void openEverSignal() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.malbers.eversignal");
        if (i == null) {   // B15: a QR to the README (the player has no browser), not a dead-end message
            view.showQr("EverSignal isn't on this player",
                "EverSignal is my free app for the Eversolo. Its Level page shows HOT, for the last step here: play your "
                + "most bass-heavy track loud, and if HOT lights, take EQ GAIN down 1 dB.\n\n"
                + "Scan the code to read about it and how to install it.",
                "https://github.com/malbers/eversignal");
            return;
        }
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override public void finishApp() { finish(); }

    /** What the player reported, kept for the feedback link (null until read). */
    private String fbModel, fbDisModel, fbFirmware;

    /** 1.0.2: Settings > Send feedback. A QR to EverEQ's own form, pre-filled; nothing is sent from the player. */
    @Override public void feedback(EqView.Screen from) {
        String details = FeedbackLink.details(BuildConfig.VERSION_NAME, fbModel, fbDisModel,
            android.os.Build.VERSION.RELEASE, from == null ? null : from.label, prefs().getString("upd_diag", null));
        String url = FeedbackLink.url(FeedbackLink.modelChoice(fbDisModel, fbModel), fbFirmware, details);
        view.showQr("Send feedback",
            "Found a bug, have an idea, or tried EverEQ on your Eversolo? Scan the code with your phone to open the "
            + "feedback form. No account needed, and I read every one.\n\n"
            + "Your model and EverEQ version are filled in for you. Nothing is sent from the player, and your "
            + "audiogram never goes in the form.",
            url);
    }

    // ================================================================ update check (EverSignal's, unchanged in behaviour)

    private long downloadId = -1;
    private String downloadState;   // null, "running", "done", "failed"
    private String downloadDetail;
    private DownloadStatus.Stall stall;

    /** At most once a day, ask GitHub for the latest release; the answer is kept for the pill. */
    private void checkForUpdate() {
        long now = System.currentTimeMillis();
        if (now - prefs().getLong("upd_checked", 0) < DAY_MS) return;
        background("update-check", () -> {
            UpdateCheck.Release r = UpdateCheck.newest(new UpdateCheck.UrlHttp(USER_AGENT), prefs().getBoolean("beta", false));
            if (r == null) return;   // a failed check doesn't use up the day
            prefs().edit().putLong("upd_checked", now).putString("upd_version", r.version).putString("upd_url", r.url)
                .putString("upd_notes", r.notes).apply();
            ui.post(this::showUpdate);
        });
    }

    private String newerVersion() {
        String v = prefs().getString("upd_version", null);
        if (v == null || prefs().getString("upd_url", null) == null) return null;
        return UpdateCheck.isNewer(v, BuildConfig.VERSION_NAME) ? v : null;
    }

    private void showUpdate() {
        String v = newerVersion();
        if (v == null) { view.setUpdate(null, 0); return; }
        String d = downloadDetail == null ? "" : " · " + downloadDetail;
        if ("running".equals(downloadState)) view.setUpdate("Downloading " + v + d, EqView.UPDATE_BUSY);
        else if ("done".equals(downloadState)) view.setUpdate("Install " + v, EqView.UPDATE_OFFER);
        else if ("failed".equals(downloadState)) view.setUpdate("Download failed" + d + " · tap to try again", EqView.UPDATE_FAILED);
        else view.setUpdate("Update to " + v, EqView.UPDATE_OFFER);
        if ("running".equals(downloadState)) view.checkStatus(downloadDetail == null ? "Downloading…" : "Downloading " + downloadDetail, 3000);
        else if ("done".equals(downloadState)) view.checkStatus("Install " + v, 600000);
        else if ("failed".equals(downloadState)) view.checkStatus("Failed: " + downloadDetail, 10000);
    }

    /** The pill: first the next version's notes (from the release text the check already has), then Download. */
    @Override public void update() {
        String v = newerVersion();
        if (v != null && downloadState == null) {
            List<String> lines = ReleaseNotes.fromMarkdown(prefs().getString("upd_notes", null));
            if (!lines.isEmpty()) {
                view.showReleaseNotes("EverEQ " + v + " is available. What's new:", lines, "Download " + v, this::download, v);
                return;
            }
        }
        download();
    }

    @Override public void checkUpdates() {
        view.checkStatus("Checking…", 20000);
        background("update-check-now", () -> {
            UpdateCheck.Release r = UpdateCheck.newest(new UpdateCheck.UrlHttp(USER_AGENT), prefs().getBoolean("beta", false));
            ui.post(() -> {
                if (r == null) { view.checkStatus("Couldn't reach GitHub", 2500); return; }
                prefs().edit().putLong("upd_checked", System.currentTimeMillis()).putString("upd_version", r.version)
                    .putString("upd_url", r.url).putString("upd_notes", r.notes).apply();
                showUpdate();
                String v = newerVersion();
                if (v != null) { view.checkStatus(v + " available", 60000); update(); }
                else view.checkStatus("Up to date", 3000);
            });
        });
    }

    /** Beta updates (off by default). Switching re-checks at once, so the pill follows the new channel. */
    @Override public void toggleBeta() {
        boolean on = !prefs().getBoolean("beta", false);
        prefs().edit().putBoolean("beta", on).remove("upd_version").remove("upd_url").remove("upd_notes").apply();
        view.beta = on;
        showUpdate();
        checkUpdates();
    }

    /** Hand the downloaded APK to Android's installer. False = not possible here (use the Files path). */
    private boolean installDownloaded(String v) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                view.toast("Allow EverEQ to install apps, then come back and tap Install " + v + " again", 8000);
                return true;
            }
            DownloadManager dm = getSystemService(DownloadManager.class);
            Uri apk = downloadId >= 0 ? dm.getUriForDownloadedFile(downloadId) : null;
            if (apk == null) return false;
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(apk, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** The update APK goes to plain Download (the one exception to Download/EverEQ), via Android's download service. */
    private void download() {
        String v = newerVersion();
        String url = prefs().getString("upd_url", null);
        if (v == null || url == null || "running".equals(downloadState)) return;
        if ("done".equals(downloadState)) {
            if (installDownloaded(v)) return;
            view.toast("Open Files › Storage › Download › EverEQ-" + v + ".apk", 8000);
            return;
        }
        DownloadManager dm = getSystemService(DownloadManager.class);
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url))
                .setTitle("EverEQ " + v)
                .setMimeType("application/vnd.android.package-archive")
                .addRequestHeader("User-Agent", USER_AGENT)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "EverEQ-" + v + ".apk");
            downloadId = dm.enqueue(req);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
                finishDownload("failed", "no download service");
            }
            return;
        }
        downloadState = "running";
        downloadDetail = null;
        stall = new DownloadStatus.Stall(System.currentTimeMillis());
        showUpdate();
        pollDownload(dm, v);
    }

    private void pollDownload(DownloadManager dm, String v) {
        ui.postDelayed(() -> {
            int status = -1, reason = 0;
            long bytes = 0, total = -1;
            try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(downloadId))) {
                if (c != null && c.moveToFirst()) {
                    status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                    bytes = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                }
            } catch (Exception ignored) { }
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                finishDownload("done", null);
                view.toast("Downloaded. Tap Install " + v + " to install it", 6000);
                return;
            }
            if (status == DownloadManager.STATUS_FAILED) { finishDownload("failed", DownloadStatus.failReason(reason)); return; }
            if (status == -1) { finishDownload("failed", "cancelled"); return; }
            if (stall.stalled(bytes, System.currentTimeMillis())) {
                try { dm.remove(downloadId); } catch (Exception ignored) { }
                String why = DownloadStatus.waitReason(status, reason);
                finishDownload("failed", why == null ? "stalled" : "stalled, " + why);
                return;
            }
            String wait = DownloadStatus.waitReason(status, reason);
            downloadDetail = wait != null ? wait : DownloadStatus.progress(bytes, total);
            showUpdate();
            pollDownload(dm, v);
        }, 500);
    }

    private void finishDownload(String state, String detail) {
        String v = prefs().getString("upd_version", null);   // one short line for the feedback form
        if (v != null) prefs().edit().putString("upd_diag", DownloadStatus.diag(v, state, 0)).apply();
        downloadState = state;
        downloadDetail = detail;
        if ("failed".equals(state)) downloadState = null;   // a tap tries again
        if ("failed".equals(state)) view.setUpdate("Download failed · " + detail + " · tap to try again", EqView.UPDATE_FAILED);
        else showUpdate();
    }

    /** After an update: the shipped notes, once (never on a first install). */
    private void whatsNewAfterUpdate() {
        String seen = prefs().getString("seen_version", null);
        prefs().edit().putString("seen_version", BuildConfig.VERSION_NAME).apply();
        if (seen == null || seen.equals(BuildConfig.VERSION_NAME)) return;
        ui.postDelayed(() -> view.showReleaseNotes("Updated to EverEQ " + BuildConfig.VERSION_NAME + ". What's new:",
            ReleaseNotes.all(), null, null, BuildConfig.VERSION_NAME), 800);
    }

    // ---- old installers: only EverEQ's own downloads, once per version, only on a tap (Cancel focused)

    private static final class OwnInstaller {
        final long id; final String name; final long size;
        OwnInstaller(long id, String name, long size) { this.id = id; this.name = name; this.size = size; }
    }

    private void offerInstallerCleanup() {
        final int code = BuildConfig.VERSION_CODE;
        if (prefs().getInt("apk_clean_seen", 0) >= code) return;
        background("apk-clean", () -> {
            final List<OwnInstaller> own = ownOldInstallers();
            if (own.isEmpty()) return;
            ui.postDelayed(new Runnable() {
                int waited;
                @Override public void run() {
                    if (view.dialogOpen() && waited++ < 120) { ui.postDelayed(this, 1000); return; }
                    prefs().edit().putInt("apk_clean_seen", code).apply();   // once per version, whatever the answer
                    List<String> names = new ArrayList<>();
                    List<Long> sizes = new ArrayList<>();
                    for (OwnInstaller o : own) { names.add(o.name); sizes.add(o.size); }
                    view.confirm("Remove old EverEQ installers?", ApkCleanup.message(names, sizes, 12), "Remove",
                        () -> removeOwnInstallers(own));
                }
            }, 2500);
        });
    }

    private List<OwnInstaller> ownOldInstallers() {
        List<OwnInstaller> out = new ArrayList<>();
        DownloadManager dm = getSystemService(DownloadManager.class);
        if (dm == null) return out;
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_SUCCESSFUL))) {
            while (c != null && c.moveToNext()) {
                String local = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI));
                if (local == null) continue;
                Uri u = Uri.parse(local);
                String name = u.getLastPathSegment();
                if (!ApkCleanup.isOld(name, BuildConfig.VERSION_NAME)) continue;
                if ("file".equals(u.getScheme()) && u.getPath() != null && !new File(u.getPath()).exists()) continue;
                out.add(new OwnInstaller(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)), name,
                    c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))));
            }
        } catch (Exception ignored) { }
        out.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        return out;
    }

    private void removeOwnInstallers(List<OwnInstaller> own) {
        background("apk-remove", () -> {
            int removed = 0;
            DownloadManager dm = getSystemService(DownloadManager.class);
            if (dm != null) {
                long[] ids = new long[own.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = own.get(i).id;
                try { removed = dm.remove(ids); } catch (Exception ignored) { }
            }
            final int n = removed;
            ui.post(() -> view.toast(n > 0 ? "Removed " + n + (n == 1 ? " old installer." : " old installers.")
                : "Nothing was removed. Delete them in Files › Download.", 5000));
        });
    }
}
