package dev.mback.bar;

import org.junit.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.Assert.*;

public final class BarPolicyTest {
    private final BarPolicy policy = new BarPolicy();
    private final Set<String> excluded = Collections.singleton("game.app");
    private static final String OWN = "dev.mback.bar";

    @Test public void waitForFirstAppOnlyWhenListIsNonempty() {
        assertFalse(policy.blocked(Collections.emptySet()));
        assertTrue(policy.blocked(excluded));
        policy.onWindow("normal.app", "Main");
        assertFalse(policy.blocked(excluded));
        policy.reset();
        assertTrue(policy.blocked(excluded));
    }

    @Test public void overlaysAndKeyboardCannotUnblockGame() {
        assertTrue(policy.onWindow("game.app", "Main"));
        assertFalse(policy.onWindow("game.app", "Dialog"));
        assertFalse(policy.onWindow("com.android.systemui", "StatusBar"));
        assertFalse(policy.onWindow(OWN, "android.view.View"));
        assertFalse(policy.onWindow("keyboard", "android.inputmethodservice.SoftInputWindow"));
        assertFalse(policy.onWindow(null, "Unknown"));
        assertTrue(policy.blocked(excluded));
        assertTrue(policy.onWindow(OWN, "MainActivity"));
        assertFalse(policy.blocked(excluded));
    }

    @Test public void matchesPackagesExactlyAndHonorsListRemoval() {
        policy.onWindow("game.app.test", "Game");
        assertFalse(policy.blocked(excluded));
        policy.onWindow("game.app", "Game");
        assertTrue(policy.blocked(excluded));
        assertFalse(policy.blocked(Collections.emptySet()));
    }

    @Test public void firstDesktopAfterRebootCanInitializeWithBlacklist() {
        assertTrue(policy.blocked(excluded));
        assertTrue(policy.confirmLauncher(10));
        assertTrue(policy.onWindow("launcher", "Home"));
        assertFalse(policy.blocked(excluded));
        assertTrue(policy.blocked(Collections.singleton("launcher")));
    }

    @Test public void quickstepPreloadDoesNotUnblockRepeatedGameTouches() {
        policy.onWindow("game.app", "Game");
        assertFalse(policy.confirmLauncher(100));
        assertFalse(policy.confirmLauncher(185));
        assertFalse(policy.confirmLauncher(1900));
        assertTrue(policy.blocked(excluded));
        assertFalse(policy.onNavigation("recentapps", "launcher", 2200));
        assertTrue(policy.confirmLauncher(2630));
        assertTrue(policy.onWindow("launcher", "Home"));
        assertFalse(policy.blocked(excluded));
    }

    @Test public void homeKeyCanArriveAfterLauncherButNotUseStalePreload() {
        policy.onWindow("game.app", "Game");
        assertFalse(policy.confirmLauncher(200));
        assertFalse(policy.onNavigation("homekey", "launcher", 3000));
        assertFalse(policy.confirmLauncher(5100));
        assertTrue(policy.onNavigation("homekey", "launcher", 5500));
        assertFalse(policy.blocked(excluded));
    }

    @Test public void protectsThreeButtonAndMissingNavigationInsets() {
        assertFalse(BarPolicy.useSeparateBar(-1, 24, 0, 36));
        assertTrue(BarPolicy.useSeparateBar(-1, 24, 24, 36));
        assertTrue(BarPolicy.useSeparateBar(-1, 48, 0, 36));
        assertTrue(BarPolicy.useSeparateBar(-1, 0, 0, 36));
        assertTrue(BarPolicy.useSeparateBar(0, 24, 0, 36));
    }

    @Test public void automaticHeightMatchesNavigationBarExactly() {
        assertEquals(63, BarPolicy.touchHeight(0, false, 63, 63));
        assertEquals(42, BarPolicy.touchHeight(0, false, 42, 63));
        assertEquals(63, BarPolicy.touchHeight(0, true, 126, 63));
    }

    @Test public void freeHeightCanExtendAboveTheBarButNeverBelowTheScreen() {
        assertEquals(39, BarPolicy.touchHeight(39, false, 63, 63));
        assertEquals(102, BarPolicy.touchHeight(102, false, 63, 63));
        assertEquals(102, BarPolicy.touchHeight(102, true, 63, 63));
        assertEquals(0, BarPolicy.bottomOffset(false, 63, 0, 102, 0, 2200));
        assertEquals(12, BarPolicy.bottomOffset(false, 63, 0, 39, 0, 2200));
        for (int bar = 1; bar <= 200; bar++) {
            for (int value = 1; value <= 320; value++) {
                int height = BarPolicy.touchHeight(value, false, bar, 63);
                assertEquals(value, height);
                int bottom = BarPolicy.bottomOffset(false, bar, 0, height, 0, 2200);
                assertTrue(bottom >= 0 && bottom + height <= Math.max(bar, height));
            }
        }
    }

    @Test public void independentOffsetAcceptsAnyPositionWithinUsableBounds() {
        for (int offset = 0; offset <= 2100; offset++) {
            assertEquals(63 + offset, BarPolicy.bottomOffset(true, 63, 0, 63, offset, 2226));
        }
        assertEquals(126, BarPolicy.bottomOffset(true, 63, 126, 60, -1, 2000));
        assertEquals(580, BarPolicy.bottomOffset(true, 63, 0, 120, 2200, 700));
        assertEquals(60, BarPolicy.bottomOffset(true, 0, 0, 120, 60, 700));
    }

    @Test public void stableNavigationSlowsUntilAnActualChange() {
        CheckSchedule schedule = new CheckSchedule();
        assertEquals(200, schedule.nextNavDelay());
        assertEquals(400, schedule.nextNavDelay());
        for (int n = 0; n < 200; n++) assertEquals(750, schedule.nextNavDelay());
        schedule.reset();
        assertEquals(200, schedule.nextNavDelay());
    }

    @Test public void unlockFallbackSlowsWhileWaitingForUserPresent() {
        CheckSchedule schedule = new CheckSchedule();
        assertEquals(500, schedule.nextLockedDelay());
        assertEquals(1000, schedule.nextLockedDelay());
        assertEquals(2000, schedule.nextLockedDelay());
        for (int n = 0; n < 50; n++) assertEquals(4000, schedule.nextLockedDelay());
        schedule.reset();
        assertEquals(500, schedule.nextLockedDelay());
    }
}
