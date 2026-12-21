package dev.mback.bar;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.SearchView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BlacklistActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AppAdapter adapter = new AppAdapter();
    private final List<App> all = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private Options options;
    private SearchView search;
    private TextView empty;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.blacklist);
        options = new Options(this);
        selected.addAll(options.blockedPackages());
        updateCount();
        findViewById(R.id.navigate_back).setOnClickListener(v -> finish());
        findViewById(R.id.list_panel).setClipToOutline(true);
        if (Build.VERSION.SDK_INT >= 35) {
            findViewById(R.id.blacklist_page).setOnApplyWindowInsetsListener((v, insets) -> {
                var bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        empty = findViewById(R.id.empty);
        ListView list = findViewById(R.id.apps);
        list.setEmptyView(empty);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, row, position, id) -> {
            String pkg = adapter.getItem(position).pkg;
            if (!selected.remove(pkg)) selected.add(pkg);
            options.prefs.edit().putStringSet(Options.BLOCKED_PACKAGES, new HashSet<>(selected)).apply();
            updateCount();
            adapter.notifyDataSetChanged();
        });
        search = findViewById(R.id.search);
        if (state != null) search.setQuery(state.getString("query"), false);
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String query) {
                search.clearFocus();
                return true;
            }
            @Override public boolean onQueryTextChange(String text) {
                filter();
                list.setSelection(0);
                return true;
            }
        });
        search.setOnQueryTextFocusChangeListener((v, focused) ->
                findViewById(R.id.blacklist_hint).setVisibility(focused ? View.GONE : View.VISIBLE));
        search.clearFocus();
        Set<String> initial = new HashSet<>(selected);
        worker.execute(() -> loadApps(initial));
    }

    @Override protected void onResume() {
        super.onResume();
        RecentTasks.apply(this, options.hideRecents());
        BarService.settingsActive(true);
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        RecentTasks.removeOnLeave(this, options);
    }

    @Override protected void onPause() {
        BarService.settingsActive(false);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("query", search.getQuery().toString());
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private void loadApps(Set<String> initial) {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String, App> apps = new HashMap<>();
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            if (Thread.currentThread().isInterrupted()) return;
            String pkg = info.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || apps.containsKey(pkg)) continue;
            apps.put(pkg, new App(pkg, info.loadLabel(pm).toString(), info));
        }
        // Keep previously chosen packages removable even after an uninstall.
        for (String pkg : initial) {
            apps.putIfAbsent(pkg, new App(pkg, getString(R.string.app_unavailable), null));
        }
        List<App> result = new ArrayList<>(apps.values());
        Collator collator = Collator.getInstance();
        result.sort((a, b) -> {
            int order = Boolean.compare(initial.contains(b.pkg), initial.contains(a.pkg));
            if (order == 0) order = collator.compare(a.label, b.label);
            return order == 0 ? a.pkg.compareTo(b.pkg) : order;
        });
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            all.addAll(result);
            loaded = true;
            filter();
        });
    }

    private void updateCount() {
        TextView count = findViewById(R.id.selected_count);
        count.setText(getString(R.string.selected_count, selected.size()));
    }

    private void filter() {
        if (!loaded) return;
        String term = search.getQuery().toString().trim().toLowerCase(Locale.ROOT);
        empty.setText(term.isEmpty() ? R.string.apps_empty : R.string.no_results);
        adapter.visible.clear();
        for (App app : all) {
            if (app.label.toLowerCase(Locale.ROOT).contains(term)
                    || app.pkg.toLowerCase(Locale.ROOT).contains(term)) {
                adapter.visible.add(app);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private static final class App {
        final String pkg;
        final String label;
        final ResolveInfo info;

        App(String pkg, String label, ResolveInfo info) {
            this.pkg = pkg;
            this.label = label;
            this.info = info;
        }
    }

    private final class AppAdapter extends BaseAdapter {
        final List<App> visible = new ArrayList<>();
        final LruCache<String, Drawable> icons = new LruCache<>(48);

        @Override public int getCount() { return visible.size(); }
        @Override public App getItem(int position) { return visible.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View row, ViewGroup parent) {
            if (row == null) row = getLayoutInflater().inflate(R.layout.app_choice, parent, false);
            App app = getItem(position);
            ((TextView) row.findViewById(R.id.app_label)).setText(app.label);
            ((TextView) row.findViewById(R.id.package_id)).setText(app.pkg);
            ((CheckBox) row.findViewById(R.id.blocked)).setChecked(selected.contains(app.pkg));
            ImageView icon = row.findViewById(R.id.icon);
            icon.setTag(app.pkg);
            Drawable cached = icons.get(app.pkg);
            icon.setImageDrawable(cached);
            if (app.info == null) {
                icon.setImageResource(R.drawable.ic_blacklist);
            } else if (cached == null) {
                worker.execute(() -> {
                    Drawable image = app.info.loadIcon(getPackageManager());
                    if (image == null) return;
                    icons.put(app.pkg, image);
                    runOnUiThread(() -> {
                        if (!isDestroyed() && app.pkg.equals(icon.getTag())) icon.setImageDrawable(image);
                    });
                });
            }
            return row;
        }
    }
}
