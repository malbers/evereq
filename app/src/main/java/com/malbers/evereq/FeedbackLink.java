package com.malbers.evereq;

import java.net.URLEncoder;

/**
 * Builds the pre-filled link to the EverEQ feedback form, shown as a QR code from Settings > Send feedback.
 * Nothing is sent from the player: the viewer's phone opens the form, and only if they scan it.
 * No identifying values go in the link (no MAC, IP, device ID or name), and never the audiogram.
 *
 * EverEQ has its own form, apart from EverSignal's, so its feedback stays separate. Entry ids are the form's
 * question ids as decimal numbers (read off the live form 2026-12-15 with gform_responses.py --entry-ids; spec in
 * hifi/files/evereq-feedback-form-spec.json in Michael's repo). If a question is replaced, its id changes and that
 * field simply stops pre-filling; the form still opens.
 */
final class FeedbackLink {
    static final String FORM =
        "https://docs.google.com/forms/d/e/1FAIpQLSemg0dfX2BoVpBT1dYWCGqZhf9Grfe-TKG4T0LSL_Q0ETTarA/viewform";
    static final String ENTRY_MODEL = "1617158750";
    static final String ENTRY_FIRMWARE = "1597398846";
    static final String ENTRY_DETAILS = "1964723481";

    /** The form's model choices. Pre-filled only on an exact match, never guessed. */
    static final String[] MODELS = {
        "DMP-A6 (Gen 1)", "DMP-A6 Gen 2", "DMP-A6 Master Edition", "DMP-A8", "DMP-A10", "DMP-T8", "DMP-T10", "Play"
    };

    private FeedbackLink() {}

    /**
     * The form's model choice for what the player reports, or null when there is no exact match.
     * "DMP-A6" alone matches nothing on purpose: it can't tell Gen 1, Gen 2 and Master Edition apart.
     */
    static String modelChoice(String... reported) {
        for (String r : reported) {
            if (r == null) continue;
            String t = r.trim();
            if (t.isEmpty()) continue;
            for (String opt : MODELS) {
                if (opt.equalsIgnoreCase(t) || opt.equalsIgnoreCase("DMP-" + t)) return opt;
            }
        }
        return null;
    }

    /**
     * One line for the "Device details" question, compact because the whole link is the QR code.
     * Firmware has its own form field, so it's left out here. Blank parts are left out.
     */
    static String details(String appVersion, String model, String disModel, String android, String screen,
                          String lastUpdate) {
        StringBuilder b = new StringBuilder("EverEQ ").append(appVersion);
        part(b, "model", model);
        if (disModel != null && !disModel.trim().equalsIgnoreCase(model == null ? "" : model.trim())) part(b, "display", disModel);
        part(b, "Android", android);
        part(b, "screen", screen);
        part(b, "update", lastUpdate);
        return b.toString();
    }

    private static void part(StringBuilder b, String k, String v) {
        if (v != null && !v.trim().isEmpty()) b.append(" | ").append(k).append(' ').append(v.trim());
    }

    static String url(String modelChoice, String firmware, String details) {
        StringBuilder u = new StringBuilder(FORM).append("?usp=pp_url");
        add(u, ENTRY_MODEL, modelChoice);
        add(u, ENTRY_FIRMWARE, firmware);
        add(u, ENTRY_DETAILS, details);
        return u.toString();
    }

    private static void add(StringBuilder u, String entry, String v) {
        if (v == null || v.trim().isEmpty()) return;
        u.append("&entry.").append(entry).append('=').append(enc(v.trim()));
    }

    private static String enc(String v) {
        // Forms reads %20 and + alike; + keeps the QR code small. (The Charset overload is API 33+.)
        try {
            return URLEncoder.encode(v, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }
}
