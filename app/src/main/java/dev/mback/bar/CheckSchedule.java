package dev.mback.bar;

/** Delays in uptime milliseconds. No alarms or wake locks. */
final class CheckSchedule {
    private int navDelay;
    private int lockedDelay;

    CheckSchedule() { reset(); }

    void reset() {
        navDelay = 200;
        lockedDelay = 500;
    }

    int nextNavDelay() {
        int delay = navDelay;
        navDelay = Math.min(750, delay * 2);
        return delay;
    }

    int nextLockedDelay() {
        int delay = lockedDelay;
        lockedDelay = Math.min(4000, delay * 2);
        return delay;
    }
}
