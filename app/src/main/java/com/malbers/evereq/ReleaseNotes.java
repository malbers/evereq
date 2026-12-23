package com.malbers.evereq;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.0.10: release notes inside the app. The notes ship in the APK (no network), newest first, written from the
 * GitHub release text. The update offer (A2) shows the NEXT version's notes, taken from the release text the
 * once-a-day update check already downloads, so it adds no request of its own.
 *
 * Dialog lines use two prefixes: "# " = version header, "• " = bullet; anything else is a plain line.
 */
public final class ReleaseNotes {
    private ReleaseNotes() {}

    /**
     * {version, date, bullet...}, newest first. Add the new release at the top on every version bump. Every bullet
     * opens with an exciting "Headline!" (biggest feature first, fixes after), drawn BOLD on its own line, then ONE
     * short line (Michael 2026-12-15: "a lot of text for a small screen... make this punchy"). Owners are credited as
     * first name + last initial. The GitHub release page carries the long version of each bullet
     * (hifi/files/evereq/release-notes-long-github.md in Michael's repo).
     */
    static final String[][] NOTES = {
        {"1.0.5", "2026-12-23",
            "A tinnitus filter! Experimental: set your pitch, then try a narrow notch or a gentle boost there, with or without an audiogram. Not a treatment. Tap Read on phone for how to use it. Thanks to Nick B. for the idea."},
        {"1.0.4", "2026-12-23",
            "Find your headphones! Type your model, pick a profile from the AutoEq database, and EverEQ adds it as a new config. Over-ear for now. Thanks to Václav H.",
            "Copies are always yours! Import the player's built-in config and you can now delete the copy."},
        {"1.0.3", "2026-12-16",
            "A whole new look! I focused on functionality first, then did this design pass, to more closely match the Eversolo's own look and feel.",
            "Boosts at a glance! A bar behind each band's gain shows how much it lifts, in that ear's colour.",
            "No more pop-ups! You name a new config in EverEQ's own panel, and a green bar tells you when it's on your player.",
            "Pick what you export! The new Export tab lists every config, all ticked, so you can save just the ones you want.",
            "Choose your path! Put on player does it for you, or Guide me walks you through it. One ? explains EQ GAIN and clip-safe.",
            "Lists scroll! Swipe, use the remote or a mouse wheel to see every config, with no more paging.",
            "My other apps! Settings now lists my other free Eversolo apps, each with a code to scan."},
        {"1.0.2", "2026-12-15",
            "Put on player! EverEQ now makes the EQ config on your Eversolo for you. Keep the suggested name or type your own, and it checks every band after.",
            "Import and export EQ! Save each config as its own file and import it on any Eversolo. Have two? Copy straight from the other one on your network.",
            "Home in one tap! The Configs button top left takes you back to your list from any screen, freshly read from the player.",
            "Too quiet? Tap START HERE on the calculated EQ to see how to raise EQ GAIN safely, the same on both rows.",
            "Send feedback! In Settings, scan the code with your phone to open EverEQ's own form. Your model and version are filled in."},
        {"1.0.1", "2026-12-14",
            "EQ from your audiogram! Tap in your hearing test, left and right ear, and EverEQ works out a Parametric EQ for your Eversolo.",
            "Enter it with your phone! Scan the code and the band list opens on your phone, to type in while the Eversolo shows its EQ screen.",
            "Did it land? EverEQ reads your config back and checks every band on both rows, the EQ GAIN and the switches.",
            "All your configs at a glance! See every EQ config on your player, its curve and EQ GAIN, and export them.",
            "Pick up where you left off! Go enter the EQ on the Eversolo and come back: EverEQ reopens on the same step.",
            "Your numbers stay home! Your audiogram never leaves the player. Not a hearing aid or medical advice."},
    };

    /** "1.0.5-beta.4-2" (a private test build) → "1.0.5-beta.4", the public release it belongs to; others unchanged. */
    static String releaseTag(String version) {
        return version.replaceFirst("^(\\d+\\.\\d+\\.\\d+-beta\\.\\d+)-\\d+$", "$1");
    }

    /** The version's page on GitHub, with the long notes ("Read on phone"). */
    static String releaseUrl(String version) {
        return "https://github.com/malbers/evereq/releases/tag/v" + releaseTag(version);
    }

    /** Every bundled release as dialog lines, newest first. */
    public static List<String> all() {
        List<String> out = new ArrayList<>();
        for (String[] n : NOTES) {
            out.add("# " + n[0] + "  ·  " + n[1]);
            for (int i = 2; i < n.length; i++) out.add(n[i].startsWith("## ") ? n[i] : "• " + n[i]);   // 1.0.19: "## " = group title
        }
        return out;
    }

    /**
     * GitHub release text (Markdown) → dialog lines: the bullet points only, with bold, code and link markup
     * removed. Install instructions, signing hashes and "New in" headers are left out. No bullets → the first
     * paragraph. Empty or null → an empty list (the caller then skips the dialog and downloads directly).
     */
    public static List<String> fromMarkdown(String md) {
        List<String> bullets = new ArrayList<>(), para = new ArrayList<>();
        if (md == null) return bullets;
        boolean paraDone = false;
        String[] lines = md.replace("\r", "").split("\n");
        for (int k = 0; k < lines.length; k++) {
            String raw = lines[k], line = raw.trim();
            if (line.startsWith("- ") || line.startsWith("* ")) {
                String t = clean(line.substring(2));
                // 1.0.19: a top-level bullet followed by indented sub-bullets is a group title
                boolean group = raw.equals(line) && k + 1 < lines.length && !lines[k + 1].isEmpty()
                    && Character.isWhitespace(lines[k + 1].charAt(0))
                    && (lines[k + 1].trim().startsWith("- ") || lines[k + 1].trim().startsWith("* "));
                if (!t.isEmpty()) bullets.add((group ? "## " : "• ") + t);
            } else if (line.isEmpty()) {
                if (!para.isEmpty()) paraDone = true;
            } else if (!paraDone && !line.startsWith("#")) {
                String t = clean(line);
                if (!t.isEmpty() && !t.toLowerCase().startsWith("new in")) para.add(t);
            }
        }
        if (!bullets.isEmpty()) return bullets;
        if (para.isEmpty()) return para;
        List<String> one = new ArrayList<>();
        one.add(String.join(" ", para));
        return one;
    }

    /** Strips Markdown emphasis, inline code and links ([text](url) → text). */
    static String clean(String s) {
        s = s.replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1");
        s = s.replace("**", "").replace("__", "").replace("`", "");
        return s.trim();
    }
}
