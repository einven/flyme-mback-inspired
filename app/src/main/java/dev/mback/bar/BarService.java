package dev.mback.bar;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.InputMethod;
import android.app.KeyguardManager;
import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public final class BarService extends AccessibilityService {
    private static final String FOREGROUND_CHANNEL = "gesture_background";
    private static final int FOREGROUND_NOTIFICATION = 602;
    private static boolean foregroundRunning;
    enum State { OFF, PAUSED, ATTACHED, RAISED, HIDDEN, ERROR }
    static State state = State.OFF;
    static final Set<Runnable> observers = new HashSet<>();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable reconcile = this::refresh;
    private final Runnable navCheck = this::checkNavigation;
    private final CheckSchedule schedule = new CheckSchedule();
    private int lastBarHeight;
    private int lastButtons;
    private final BarPolicy policy = new BarPolicy();
    private WindowManager windows;
    private PowerManager power;
    private KeyguardManager keyguard;
    private DisplayManager displays;
    private int displayState;
    private Options options;
    private HandleView handle;
    private boolean connected;
    private View legacyObserver;
    private NavigationListener listener;
    private AppOpsManager appOps;
    static boolean listenerFailed;
    private final AppOpsManager.OnOpChangedListener overlayAccess = (op, pkg) -> {
        if (getPackageName().equals(pkg)) main.post(reconcile);
    };
    private boolean legacyHidden;
    private String launcher;
    // The activity and service share one main thread. Preview dimensions are ephemeral.
    private static int previewWidth, previewHeight;
    private static int previewRaise = -1;
    private static boolean inSettings;
    private static Runnable previewChanged;

    static void previewSize(int width, int height) {
        previewPosition(width, height, -1);
    }

    static void previewPosition(int width, int height, int raise) {
        if (previewWidth == width && previewHeight == height && previewRaise == raise) return;
        previewWidth = width;
        previewHeight = height;
        previewRaise = raise;
        if (previewChanged != null) previewChanged.run();
    }

    static void settingsActive(boolean active) {
        inSettings = active;
        if (previewChanged != null) previewChanged.run();
    }

    static void clearPreview() {
        previewSize(0, 0);
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (prefs, key) -> {
        if (Options.HIDE_RECENTS.equals(key) || Options.PAUSE.equals(key)
                || Options.AUTO_START.equals(key) || Options.ACTIVE_BOOT.equals(key)) {
            syncForeground();
        }
        if (Options.HIDE_RECENTS.equals(key)) return;
        if (handle != null) {
            handle.cancel();
            handle.updateLabel();
        }
        if (Options.BLOCKED_PACKAGES.equals(key) || Options.PAUSE.equals(key)
                || Options.AUTO_START.equals(key) || Options.ACTIVE_BOOT.equals(key)) {
            // Changes originate in our own settings. Do not wait for another app switch.
            policy.onWindow(getPackageName(), MainActivity.class.getName());
        }
        updateSubscriptions();
        refresh();
    };

    private final BroadcastReceiver navigation = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (connected && !options.paused() && policy.blocked(options.blockedPackages())
                    && policy.onNavigation(intent.getStringExtra("reason"), launcher,
                    SystemClock.uptimeMillis())) refresh();
        }
    };

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                previewWidth = previewHeight = 0;
                previewRaise = -1;
                suspend();
            } else reattach();
        }
    };

    // Some Android builds delay USER_PRESENT or omit it after biometric unlock.
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) {}
        @Override public void onDisplayChanged(int id) {
            if (!connected || id != Display.DEFAULT_DISPLAY) return;
            Display display = displays.getDisplay(id);
            if (display == null || display.getState() == displayState) return;
            displayState = display.getState();
            if (displayState == Display.STATE_ON) reattach();
            else if (!power.isInteractive()) suspend();
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        if (!connected) {
            windows = getSystemService(WindowManager.class);
            power = getSystemService(PowerManager.class);
            keyguard = getSystemService(KeyguardManager.class);
            displays = getSystemService(DisplayManager.class);
            options = new Options(this);
            if (options.hideRecents()) RecentTasks.apply(this, true);
            if (Build.VERSION.SDK_INT >= 30) {
                listener = new NavigationListener(this, () -> checkAfter(0));
                appOps = getSystemService(AppOpsManager.class);
                appOps.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, getPackageName(), overlayAccess);
            }
            options.prefs.registerOnSharedPreferenceChangeListener(changed);
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            // Protected system broadcasts. USER_PRESENT can come from System UI's UID.
            registerReceiver(screen, filter);
            registerNavigationReceiver();
            displays.registerDisplayListener(displayListener, main);
            connected = true;
            previewChanged = reconcile;
        }
        updateSubscriptions();
        syncForeground();
        reattach();
    }

    private static boolean wantsForeground(Context context, Options options) {
        if (!options.hideRecents() || options.paused()) return false;
        if (Settings.Secure.getInt(context.getContentResolver(),
                Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 0) return false;
        String enabled = Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName ownService = new ComponentName(context, BarService.class);
        for (String name : enabled.split(":")) {
            if (ownService.equals(ComponentName.unflattenFromString(name))) return true;
        }
        return false;
    }

    static void ensureForeground(Context context, Options options) {
        if (foregroundRunning || !wantsForeground(context, options)) return;
        try {
            // The visible settings page is the reliable start path. A system rebind
            // may also allow it, depending on the device's background-start policy.
            context.startService(new Intent(context, BarService.class));
        } catch (IllegalStateException | SecurityException denied) {
            Log.w("mBack", "Foreground gesture start was denied", denied);
        }
    }

    private void syncForeground() {
        if (wantsForeground(this, options)) {
            ensureForeground(this, options);
        } else if (foregroundRunning) {
            endForeground();
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!wantsForeground(this, new Options(this))) {
            endForeground();
            return START_NOT_STICKY;
        }
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(FOREGROUND_CHANNEL,
                getString(R.string.foreground_channel), NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, FOREGROUND_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.foreground_title))
                .setContentText(getString(R.string.foreground_body))
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(FOREGROUND_NOTIFICATION, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(FOREGROUND_NOTIFICATION, notification);
            }
            foregroundRunning = true;
            return START_STICKY;
        } catch (IllegalStateException | SecurityException denied) {
            Log.w("mBack", "Unable to promote the gesture service", denied);
            endForeground();
            return START_NOT_STICKY;
        }
    }

    private void endForeground() {
        if (foregroundRunning) stopForeground(STOP_FOREGROUND_REMOVE);
        foregroundRunning = false;
        stopSelf();
    }

    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void registerNavigationReceiver() {
        IntentFilter home = new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(navigation, home, RECEIVER_NOT_EXPORTED);
        } else {
            // Export flags aren't available here. Require a privileged System UI sender.
            registerReceiver(navigation, home, "android.permission.STATUS_BAR", main);
        }
    }

    private void updateSubscriptions() {
        boolean filterApps = !options.paused() && !options.blockedPackages().isEmpty();
        if (!filterApps) {
            policy.reset();
            launcher = null;
        } else if (launcher == null) {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            var match = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (match != null) launcher = match.activityInfo.packageName;
        }
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        int events = filterApps ? AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED : 0;
        int flags = info.flags;
        if (Build.VERSION.SDK_INT >= 33) {
            if (options.enter() && !options.paused()) flags |= AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR;
            else flags &= ~AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR;
        }
        if (info.eventTypes == events && info.flags == flags) return;
        info.eventTypes = events;
        info.flags = flags;
        setServiceInfo(info);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!connected || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || options.paused() || options.blockedPackages().isEmpty()
                || event.getPackageName() == null) return;
        String pkg = event.getPackageName().toString();
        if (pkg.equals(launcher)) {
            if (policy.blocked(options.blockedPackages()) && !policy.confirmLauncher(
                    SystemClock.uptimeMillis())) return;
            if (handle != null && !options.blockedPackages().contains(pkg)) return;
        }
        if (policy.onWindow(pkg, String.valueOf(event.getClassName()))) {
            if (handle != null) handle.cancel();
            refresh();
        }
    }

    private void suspend() {
        main.removeCallbacks(reconcile);
        main.removeCallbacks(navCheck);
        removeHandle();
        removeLegacyObserver();
        if (listener != null) listener.stop();
    }

    private void reattach() {
        if (!connected) return;
        // Discard the old token even if its cached width and height still look correct.
        suspend();
        schedule.reset();
        refresh();
    }

    private void checkAfter(long delay) {
        main.removeCallbacks(reconcile);
        main.postDelayed(reconcile, delay);
    }

    private void refresh() {
        main.removeCallbacks(reconcile);
        main.removeCallbacks(navCheck);
        if (!connected) return;
        if (options.paused() || !power.isInteractive()) {
            suspend();
            if (options.paused()) publish(State.PAUSED);
            return;
        }
        if (keyguard.isKeyguardLocked()) {
            suspend();
            // USER_PRESENT normally triggers immediate recovery. Only back off while locked.
            checkAfter(schedule.nextLockedDelay());
            return;
        }
        if (policy.blocked(options.blockedPackages())) {
            suspend();
            publish(State.HIDDEN);
            return;
        }

        try {
            if (Build.VERSION.SDK_INT < 30 && options.followNav()) observeLegacyVisibility();
            else removeLegacyObserver();
            boolean direct = false;
            if (listener != null) {
                if (options.followNav() && options.direct()) direct = listener.start();
                else listener.stop();
                boolean failed = !direct && options.followNav() && options.direct()
                        && android.provider.Settings.canDrawOverlays(this);
                if (listenerFailed != failed) {
                    listenerFailed = failed;
                    observers.forEach(Runnable::run);
                }
            }
            WindowInsets insets = Build.VERSION.SDK_INT >= 30
                    ? windows.getCurrentWindowMetrics().getWindowInsets() : null;
            if (hidden(insets)) {
                removeHandle();
                publish(State.HIDDEN);
            } else {
                show(insets);
            }
            // Compatibility only. With the listener attached there is no navigation timer.
            if (options.followNav() && Build.VERSION.SDK_INT >= 30 && !direct) {
                lastBarHeight = NavigationSize.bottomPx(insets);
                lastButtons = buttons(insets);
                schedule.reset();
                main.postDelayed(navCheck, schedule.nextNavDelay());
            }
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException
                | SecurityException ex) {
            suspend();
            publish(State.ERROR);
            checkAfter(2000);
        }
    }

    private int buttons(WindowInsets insets) {
        return Build.VERSION.SDK_INT < 30 ? 0
                : insets.getInsetsIgnoringVisibility(WindowInsets.Type.tappableElement()).bottom;
    }

    private void checkNavigation() {
        if (!connected || Build.VERSION.SDK_INT < 30) return;
        // No layout updates or keyguard queries on the stable path. A pause, screen-off
        // or foreground exclusion cancels this callback on the same thread.
        WindowInsets now = windows.getCurrentWindowMetrics().getWindowInsets();
        if (hidden(now) != (handle == null) || NavigationSize.bottomPx(now) != lastBarHeight
                || buttons(now) != lastButtons || (handle != null && !handle.isAttachedToWindow())) {
            refresh();
            return;
        }
        main.postDelayed(navCheck, schedule.nextNavDelay());
    }

    private boolean hidden(WindowInsets insets) {
        if (!options.followNav()) return false;
        if (Build.VERSION.SDK_INT < 30) return legacyHidden;
        return !insets.isVisible(WindowInsets.Type.navigationBars());
    }

    @SuppressWarnings("deprecation")
    private void observeLegacyVisibility() {
        if (legacyObserver != null) return;
        // Android 9 and 10 expose the global hide-navigation flag. Keep only a
        // non-interactive 1px observer when the actual handle is removed.
        legacyObserver = new View(this);
        legacyObserver.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        legacyObserver.setOnSystemUiVisibilityChangeListener(flags -> {
            legacyHidden = (flags & View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) != 0;
            if (legacyHidden && handle != null) handle.cancel();
            checkAfter(0);
        });
        LayoutParams observer = new LayoutParams(1, 1, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        observer.setTitle("mBack navigation observer");
        windows.addView(legacyObserver, observer);
        legacyHidden = (legacyObserver.getWindowSystemUiVisibility()
                & View.SYSTEM_UI_FLAG_HIDE_NAVIGATION) != 0;
    }

    private void removeLegacyObserver() {
        if (legacyObserver == null) return;
        if (legacyObserver.getParent() != null) windows.removeViewImmediate(legacyObserver);
        legacyObserver = null;
        legacyHidden = false;
    }

    private void show(WindowInsets insets) {
        int offset = previewRaise >= 0 ? previewRaise : options.raiseDp();
        int nav = NavigationSize.bottomPx(insets);
        int buttons = buttons(insets);
        boolean separate = BarPolicy.useSeparateBar(offset, nav, buttons, dp(36));
        boolean preview = previewWidth > 0;
        int width = Math.min(dp(preview ? previewWidth : options.widthDp()),
                getResources().getDisplayMetrics().widthPixels);
        int custom = dp(preview ? previewHeight : options.heightDp());
        int height = BarPolicy.touchHeight(custom, separate, nav, dp(24));
        int y = BarPolicy.bottomOffset(separate, nav, buttons, height, dp(Math.max(0, offset)),
                separate ? NavigationSize.usableHeightPx(this) : 0);
        // Keep every setting reachable even when a full-width strip is moved onto a control.
        boolean passThrough = preview || (inSettings && separate);
        float alpha = preview ? (separate ? 0.66f : 1f) : passThrough ? 0.4f : 1f;
        State next = separate ? State.RAISED : State.ATTACHED;
        if (handle != null && handle.isAttachedToWindow()
                && handle.getLayoutParams() instanceof LayoutParams old
                && old.y == y && old.width == width && old.height == height && state == next
                && old.alpha == alpha
                && passThrough == ((old.flags & LayoutParams.FLAG_NOT_TOUCHABLE) != 0)) {
            return;
        }

        LayoutParams params = new LayoutParams(width, height, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.setTitle("mBack");
        if (passThrough) params.flags |= LayoutParams.FLAG_NOT_TOUCHABLE;
        params.alpha = alpha;
        params.softInputMode = LayoutParams.SOFT_INPUT_ADJUST_NOTHING;
        params.y = y;
        if (Build.VERSION.SDK_INT >= 30) params.setFitInsetsTypes(0);
        if (handle == null) {
            handle = new HandleView(this);
            handle.setOnClickListener(v -> act(false));
            handle.setOnLongClickListener(v -> {
                act(true);
                return true;
            });
        }
        handle.configure(separate, preview);
        if (handle.getParent() == null) windows.addView(handle, params);
        else windows.updateViewLayout(handle, params);
        publish(next);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void act(boolean lock) {
        if (!connected || handle == null || previewWidth > 0 || options.paused() || !power.isInteractive()
                || keyguard.isKeyguardLocked() || policy.blocked(options.blockedPackages())
                || (lock && options.holdMs() == 0)) return;
        // Verify again at action time, including the short interval before the next check.
        if (hidden(Build.VERSION.SDK_INT >= 30 ? windows.getCurrentWindowMetrics().getWindowInsets() : null)) {
            checkAfter(0);
            return;
        }
        if (!lock && options.enter()) {
            if (sendEnter()) handle.feedback(false);
            else Toast.makeText(this, R.string.no_editor, Toast.LENGTH_SHORT).show();
            return;
        }
        handle.feedback(lock);
        if (!performGlobalAction(lock ? GLOBAL_ACTION_LOCK_SCREEN : GLOBAL_ACTION_BACK)) {
            Toast.makeText(this, R.string.action_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private boolean sendEnter() {
        if (Build.VERSION.SDK_INT < 33) return false;
        InputMethod method = getInputMethod();
        if (method == null || !method.getCurrentInputStarted()
                || method.getCurrentInputConnection() == null) return false;
        InputMethod.AccessibilityInputConnection target = method.getCurrentInputConnection();
        long time = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(time, time, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER,
                0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_SOFT_KEYBOARD, InputDevice.SOURCE_KEYBOARD);
        target.sendKeyEvent(down);
        target.sendKeyEvent(KeyEvent.changeAction(down, KeyEvent.ACTION_UP));
        return true;
    }

    private void publish(State next) {
        if (state == next) return;
        state = next;
        observers.forEach(Runnable::run);
    }

    private void removeHandle() {
        if (handle == null) return;
        handle.cancel();
        if (handle.getParent() != null) windows.removeViewImmediate(handle);
        handle = null;
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (connected) {
            suspend();
            // Wait for updated display dimensions and navigation mode.
            checkAfter(450);
        }
    }

    @Override public void onInterrupt() {
        if (handle != null) handle.cancel();
    }

    private void disconnect() {
        if (!connected) return;
        connected = false;
        previewChanged = null;
        options.prefs.unregisterOnSharedPreferenceChangeListener(changed);
        displays.unregisterDisplayListener(displayListener);
        if (appOps != null) appOps.stopWatchingMode(overlayAccess);
        listenerFailed = false;
        unregisterReceiver(screen);
        unregisterReceiver(navigation);
        suspend();
        policy.reset();
        publish(State.OFF);
    }

    @Override public boolean onUnbind(Intent intent) {
        endForeground();
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        if (foregroundRunning) stopForeground(STOP_FOREGROUND_REMOVE);
        foregroundRunning = false;
        disconnect();
        super.onDestroy();
    }
}
