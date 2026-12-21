package dev.mback.bar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

final class NavigationAccess {
    private NavigationAccess() {}

    static void bind(Activity activity, Options options) {
        activity.findViewById(R.id.nav_access).setOnClickListener(view -> {
            boolean granted = Settings.canDrawOverlays(activity);
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.nav_access)
                    .setMessage(granted ? R.string.direct_explain : R.string.permission_explain)
                    .setNeutralButton(R.string.compatibility, (d, which) -> select(activity, options, false))
                    .setNegativeButton(R.string.cancel_size, null)
                    .setPositiveButton(granted ? R.string.direct : R.string.grant_overlay, (d, which) -> {
                        select(activity, options, true);
                        if (granted) return;
                        try {
                            RecentTasks.open(activity, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (ActivityNotFoundException | SecurityException ex) {
                            Toast.makeText(activity, R.string.manual_overlay, Toast.LENGTH_LONG).show();
                        }
                    }).show();
        });
    }

    private static void select(Activity activity, Options options, boolean direct) {
        options.prefs.edit().putBoolean(Options.DIRECT, direct).apply();
        BarService.settingsActive(true);
        render(activity, options);
    }

    static void render(Activity activity, Options options) {
        boolean follow = options.followNav();
        int visibility = follow && Build.VERSION.SDK_INT >= 30 ? View.VISIBLE : View.GONE;
        activity.findViewById(R.id.nav_access).setVisibility(visibility);
        activity.findViewById(R.id.nav_access_rule).setVisibility(visibility);
        TextView hint = activity.findViewById(R.id.visibility_hint);
        if (visibility != View.VISIBLE) {
            hint.setText(follow ? R.string.follow_legacy_hint : R.string.follow_disabled_hint);
            return;
        }
        boolean granted = Settings.canDrawOverlays(activity);
        boolean wanted = options.direct();
        boolean direct = granted && wanted && !BarService.listenerFailed;
        TextView value = activity.findViewById(R.id.nav_access_value);
        value.setText(direct ? R.string.direct : R.string.compatibility);
        hint.setText(direct ? R.string.follow_hint
                : granted && wanted ? R.string.listener_failed : R.string.compatibility_hint);
    }
}
