package com.malbers.evereq;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedbackLinkTest {

    @Test public void ownFormNotEverSignals() {
        assertTrue(FeedbackLink.FORM.contains("1FAIpQLSemg0dfX2BoVpBT1dYWCGqZhf9Grfe-TKG4T0LSL_Q0ETTarA"));
        assertFalse(FeedbackLink.FORM.contains("1FAIpQLSdaQcFaXOcaRyZr520Lxir_NmPKtZG6aojfJ15XBwSbSB9ffQ"));
    }

    @Test public void exactModelMatches() {
        assertEquals("DMP-A8", FeedbackLink.modelChoice("DMP-A8"));
        assertEquals("DMP-T10", FeedbackLink.modelChoice("dmp-t10"));
        assertEquals("DMP-T10", FeedbackLink.modelChoice("T10"));
        assertEquals("Play", FeedbackLink.modelChoice("Play"));
    }

    @Test public void ambiguousA6IsNotGuessed() {
        assertNull(FeedbackLink.modelChoice("DMP-A6"));
        assertNull(FeedbackLink.modelChoice("A6"));
    }

    @Test public void displayModelWinsWhenItMatches() {
        assertEquals("DMP-A6 Master Edition", FeedbackLink.modelChoice("DMP-A6 Master Edition", "DMP-A6"));
        assertEquals("DMP-T8", FeedbackLink.modelChoice(null, " DMP-T8 "));
        assertNull(FeedbackLink.modelChoice(null, "", "  "));
    }

    @Test public void detailsSkipBlankParts() {
        assertEquals("EverEQ 1.0.2 | model DMP-A6 | screen Calculate",
            FeedbackLink.details("1.0.2", "DMP-A6", null, "", "Calculate", null));
    }

    @Test public void detailsDropDuplicateDisplayModelAndAddUpdate() {
        assertEquals("EverEQ 1.0.2 | model DMP-A6 | Android 11 | update 1.0.2 ok",
            FeedbackLink.details("1.0.2", "DMP-A6", "DMP-A6", "11", null, "1.0.2 ok"));
    }

    @Test public void urlPrefillsOnlyWhatIsKnown() {
        String u = FeedbackLink.url(null, "1.6.40", "EverEQ 1.0.2 | model DMP-A6");
        assertTrue(u.startsWith(FeedbackLink.FORM + "?usp=pp_url"));
        assertFalse(u.contains("entry." + FeedbackLink.ENTRY_MODEL + "="));
        assertTrue(u.contains("&entry." + FeedbackLink.ENTRY_FIRMWARE + "=1.6.40"));
        assertTrue(u.contains("&entry." + FeedbackLink.ENTRY_DETAILS + "=EverEQ+1.0.2+%7C+model+DMP-A6"));
    }

    @Test public void modelChoiceWithSpacesIsEncoded() {
        String u = FeedbackLink.url("DMP-A6 (Gen 1)", null, null);
        assertTrue(u.endsWith("&entry." + FeedbackLink.ENTRY_MODEL + "=DMP-A6+%28Gen+1%29"));
    }

    /** Kept short so the QR's blocks stay big enough to scan from the couch (EverSignal's bound). */
    @Test public void fullLinkStaysShort() {
        String d = FeedbackLink.details("1.0.2-beta.1", "DMP-A6", "DMP-A6 Master Gen 2", "11", "Calculate",
            "1.0.2-beta.1 failed");
        String u = FeedbackLink.url("DMP-A6 Master Edition", "v1.6.40", d);
        assertTrue(u.length() + " chars", u.length() <= 367);
    }
}
