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
     * opens with an exciting "Headline!" (biggest feature first, fixes after); owners are credited as first name +
     * last initial. The GitHub release page carries the same bullet text.
     */
    static final String[][] NOTES = {
        {"1.0.2", "2026-12-15",
            "Put on player! EverEQ can now make the EQ config on your Eversolo for you: pick Put on player, keep the suggested name (Audiogram 50%) or type your own, and it creates a new config with every band, Independent EQ and EQ GAIN set, then checks it. It only ever adds a new config; it never changes or deletes yours. Then pick it under Configure output EQ.",
            "Copy an EQ between players! Two Eversolos at home? Import / export finds the other one on your network, lists its EQ configs, and copies the one you pick to this player as a new config, then checks every band. Or import an EverEQ export file from Download.",
            "Home in one tap! The Configs button top left takes you back to your list from any screen, and the list reads the player again every time, with a new config already selected.",
            "Too quiet? Now it tells you what to do! Tap START HERE (or Clip-safe) on the calculated EQ for what EQ GAIN does and how to raise it: the same on both rows, 1 dB at a time, with a HOT check after each step.",
            "Send feedback from Settings! Scan a code with your phone to open EverEQ's own feedback form, with your model and version filled in. Nothing is sent from the player, and your audiogram never goes in it."},
        {"1.0.1", "2026-12-14",
            "EQ from your audiogram! Type your hearing test into EverEQ on the player's screen, left and right ear, all nine points from 250 Hz to 8 kHz (1.5, 3 and 6 kHz included). It works out a Parametric EQ for your Eversolo on its own band frequencies, so you only type gain and Q, with the bands solved together to fit every point: gentle (50%) or full (100%), a little bass lift, and a safe starting EQ GAIN.",
            "Enter it with your phone beside you! EverEQ lists the steps for the Eversolo EQ screen, and a QR code opens the band list on your phone, so you can type them in while the Eversolo shows its own screen. The list comes straight from the player over your home network, only while the steps are up. Nothing goes to the internet.",
            "Did it land? EverEQ reads your config back and checks every band on both rows, the EQ GAIN and the switches, and says in plain words what differs.",
            "Every EQ config at a glance! See the configs on your player, their curves and EQ GAIN, and export them all to a file in Download › EverEQ.",
            "Pick up where you left off! Go enter the EQ on the Eversolo and come back: EverEQ reopens on the same step.",
            "Read-only, always! EverEQ never changes anything on your player: you enter the EQ yourself. Your hearing numbers stay on the player. Not a hearing aid or medical advice."},
    };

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
