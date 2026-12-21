package dev.mback.bar;

import android.content.Context;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;

/**
 * An accessibility overlay sits above System UI. Insets for sources below it are
 * filtered out, so use a separate, non-interactive window below the system bars.
 * Leave this observer attached when the actual gesture target is hidden.
 */
final class NavigationListener {
    private final Context app;
    private final Runnable changed;
    private WindowManager manager;
    private View observer;
    private Boolean visible;

    NavigationListener(Context context, Runnable changed) {
        app = context.getApplicationContext();
        this.changed = changed;
    }

    boolean start() {
        if (Build.VERSION.SDK_INT < 30 || !Settings.canDrawOverlays(app)) {
            stop();
            return false;
        }
        if (observer != null) return true;
        Display display = app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        if (display == null) return false;
        try {
            // An AccessibilityService supplies its own accessibility window token.
            // A normal application overlay needs a context matching its own type.
            Context context = app.createDisplayContext(display)
                    .createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null);
            manager = context.getSystemService(WindowManager.class);
            observer = new View(context);
            observer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            observer.setOnApplyWindowInsetsListener((view, insets) -> {
                if (observer != view) return insets;
                boolean next = insets.isVisible(WindowInsets.Type.navigationBars());
                if (visible == null || visible != next) {
                    visible = next;
                    changed.run();
                }
                return insets;
            });
            LayoutParams p = new LayoutParams(1, 1, LayoutParams.TYPE_APPLICATION_OVERLAY,
                    LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCHABLE,
                    PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.BOTTOM | Gravity.START;
            p.setFitInsetsTypes(0);
            p.alpha = 0;
            p.setTitle("mBack navigation listener");
            manager.addView(observer, p);
            return true;
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException
                | SecurityException | IllegalArgumentException e) {
            stop();
            return false;
        }
    }

    void stop() {
        View old = observer;
        observer = null;
        visible = null;
        if (old != null) {
            old.setOnApplyWindowInsetsListener(null);
            if (old.getParent() != null) manager.removeViewImmediate(old);
        }
        manager = null;
    }
}
