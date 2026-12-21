package dev.mback.bar;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** Apply the task flag and finish the settings task when the user leaves. */
final class RecentTasks {
    private static final long NAVIGATION_GUARD_MS = 700;
    private static long navigationAt = -NAVIGATION_GUARD_MS;
    private RecentTasks() {}

    static void markNavigation() {
        navigationAt = SystemClock.uptimeMillis();
    }

    static void open(Activity activity, Intent intent) {
        markNavigation();
        activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION));
    }

    static void removeOnLeave(Activity activity, Options options) {
        if (options.hideRecents() && !activity.isFinishing() && !activity.isChangingConfigurations()
                && SystemClock.uptimeMillis() - navigationAt >= NAVIGATION_GUARD_MS) {
            activity.finishAndRemoveTask();
        }
    }

    static boolean apply(Context context, boolean hidden) {
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        try {
            for (ActivityManager.AppTask task : manager.getAppTasks()) {
                try {
                    task.setExcludeFromRecents(hidden);
                } catch (IllegalArgumentException ignored) {
                    // A task can go away between enumeration and the binder call.
                }
            }
            return true;
        } catch (SecurityException denied) {
            return false;
        }
    }
}
