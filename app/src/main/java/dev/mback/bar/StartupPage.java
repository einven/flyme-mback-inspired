package dev.mback.bar;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Vendor-specific settings pages are optional and vary between ROM releases. */
enum StartupPage {
    FLYME("com.meizu.safe", null, "com.meizu.safe.security.SHOW_APPSEC"),
    FLYME_BACKGROUND("com.meizu.safe", ".permission.SmartBGActivity"),
    MIUI("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    MIUI_ACTION("com.miui.securitycenter", null, "miui.intent.action.OP_AUTO_START"),
    HUAWEI("com.huawei.systemmanager", ".startupmgr.ui.StartupNormalAppListActivity"),
    HONOR("com.hihonor.systemmanager", ".startupmgr.ui.StartupNormalAppListActivity"),
    VIVO("com.vivo.permissionmanager", ".activity.BgStartUpManagerActivity"),
    IQOO("com.iqoo.secure", ".ui.phoneoptimize.BgStartUpManager"),
    OPLUS("com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"),
    COLOR_OS("com.coloros.safecenter", ".permission.startup.StartupAppListActivity"),
    COLOR_OS_ALT("com.coloros.safecenter", ".startupapp.StartupAppListActivity"),
    OPPO("com.oppo.safe", ".permission.startup.StartupAppListActivity"),
    ONEPLUS("com.oneplus.security", ".chainlaunch.view.ChainLaunchAppListActivity"),
    ASUS("com.asus.mobilemanager", ".autostart.AutoStartActivity");

    final String packageName;
    final String activity;
    final String action;

    StartupPage(String pkg, String component) {
        this(pkg, component.startsWith(".") ? pkg + component : component, null);
    }

    StartupPage(String pkg, String activity, String action) {
        this.packageName = pkg;
        this.activity = activity;
        this.action = action;
    }

    static List<StartupPage> candidates(String brand, String manufacturer) {
        List<StartupPage> branded = forName(brand);
        return branded.isEmpty() ? forName(manufacturer) : branded;
    }

    private static List<StartupPage> forName(String name) {
        return switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "meizu", "meilan", "mblu" -> Arrays.asList(FLYME, FLYME_BACKGROUND);
            case "xiaomi", "redmi", "poco", "blackshark" -> Arrays.asList(MIUI, MIUI_ACTION);
            case "huawei" -> Collections.singletonList(HUAWEI);
            case "honor" -> Arrays.asList(HONOR, HUAWEI);
            case "vivo", "iqoo" -> Arrays.asList(VIVO, IQOO);
            case "oppo", "realme", "oplus" -> Arrays.asList(OPLUS, COLOR_OS, COLOR_OS_ALT, OPPO);
            case "oneplus" -> Arrays.asList(OPLUS, ONEPLUS, COLOR_OS, COLOR_OS_ALT);
            case "asus" -> Collections.singletonList(ASUS);
            default -> Collections.emptyList();
        };
    }
}
