package dev.mback.bar;

/** A manual pause survives a reboot, a manual start with auto-start off does not. */
enum StartState {
    ACTIVE, PAUSED, WAITING;

    static StartState resolve(boolean paused, boolean autoStart, String activeBoot, String boot) {
        if (paused) return PAUSED;
        if (autoStart || (boot != null && boot.equals(activeBoot))) return ACTIVE;
        return WAITING;
    }
}
