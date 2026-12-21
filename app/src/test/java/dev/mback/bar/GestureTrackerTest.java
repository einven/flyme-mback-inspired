package dev.mback.bar;

import static dev.mback.bar.GestureTracker.Action.HOLD;
import static dev.mback.bar.GestureTracker.Action.NONE;
import static dev.mback.bar.GestureTracker.Action.TAP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GestureTrackerTest {
    private final GestureTracker tracker = new GestureTracker(5);

    @Test
    public void tapWithinSlopOnlyFiresOnce() {
        int press = tracker.down(10, 25, 100, 100, 500);
        tracker.move(13, 29);
        assertTrue(tracker.isTracking());
        assertEquals(TAP, tracker.up(13, 29, 599));
        assertFalse(tracker.isTracking());
        assertEquals(NONE, tracker.up(13, 29, 599));
        assertEquals(NONE, tracker.timeout(press, 600));
    }

    @Test
    public void holdFiresWhilePressedAndConsumesRelease() {
        int press = tracker.down(10, 25, 100, 100, 500);
        assertEquals(NONE, tracker.timeout(press, 599));
        assertEquals(HOLD, tracker.timeout(press, 600));
        assertFalse(tracker.isTracking());
        assertEquals(NONE, tracker.timeout(press, 650));
        assertEquals(NONE, tracker.up(10, 25, 700));
    }

    @Test
    public void releaseAtOrPastThresholdNeverLocksAfterFingerLifts() {
        int first = tracker.down(10, 25, 100, 100, 500);
        assertEquals(NONE, tracker.up(10, 25, 600));
        assertEquals(NONE, tracker.timeout(first, 650));
        int second = tracker.down(10, 25, 800, 800, 700);
        assertEquals(NONE, tracker.up(10, 25, 1650));
        assertEquals(NONE, tracker.timeout(second, 1700));
    }

    @Test
    public void backloggedShortTapRemainsATapEvenWhenDownArrivesAfterDeadline() {
        int press = tracker.down(10, 25, 100, 900, 350);
        assertEquals(NONE, tracker.timeout(press, 900));
        assertEquals(TAP, tracker.up(10, 25, 142));
        assertEquals(NONE, tracker.timeout(press, 1250));
    }

    @Test
    public void holdRequiresFullIntervalAfterReceipt() {
        int press = tracker.down(10, 25, 100, 900, 550);
        assertEquals(NONE, tracker.timeout(press, 1449));
        assertEquals(HOLD, tracker.timeout(press, 1450));
    }

    @Test
    public void rapidTapsNeverShareElapsedTime() {
        for (int i = 0; i < 100; i++) {
            long start = 100 + i * 65L;
            int press = tracker.down(10, 25, start, start + 15, 350);
            assertEquals(NONE, tracker.timeout(press, start + 42));
            assertEquals(TAP, tracker.up(10, 25, start + 42));
        }
    }

    @Test
    public void expiredCallbackCannotConsumeAnotherPressEvenPastItsThreshold() {
        int first = tracker.down(10, 25, 100, 101, 350);
        assertEquals(TAP, tracker.up(10, 25, 122));
        int second = tracker.down(10, 25, 160, 161, 350);
        assertEquals(NONE, tracker.timeout(first, 550));
        assertEquals(HOLD, tracker.timeout(second, 550));
    }

    @Test
    public void crossingSlopCancelsEvenIfFingerReturns() {
        int press = tracker.down(10, 25, 100, 100, 500);
        tracker.move(12, 23);
        tracker.move(14, 21);
        tracker.move(10, 25);
        assertFalse(tracker.isTracking());
        assertEquals(NONE, tracker.timeout(press, 600));
        assertEquals(NONE, tracker.up(10, 25, 700));
    }

    @Test
    public void releaseOutsideSlopSuppressesTapAndHoldEvenWithoutMove() {
        tracker.down(10, 25, 100, 100, 500);
        assertEquals(NONE, tracker.up(10, 19, 120));
        int press = tracker.down(10, 25, 200, 200, 500);
        assertEquals(NONE, tracker.up(16, 25, 900));
        assertEquals(NONE, tracker.timeout(press, 910));
    }

    @Test
    public void cancellationSuppressesTimerAndReleaseUntilNewDown() {
        int press = tracker.down(10, 25, 100, 100, 500);
        tracker.cancel();
        tracker.cancel();
        assertFalse(tracker.isTracking());
        assertEquals(NONE, tracker.timeout(press, 600));
        assertEquals(NONE, tracker.up(10, 25, 650));
        tracker.down(100, 150, 700, 700, 500);
        assertEquals(TAP, tracker.up(100, 150, 730));
    }

    @Test
    public void newDownReplacesIncompleteGestureAndIgnoresStaleEvents() {
        int first = tracker.down(10, 25, 100, 100, 500);
        int second = tracker.down(20, 40, 300, 300, 800);
        assertEquals(NONE, tracker.up(10, 25, 200));
        assertEquals(NONE, tracker.timeout(first, 600));
        assertEquals(HOLD, tracker.timeout(second, 1100));
    }
}
