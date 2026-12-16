package com.malbers.evereq;

import static org.junit.Assert.*;

import org.junit.Test;

public class OtherAppsTest {
    @Test public void orderIsTheStandingOneWithoutEverEq() {
        assertEquals(3, OtherApps.APPS.length);
        assertEquals("EverSignal", OtherApps.APPS[0].name);
        assertEquals("AddMyCoverArt", OtherApps.APPS[1].name);
        assertEquals("FixMyRips", OtherApps.APPS[2].name);
        for (OtherApps.App a : OtherApps.APPS) assertNotEquals("EverEQ", a.name);
    }

    /** Michael 12/15: app links go to the top of the README, never the bare repo or the download page. */
    @Test public void everyLinkIsAReadme() {
        for (OtherApps.App a : OtherApps.APPS) {
            assertTrue(a.url, a.url.startsWith("https://github.com/malbers/") && a.url.endsWith("#readme"));
            assertFalse(a.url, a.url.contains("/releases"));
        }
    }

    @Test public void oneAppIsAlwaysPicked() {
        assertEquals(OtherApps.APPS[0].url, OtherApps.qrUrl(-1));
        assertEquals(OtherApps.APPS[0].url, OtherApps.qrUrl(99));
        assertEquals(OtherApps.APPS[2].url, OtherApps.qrUrl(2));
        assertEquals("Scan to open FixMyRips on your phone, with install steps.", OtherApps.qrCaption(2));
    }
}
