package com.malbers.evereq;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;

public class ReleaseNotesTest {
    @Test public void bundledNotesStartAtNewestAndReachBack() {
        List<String> all = ReleaseNotes.all();
        assertTrue(all.get(0).startsWith("# 1.0.5 "));
        assertTrue(all.stream().allMatch(l -> l.startsWith("# ") || l.startsWith("## ") || l.startsWith("• ")));
    }

    /** "Read on phone" opens the version's public page, also from a private test build. */
    @Test public void readOnPhoneOpensThePublicRelease() {
        assertEquals("1.0.5", ReleaseNotes.releaseTag("1.0.5"));
        assertEquals("1.0.5-beta.4", ReleaseNotes.releaseTag("1.0.5-beta.4"));
        assertEquals("https://github.com/malbers/evereq/releases/tag/v1.0.5-beta.4", ReleaseNotes.releaseUrl("1.0.5-beta.4-2"));
    }

    @Test public void markdownGroupBecomesTitleAndSubBulletsStay() {
        String md = "**1.0.19** (9 December 2026)\n- **Big release!** Thanks.\n- **Dynamic range**\n"
            + "  - **DSD!** Measured.\n  - ALAC too.\n- **Lyrics**\n  - **Big lyrics!** Couch.\n";
        assertEquals(List.of("• Big release! Thanks.", "## Dynamic range", "• DSD! Measured.", "• ALAC too.",
            "## Lyrics", "• Big lyrics! Couch."), ReleaseNotes.fromMarkdown(md));
    }

    @Test public void bundledVersionsAreNewestFirst() {
        for (int i = 1; i < ReleaseNotes.NOTES.length; i++)
            assertTrue(UpdateCheck.isNewer(ReleaseNotes.NOTES[i - 1][0], ReleaseNotes.NOTES[i][0]));
    }

    @Test public void bundledNotesCoverThisBuild() {
        // the top entry must be this build's version (or the release it is a test build for)
        String top = ReleaseNotes.NOTES[0][0];
        assertFalse(UpdateCheck.isNewer(BuildConfig.VERSION_NAME.split("-")[0], top + ".99"));
    }

    @Test public void markdownKeepsBulletsOnly() {
        String md = "**New in 1.0.7**\r\n\r\n- **Fixed:** album covers now show. Thanks to [Jaro](https://x).\r\n"
            + "- Uses `getImage`.\r\n\r\n**Install or update:** on 1.0.1 or later, the Update pill offers it.\r\n"
            + "Signing certificate SHA-256: `351e`";
        assertEquals(List.of("• Fixed: album covers now show. Thanks to Jaro.", "• Uses getImage."), ReleaseNotes.fromMarkdown(md));
    }

    @Test public void markdownWithoutBulletsGivesFirstParagraph() {
        String md = "# EverEQ 2.0\n\nA whole new\nlook.\n\nInstall guide: [here](https://x)";
        assertEquals(List.of("A whole new look."), ReleaseNotes.fromMarkdown(md));
    }

    @Test public void emptyMarkdownGivesNothing() {
        assertTrue(ReleaseNotes.fromMarkdown(null).isEmpty());
        assertTrue(ReleaseNotes.fromMarkdown("").isEmpty());
        assertTrue(ReleaseNotes.fromMarkdown("**New in 1.0.9**\n").isEmpty());
    }

    /** Every bullet opens with a short "Headline!" (or a question), as on the GitHub release page. */
    @Test public void everyBulletOpensWithAHeadline() {
        for (String[] n : ReleaseNotes.NOTES)
            for (int i = 2; i < n.length; i++)
                assertTrue(n[i], n[i].matches("^[^.!?]{1,60}[!?] .*"));
    }

    /** Never a real person's full name, never hearing values: plain words only. */
    @Test public void notesCarryNoNumbersFromAnAudiogram() {
        for (String[] n : ReleaseNotes.NOTES)
            for (int i = 2; i < n.length; i++)
                assertFalse(n[i], n[i].matches(".*\\d+ dB HL.*"));
    }
}
