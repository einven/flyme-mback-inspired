package dev.mback.bar;

import android.app.ActivityManager;
import android.content.Context;

/** Change only our task cards. Do not finish activities or stop the service. */
final class RecentTasks {
    private RecentTasks() {}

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
