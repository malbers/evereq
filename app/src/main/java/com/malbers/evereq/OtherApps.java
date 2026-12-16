package com.malbers.evereq;

/**
 * 1.0.3 (Michael, device test 12/16: "mirror the screen from eversignal"): Settings › My other apps, the same screen
 * as EverSignal's My free apps (EverSignal FreeApps.java): one tile per app, the picked tile's README is the big QR.
 * Never a pop-up, banner or nag. Pure Java.
 */
final class OtherApps {
    private OtherApps() {}

    static final class App {
        final String name, caption, url;
        final int iconBg;
        App(String name, String caption, String url, int iconBg) { this.name = name; this.caption = caption; this.url = url; this.iconBg = iconBg; }
    }

    /** The screen's heading and the Settings row's subtitle. */
    static final String LABEL = "Free apps I made for the Eversolo";

    /** The line under the QR: the tiles don't look like buttons. */
    static final String HINT = "Tap an app for its own code.";

    /** Picked when the screen opens; one is always picked. */
    static final int FIRST = 0;

    /**
     * App order per the 12/15 ruling (EverSignal, AddMyCoverArt, EverEQ, FixMyRips), minus EverEQ itself. Each link
     * goes to the README, never the bare repo or the download page (Michael 12/15). AddMyCoverArt and FixMyRips
     * captions are EverSignal's (Michael's device pass 12/15); EverSignal's is from its README.
     */
    static final App[] APPS = {
        new App("EverSignal",
            "Shows the whole signal path, from the file to the output, and tells you in plain words whether it's bit-perfect. Plus dynamic range, lyrics in time and full-screen album art.",
            "https://github.com/malbers/eversignal#readme", 0xFF0B0A0A),
        new App("AddMyCoverArt",
            "Fills in missing covers on your rips, plus back covers, booklets and disc art from MusicBrainz and the Cover Art Archive.",
            "https://github.com/malbers/addmycoverart#readme", 0xFF1F2430),
        new App("FixMyRips",
            "Fixes the broken tags and track numbers the Eversolo CD Ripper leaves, and adds real song titles and file names to discs it didn't recognise.",
            "https://github.com/malbers/fixmyrips#readme", 0xFF1F2430),
    };

    static int clamp(int i) { return i >= 0 && i < APPS.length ? i : FIRST; }

    /** The big QR: the picked app's README. */
    static String qrUrl(int selected) { return APPS[clamp(selected)].url; }

    static String qrCaption(int selected) { return "Scan to open " + APPS[clamp(selected)].name + " on your phone, with install steps."; }
}
