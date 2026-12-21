package dev.mback.bar;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;

final class Options {
    static final String PAUSE = "paused";
    static final String HIDE_RECENTS = "hide_recents";
    static final String AUTO_START = "auto_start";
    static final String ACTIVE_BOOT = "active_boot";
    static final String ENTER = "enter";
    static final String HOLD = "hold";
    static final String HAPTIC = "haptic";
    static final String RAISE = "raise";
    private static final String LAST_RAISE = "last_raise";
    static final String SYSTEM_HEIGHT = "system_height";
    static final String DIRECT = "direct_listener";
    static final String WIDTH = "width";
    private static final String ATTACHED_HEIGHT = "attached_height";
    private static final String SEPARATE_HEIGHT = "separate_height";
    static final String FOLLOW_NAV = "follow_nav";
    static final String BLOCKED_PACKAGES = "blocked_packages";

    final SharedPreferences prefs;
    private static String currentBoot;

    Options(Context context) {
        prefs = context.getSharedPreferences("gestures", Context.MODE_PRIVATE);
        // The service and the activities run in one process. Never query the provider
        // from a touch event or a navigation check.
        if (currentBoot == null) currentBoot = readBoot(context);
        if (prefs.contains("height")) {
            // 1.1 used a single value. Keep the user's current mode and start the other on auto.
            prefs.edit().putInt(heightKey(), prefs.getInt("height", 0)).remove("height").apply();
        }
        if (!prefs.contains(SYSTEM_HEIGHT) && prefs.contains(ATTACHED_HEIGHT)) {
            // Keep smaller manual regions. A previously capped value must not silently
            // grow over application buttons on upgrade.
            int previous = prefs.getInt(ATTACHED_HEIGHT, 0);
            prefs.edit().putBoolean(SYSTEM_HEIGHT, previous <= 0
                    || previous >= NavigationSize.maxHeightDp(context)).apply();
        }
    }

    private static String readBoot(Context context) {
        try {
            int count = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
            if (count >= 0) return Integer.toString(count);
        } catch (SecurityException ignored) {
            // A few builds restrict reading system settings.
        }
        // Fail closed for users who opted out of auto-start. On these builds
        // a manual start lasts for the process instead of the entire boot.
        return UUID.randomUUID().toString();
    }

    boolean hideRecents() { return prefs.getBoolean(HIDE_RECENTS, false); }
    boolean autoStart() { return prefs.getBoolean(AUTO_START, true); }
    StartState startState() {
        return StartState.resolve(prefs.getBoolean(PAUSE, false), autoStart(),
                prefs.getString(ACTIVE_BOOT, null), currentBoot);
    }
    boolean paused() { return startState() != StartState.ACTIVE; }

    void setAutoStart(boolean enabled) {
        var edit = prefs.edit().putBoolean(AUTO_START, enabled);
        // Opting out should take effect on the next boot, not stop a live gesture.
        if (!enabled && !paused()) edit.putString(ACTIVE_BOOT, currentBoot);
        if (enabled) edit.remove(ACTIVE_BOOT);
        edit.apply();
    }

    void setPaused(boolean paused) {
        var edit = prefs.edit().putBoolean(PAUSE, paused);
        if (!paused && !autoStart()) edit.putString(ACTIVE_BOOT, currentBoot);
        edit.apply();
    }

    boolean enter() { return Build.VERSION.SDK_INT >= 33 && prefs.getBoolean(ENTER, false); }
    boolean haptic() { return prefs.getBoolean(HAPTIC, true); }
    int holdMs() { return prefs.getInt(HOLD, 550); }
    int widthDp() { return prefs.getInt(WIDTH, 108); }
    String heightKey() { return raiseDp() < 0 ? ATTACHED_HEIGHT : SEPARATE_HEIGHT; }
    boolean systemHeight() { return prefs.getBoolean(SYSTEM_HEIGHT, true); }
    int freeHeightDp() {
        int saved = prefs.getInt(ATTACHED_HEIGHT, 0);
        return saved <= 0 ? 32 : Math.min(80, saved);
    }
    int heightDp() {
        if (raiseDp() < 0) return systemHeight() ? 0 : freeHeightDp();
        return Math.min(80, Math.max(0, prefs.getInt(SEPARATE_HEIGHT, 0)));
    }
    boolean direct() { return prefs.getBoolean(DIRECT, true); }
    boolean followNav() { return prefs.getBoolean(FOLLOW_NAV, true); }
    Set<String> blockedPackages() {
        return prefs.getStringSet(BLOCKED_PACKAGES, Collections.emptySet());
    }

    // -1 follows the system handle. Non-negative values are above the navigation area.
    int raiseDp() { return prefs.getInt(RAISE, Build.VERSION.SDK_INT >= 30 ? -1 : 0); }

    void setSeparate(boolean separate) {
        int current = raiseDp();
        if (separate == (current >= 0)) return;
        var edit = prefs.edit();
        if (separate) edit.putInt(RAISE, Math.max(0, prefs.getInt(LAST_RAISE, 0)));
        else edit.putInt(LAST_RAISE, current).putInt(RAISE, -1);
        edit.apply();
    }
}
