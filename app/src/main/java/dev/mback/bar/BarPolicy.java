package dev.mback.bar;

import java.util.Set;

/** Only the last foreground package is needed, and only while exclusions are active. */
final class BarPolicy {
    private String foreground;
    private long launcherRequest = -1;
    private long launcherEvent = -1;

    void reset() {
        foreground = null;
        launcherRequest = launcherEvent = -1;
    }

    // Quickstep preloads the launcher on a single bottom-edge touch. That event
    // alone does not mean a game lost focus. Only leave an excluded app for
    // the launcher when System UI also reports a Home or Recents transition.
    boolean onNavigation(String reason, String launcher, long now) {
        if (launcher == null || launcher.equals(foreground)) return false;
        if ("homekey".equals(reason) && recent(launcherEvent, now)) {
            return activate(launcher);
        }
        if ("homekey".equals(reason) || "recentapps".equals(reason)) launcherRequest = now;
        return false;
    }

    boolean confirmLauncher(long now) {
        launcherEvent = now;
        // After a reboot the first real application window may be the home screen.
        // A known excluded app still requires a confirmed navigation transition.
        return foreground == null || recent(launcherRequest, now);
    }

    private static boolean recent(long when, long now) {
        return when >= 0 && now >= when && now - when < 1800;
    }

    boolean onWindow(String pkg, String windowClass) {
        // Android reports separate windows for our handle, keyboards and the lock screen.
        // None of these means the application underneath has changed.
        if (pkg == null || pkg.isEmpty() || pkg.equals("com.android.systemui")
                || pkg.equals("android") || pkg.equals(foreground)
                || "android.inputmethodservice.SoftInputWindow".equals(windowClass)
                || "android.widget.Toast".equals(windowClass)
                || "android.view.View".equals(windowClass)) {
            return false;
        }
        return activate(pkg);
    }

    private boolean activate(String pkg) {
        launcherRequest = launcherEvent = -1;
        foreground = pkg;
        return true;
    }

    boolean blocked(Set<String> excluded) {
        return !excluded.isEmpty() && (foreground == null || excluded.contains(foreground));
    }

    static boolean useSeparateBar(int offset, int nav, int buttons, int maxHandleHeight) {
        return offset >= 0 || buttons > 0 || nav > maxHandleHeight || nav == 0;
    }

    static int touchHeight(int custom, boolean separate, int nav, int defaultHeight) {
        return custom > 0 ? custom : separate ? defaultHeight : nav;
    }

    static int bottomOffset(boolean separate, int nav, int buttons, int height, int raise,
                            int usableHeight) {
        if (!separate) return Math.max(0, (nav - height) / 2);
        int baseline = Math.max(nav, buttons);
        int maxRaise = Math.max(0, usableHeight - baseline - height);
        return baseline + Math.min(maxRaise, Math.max(0, raise));
    }
}
