package dev.mback.bar;

/** One pointer at a time. All times are in uptime milliseconds. */
final class GestureTracker {
    enum Action { NONE, TAP, HOLD }

    private final float slopSquared;
    private float startX;
    private float startY;
    private long downEventMs;
    private long receivedMs;
    private int pressId;
    private int holdMs;
    private boolean tracking;

    GestureTracker(int touchSlop) {
        slopSquared = (float) touchSlop * touchSlop;
    }

    int down(float x, float y, long eventMs, long receivedMs, int holdMs) {
        startX = x;
        startY = y;
        downEventMs = eventMs;
        this.receivedMs = receivedMs;
        this.holdMs = holdMs;
        tracking = true;
        return ++pressId;
    }

    void move(float x, float y) {
        float dx = x - startX;
        float dy = y - startY;
        if (dx * dx + dy * dy > slopSquared) {
            cancel();
        }
    }

    /** Cancel on a second pointer as well as on system cancellation. */
    void cancel() {
        tracking = false;
    }

    boolean isTracking() {
        return tracking;
    }

    Action timeout(int id, long nowMs) {
        // A queued DOWN may already be older than the threshold when it reaches us.
        if (!tracking || id != pressId || nowMs - receivedMs < holdMs) {
            return Action.NONE;
        }
        tracking = false;
        return Action.HOLD;
    }

    Action up(float x, float y, long eventMs) {
        if (!tracking || eventMs < downEventMs) {
            return Action.NONE;
        }
        // A fast swipe may end without an intermediate move event.
        move(x, y);
        if (!tracking) {
            return Action.NONE;
        }
        tracking = false;
        // Only the live timer can lock. A late release never synthesizes a hold.
        return eventMs - downEventMs < holdMs ? Action.TAP : Action.NONE;
    }
}
