package dev.mback.bar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class StartStateTest {
    @Test public void enabledRestoresWithoutOpeningSettings() {
        assertEquals(StartState.ACTIVE, StartState.resolve(false, true, null, "3"));
        assertEquals(StartState.ACTIVE, StartState.resolve(false, true, "2", "3"));
    }

    @Test public void manualPauseWinsOverEveryStartupPath() {
        assertEquals(StartState.PAUSED, StartState.resolve(true, true, null, "3"));
        assertEquals(StartState.PAUSED, StartState.resolve(true, false, "3", "3"));
        assertEquals(StartState.PAUSED, StartState.resolve(true, false, "2", "3"));
    }

    @Test public void optOutPersistsAcrossRebootsButDoesNotStopTheCurrentSession() {
        assertEquals(StartState.ACTIVE, StartState.resolve(false, false, "2", "2"));
        assertEquals(StartState.WAITING, StartState.resolve(false, false, "2", "3"));
        assertEquals(StartState.ACTIVE, StartState.resolve(false, false, "3", "3"));
        assertEquals(StartState.WAITING, StartState.resolve(false, false, "3", "4"));
    }

    @Test public void missingBootNumberDoesNotAccidentallyAuthorizeAStart() {
        assertEquals(StartState.WAITING, StartState.resolve(false, false, null, null));
        assertEquals(StartState.WAITING, StartState.resolve(false, false, null, "3"));
        assertEquals(StartState.WAITING, StartState.resolve(false, false, "old", "new"));
    }
}
