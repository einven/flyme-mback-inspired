package dev.mback.bar;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public final class StartupPageTest {
    @Test public void modelBrandWinsOverSharedManufacturer() {
        assertEquals(Arrays.asList(StartupPage.HONOR, StartupPage.HUAWEI),
                StartupPage.candidates("HONOR", "HUAWEI"));
        assertTrue(StartupPage.candidates("OnePlus", "OPPO").contains(StartupPage.ONEPLUS));
    }

    @Test public void unknownBrandUsesManufacturerAndUnknownRomFallsBackToAppInfo() {
        assertEquals(Arrays.asList(StartupPage.FLYME, StartupPage.FLYME_BACKGROUND),
                StartupPage.candidates("unknown", " Meizu "));
        assertEquals(StartupPage.MIUI, StartupPage.candidates("POCO", "Xiaomi").get(0));
        assertEquals(StartupPage.VIVO, StartupPage.candidates("iQOO", "vivo").get(0));
        assertTrue(StartupPage.candidates("generic", "unknown").isEmpty());
    }

    @Test public void vendorTargetsAlwaysHaveAPackageAndOneDestination() {
        for (StartupPage page : StartupPage.values()) {
            assertFalse(page.packageName.isEmpty());
            assertTrue((page.action == null) != (page.activity == null));
            if (page.activity != null) assertFalse(page.activity.startsWith("."));
        }
        assertEquals("com.miui.permcenter.autostart.AutoStartManagementActivity", StartupPage.MIUI.activity);
        assertEquals("com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                StartupPage.HUAWEI.activity);
        assertEquals("com.meizu.safe.security.SHOW_APPSEC", StartupPage.FLYME.action);
        assertEquals("com.oplus.startupapp.view.StartupAppListActivity", StartupPage.OPLUS.activity);
    }
}
