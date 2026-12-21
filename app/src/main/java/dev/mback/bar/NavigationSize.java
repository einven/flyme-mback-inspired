package dev.mback.bar;

import android.content.Context;
import android.os.Build;
import android.view.WindowInsets;
import android.view.WindowManager;

final class NavigationSize {
    private NavigationSize() {}

    static int bottomPx(WindowInsets insets) {
        if (Build.VERSION.SDK_INT < 30 || insets == null) return 0;
        int type = WindowInsets.Type.navigationBars();
        int current = insets.getInsets(type).bottom;
        // When following is disabled the bar may be hidden. Use its normal footprint.
        return current > 0 ? current : insets.getInsetsIgnoringVisibility(type).bottom;
    }

    static int maxHeightDp(Context context) {
        if (Build.VERSION.SDK_INT < 30) return 24;
        WindowManager manager = context.getSystemService(WindowManager.class);
        int px = bottomPx(manager.getCurrentWindowMetrics().getWindowInsets());
        if (px == 0) return 24; // No bottom inset: the service uses a separate handle.
        float density = context.getResources().getDisplayMetrics().density;
        // Largest integer dp value that still rounds to a size inside the bar.
        int value = Math.round(px / density);
        if (Math.round(value * density) > px) value--;
        return Math.max(1, value);
    }

    static int usableHeightPx(Context context) {
        if (Build.VERSION.SDK_INT < 30) return context.getResources().getDisplayMetrics().heightPixels;
        var screen = context.getSystemService(WindowManager.class).getMaximumWindowMetrics();
        int top = screen.getWindowInsets().getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;
        return Math.max(0, screen.getBounds().height() - top);
    }

    static int maxRaiseDp(Context context, int heightDp) {
        float scale = context.getResources().getDisplayMetrics().density;
        int bottom = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            var insets = context.getSystemService(WindowManager.class).getMaximumWindowMetrics()
                    .getWindowInsets();
            bottom = Math.max(bottomPx(insets),
                    insets.getInsetsIgnoringVisibility(WindowInsets.Type.tappableElement()).bottom);
        }
        int height = Math.round((heightDp > 0 ? heightDp : 24) * scale);
        int available = Math.max(0, usableHeightPx(context) - bottom - height);
        return (int) Math.floor((available + 0.499f) / scale);
    }
}
