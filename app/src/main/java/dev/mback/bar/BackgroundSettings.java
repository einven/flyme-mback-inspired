package dev.mback.bar;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

final class BackgroundSettings {
    private BackgroundSettings() {}

    static void openStartup(Activity host) {
        for (StartupPage page : StartupPage.candidates(Build.BRAND, Build.MANUFACTURER)) {
            Intent intent = page.activity != null
                    ? new Intent().setClassName(page.packageName, page.activity)
                    : new Intent(page.action).setPackage(page.packageName);
            if (page == StartupPage.FLYME) {
                intent.addCategory(Intent.CATEGORY_DEFAULT).putExtra("packageName", host.getPackageName());
            }
            if (launch(host, intent)) {
                if (page != StartupPage.FLYME) hint(host, R.string.startup_list_tip);
                return;
            }
        }
        appInfo(host, R.string.startup_fallback, R.string.startup_manual);
    }

    static void openBattery(Activity host) {
        if (launch(host, new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) {
            hint(host, R.string.battery_list_tip);
            return;
        }
        // Some ROMs have no optimization list. Fall back to this app's battery page.
        Intent details = new Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", appUri(host))
                .setPackage("com.android.settings");
        if (launch(host, details)) {
            hint(host, R.string.battery_detail_tip);
            return;
        }
        appInfo(host, R.string.battery_fallback, R.string.battery_manual);
    }

    static int batteryStatus(Context context) {
        PowerManager power = context.getSystemService(PowerManager.class);
        if (power == null) return R.string.system_settings;
        try {
            return power.isIgnoringBatteryOptimizations(context.getPackageName())
                    ? R.string.battery_exempt : R.string.battery_managed;
        } catch (SecurityException unavailable) {
            return R.string.system_settings;
        }
    }

    private static Uri appUri(Context host) {
        return Uri.fromParts("package", host.getPackageName(), null);
    }

    private static void appInfo(Activity host, int infoHint, int manualHint) {
        if (launch(host, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri(host)))) {
            hint(host, infoHint);
        } else {
            launch(host, new Intent(Settings.ACTION_SETTINGS));
            hint(host, manualHint);
        }
    }

    private static boolean launch(Activity host, Intent intent) {
        // Package visibility can hide otherwise valid settings pages from resolveActivity.
        try {
            RecentTasks.open(host, intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private static void hint(Context context, int message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }
}
