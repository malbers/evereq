package com.malbers.evereq;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** Hard rule: read-only on the player. No write route can be sent, ever, in v1. */
public class EqApiTest {
    @Test public void readRoutesAllowed() {
        assertTrue(EqApi.readOnly("getDSPConfigList"));
        assertTrue(EqApi.readOnly("getDSPConfig"));
        assertTrue(EqApi.readOnly(EqApi.CONFIG_LIST));
    }

    @Test public void writeAndTrickRoutesRefused() {
        for (String bad : new String[]{"saveDSPConfig", "addDSPConfig", "deleteDSPConfig", "resetDSP", "setDSPSource",
                "importDSPFir", "renameDSPConfig", "get/../resetDSP", "getDSP?x=1", "get DSP", "get", "", null,
                "GetDSPConfigList", "getDSPConfig/../../saveDSPConfig"}) {
            assertFalse(String.valueOf(bad), EqApi.readOnly(bad));
        }
    }

    @Test public void refusedBeforeAnyConnection() throws Exception {
        // host that would never answer: if the guard didn't stop it first, this would hang or fail differently
        try {
            new EqApi("0.0.0.0").get("saveDSPConfig");
            fail("a write route was sent");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().startsWith("Refused"));
        }
    }
}
