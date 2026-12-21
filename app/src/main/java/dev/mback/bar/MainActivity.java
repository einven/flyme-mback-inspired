package dev.mback.bar;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.IntFunction;

public final class MainActivity extends Activity {
    private static final int MAX_HEIGHT = 80;
    private static final String TAB_STATE = "selected_tab";
    private static final String PROJECT_URL = "https://github.com/einven/flyme-mback-inspired";
    private static final int[] TAB_BUTTONS = {R.id.nav_home, R.id.nav_features, R.id.nav_settings};
    private static final int[] TAB_PAGES = {R.id.home_page, R.id.features_page, R.id.settings_page};
    private int selectedTab;
    private Options options;
    private SizeEditor editor;
    private boolean resumed;
    private final Runnable stateChanged = this::render;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        options = new Options(this);
        setContentView(R.layout.main);
        findViewById(R.id.hero).setClipToOutline(true);
        findViewById(R.id.gesture_group).setClipToOutline(true);
        findViewById(R.id.visibility_group).setClipToOutline(true);
        findViewById(R.id.bar_group).setClipToOutline(true);
        findViewById(R.id.start_group).setClipToOutline(true);
        findViewById(R.id.about_group).setClipToOutline(true);
        bindTabs(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 35) {
            findViewById(R.id.page).setOnApplyWindowInsetsListener((v, insets) -> {
                var bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }

        findViewById(R.id.help).setOnClickListener(v ->
                new AlertDialog.Builder(this).setTitle(R.string.help).setMessage(R.string.help_body)
                        .setPositiveButton(android.R.string.ok, null)
                        .setNeutralButton(R.string.settings, (dialog, which) -> settings()).show());
        findViewById(R.id.action).setOnClickListener(v -> primaryAction());
        if (Build.VERSION.SDK_INT >= 33) {
            findViewById(R.id.tap).setOnClickListener(v -> tapAction());
        } else {
            findViewById(R.id.tap).setFocusable(false);
            label(R.id.tap_value).setCompoundDrawables(null, null, null, null);
        }
        findViewById(R.id.hold).setOnClickListener(v ->
                choose(R.string.hold, Options.HOLD, options.holdMs(),
                        new int[]{0, 350, 450, 550, 700, 900, 1200}, this::holdDuration));
        Switch vibrate = findViewById(R.id.vibrate);
        vibrate.setChecked(options.haptic());
        vibrate.setOnCheckedChangeListener((button, enabled) ->
                options.prefs.edit().putBoolean(Options.HAPTIC, enabled).apply());

        Switch follow = findViewById(R.id.follow_nav);
        follow.setChecked(options.followNav());
        follow.setOnCheckedChangeListener((button, enabled) -> {
            options.prefs.edit().putBoolean(Options.FOLLOW_NAV, enabled).apply();
            render();
        });
        NavigationAccess.bind(this, options);
        findViewById(R.id.blacklist).setOnClickListener(v ->
                RecentTasks.open(this, new Intent(this, BlacklistActivity.class)));

        if (Build.VERSION.SDK_INT >= 30) {
            findViewById(R.id.position).setOnClickListener(v -> choosePosition());
        } else {
            findViewById(R.id.position).setFocusable(false);
            label(R.id.position_value).setCompoundDrawables(null, null, null, null);
        }
        findViewById(R.id.offset).setOnClickListener(v -> editor = new SizeEditor(Field.OFFSET));
        findViewById(R.id.width).setOnClickListener(v -> editor = new SizeEditor(Field.WIDTH));
        findViewById(R.id.height).setOnClickListener(v -> editor = new SizeEditor(Field.HEIGHT));
        Switch hide = findViewById(R.id.hide_recents);
        hide.setChecked(options.hideRecents());
        hide.setOnCheckedChangeListener((button, enabled) -> {
            if (enabled == options.hideRecents()) return;
            if (RecentTasks.apply(this, enabled)) {
                options.prefs.edit().putBoolean(Options.HIDE_RECENTS, enabled).apply();
                if (enabled && Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                != PackageManager.PERMISSION_GRANTED) {
                    RecentTasks.markNavigation();
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                }
                render();
            } else {
                button.setChecked(options.hideRecents());
                Toast.makeText(this, R.string.recents_failed, Toast.LENGTH_LONG).show();
            }
        });
        Switch autoStart = findViewById(R.id.auto_start);
        autoStart.setChecked(options.autoStart());
        autoStart.setOnCheckedChangeListener((button, enabled) -> {
            options.setAutoStart(enabled);
            render();
        });
        findViewById(R.id.system_startup).setOnClickListener(v -> BackgroundSettings.openStartup(this));
        findViewById(R.id.battery_optimization).setOnClickListener(v -> BackgroundSettings.openBattery(this));
        findViewById(R.id.important_tips).setOnClickListener(v -> showImportantTips());
        label(R.id.version).setText(getString(R.string.about_version,
                BuildConfig.VERSION_NAME));
        findViewById(R.id.github_project).setOnClickListener(v -> openGitHub(PROJECT_URL));
        findViewById(R.id.github_releases).setOnClickListener(v -> openGitHub(PROJECT_URL + "/releases"));
    }

    private void bindTabs(Bundle savedInstanceState) {
        for (int i = 0; i < TAB_BUTTONS.length; i++) {
            int tab = i;
            findViewById(TAB_BUTTONS[i]).setOnClickListener(v -> selectTab(tab));
        }
        selectTab(savedInstanceState == null ? 0 : savedInstanceState.getInt(TAB_STATE));
    }

    private void selectTab(int tab) {
        selectedTab = tab;
        for (int i = 0; i < TAB_PAGES.length; i++) {
            findViewById(TAB_BUTTONS[i]).setSelected(i == tab);
            findViewById(TAB_PAGES[i]).setVisibility(i == tab ? View.VISIBLE : View.GONE);
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(TAB_STATE, selectedTab);
        super.onSaveInstanceState(outState);
    }

    private void showImportantTips() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.important_tips)
                .setView(R.layout.important_tips)
                .setPositiveButton(R.string.tips_done, null)
                .show();
    }

    private void openGitHub(String url) {
        try {
            RecentTasks.open(this, new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        BarService.observers.add(stateChanged);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        RecentTasks.apply(this, options.hideRecents());
        BarService.settingsActive(true);
        BarService.ensureForeground(this, options);
        label(R.id.battery_value).setText(BackgroundSettings.batteryStatus(this));
        render();
        if (editor != null && editor.dialog.isShowing()) editor.refreshBounds(editor.slider.getProgress());
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        RecentTasks.removeOnLeave(this, options);
    }

    @Override protected void onPause() {
        resumed = false;
        if (editor != null) BarService.clearPreview();
        BarService.settingsActive(false);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (editor != null) editor.dialog.dismiss();
        super.onDestroy();
    }

    @Override protected void onStop() {
        BarService.observers.remove(stateChanged);
        super.onStop();
    }

    private TextView label(int id) { return findViewById(id); }

    private void choosePosition() {
        String[] labels = {getString(R.string.align), getString(R.string.raised)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.position)
                .setSingleChoiceItems(labels, options.raiseDp() < 0 ? 0 : 1, (dialog, which) -> {
                    options.setSeparate(which == 1);
                    render();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel_size, null).show();
    }

    private String holdDuration(int ms) {
        return ms == 0 ? getString(R.string.disabled) : getString(R.string.delay, ms);
    }

    private void render() {
        int title, summary, action;
        switch (BarService.state) {
            case OFF -> {
                title = R.string.off;
                summary = R.string.off_tip;
                action = R.string.enable;
            }
            case ERROR -> {
                title = R.string.error;
                summary = R.string.retry;
                action = R.string.settings;
            }
            case PAUSED -> {
                boolean waiting = options.startState() == StartState.WAITING;
                title = waiting ? R.string.waiting : R.string.paused;
                summary = waiting ? R.string.waiting_tip : R.string.paused_tip;
                action = waiting ? R.string.start_now : R.string.resume;
            }
            default -> {
                title = R.string.on;
                if (options.holdMs() == 0) {
                    summary = options.enter() ? R.string.tap_enter : R.string.tap_back;
                } else {
                    summary = options.enter() ? R.string.handle_enter : R.string.handle_back;
                }
                action = R.string.pause;
            }
        }
        label(R.id.state).setText(title);
        label(R.id.summary).setText(summary);
        label(R.id.action).setText(action);
        label(R.id.action).setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, action == R.string.enable ? R.drawable.ic_arrow : 0, 0);
        label(R.id.tap_value).setText(options.enter() ? R.string.enter : R.string.back);
        label(R.id.hold_value).setText(holdDuration(options.holdMs()));
        boolean separate = options.raiseDp() >= 0;
        label(R.id.position_value).setText(separate ? R.string.raised : R.string.align);
        findViewById(R.id.offset_rule).setVisibility(separate ? View.VISIBLE : View.GONE);
        findViewById(R.id.offset).setVisibility(separate ? View.VISIBLE : View.GONE);
        if (separate) {
            int offset = Math.min(options.raiseDp(), NavigationSize.maxRaiseDp(this, options.heightDp()));
            label(R.id.offset_value).setText(getString(R.string.offset_value, offset));
        }
        label(R.id.width_value).setText(getString(R.string.dp, Math.min(options.widthDp(), screenWidthDp())));
        int height = options.heightDp();
        if (height == 0) {
            label(R.id.height_value).setText(separate ? R.string.auto_height : R.string.system_height);
        } else {
            label(R.id.height_value).setText(getString(separate ? R.string.dp : R.string.free_height_value, height));
        }
        label(R.id.blacklist_value).setText(getString(R.string.selected_count, options.blockedPackages().size()));
        NavigationAccess.render(this, options);
        int hint = R.string.position_hint;
        if (Build.VERSION.SDK_INT < 30) hint = R.string.old_hint;
        else if (options.raiseDp() >= 0) hint = R.string.raised_hint;
        else if (BarService.state == BarService.State.RAISED) hint = R.string.auto_hint;
        label(R.id.hint).setText(hint);
    }

    private void primaryAction() {
        switch (BarService.state) {
            case OFF -> new AlertDialog.Builder(this)
                    .setTitle(R.string.consent)
                    .setMessage(R.string.consent_body)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.continue_settings, (d, which) -> {
                        options.setPaused(false);
                        settings();
                    }).show();
            case ERROR -> settings();
            default -> {
                options.setPaused(!options.paused());
                render();
            }
        }
    }

    private void settings() {
        try {
            RecentTasks.open(this, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(this, R.string.no_settings, Toast.LENGTH_LONG).show();
        }
    }

    private void tapAction() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.tap)
                .setMessage(R.string.tap_help)
                .setNeutralButton(android.R.string.cancel, null)
                .setNegativeButton(R.string.back, (d, which) -> setEnter(false))
                .setPositiveButton(R.string.choose_enter, (d, which) -> setEnter(true)).show();
    }

    private void setEnter(boolean enabled) {
        options.prefs.edit().putBoolean(Options.ENTER, enabled).apply();
        render();
    }

    private int screenWidthDp() {
        var metrics = getResources().getDisplayMetrics();
        int pixels = Build.VERSION.SDK_INT >= 30
                ? getWindowManager().getMaximumWindowMetrics().getBounds().width() : metrics.widthPixels;
        return Math.max(1, Math.round(pixels / metrics.density));
    }

    private enum Field { WIDTH, HEIGHT, OFFSET }

    /** Keep tentative changes local until the user confirms the dialog. */
    private final class SizeEditor {
        private final Field field;
        private final boolean separate = options.raiseDp() >= 0;
        private final AlertDialog dialog;
        private final SizePreviewView area;
        private final RadioGroup mode;
        private final SeekBar slider;
        private final EditText input;
        private int screenWidth;
        private int navHeight;

        SizeEditor(Field field) {
            this.field = field;
            int title = switch (field) {
                case WIDTH -> R.string.width;
                case HEIGHT -> R.string.height;
                case OFFSET -> R.string.offset;
            };
            View content = getLayoutInflater().inflate(R.layout.size_picker,
                    findViewById(android.R.id.content), false);
            area = content.findViewById(R.id.size_preview);
            mode = content.findViewById(R.id.height_mode);
            slider = content.findViewById(R.id.size_seek);
            input = content.findViewById(R.id.size_input);
            slider.setContentDescription(getString(title));
            input.setHint(getString(title));
            if (field == Field.OFFSET) area.enablePositionDrag(this::setValue);
            if (field == Field.HEIGHT && !separate) {
                mode.setVisibility(View.VISIBLE);
                mode.check(options.systemHeight() ? R.id.system_height : R.id.free_height);
            }

            AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this)
                    .setTitle(title)
                    .setView(content)
                    .setNegativeButton(R.string.cancel_size, null)
                    .setPositiveButton(R.string.save_size, (d, which) -> save());
            if (field == Field.WIDTH) {
                builder.setNeutralButton(R.string.reset_width, (d, which) -> {
                    options.prefs.edit().remove(Options.WIDTH).apply();
                    render();
                });
            } else if (separate) {
                String key = field == Field.OFFSET ? Options.RAISE : options.heightKey();
                builder.setNeutralButton(field == Field.OFFSET ? R.string.reset_offset : R.string.auto_height,
                        (d, which) -> {
                            options.prefs.edit().putInt(key, 0).apply();
                            render();
                        });
            }
            dialog = builder.show();
            dialog.setOnDismissListener(d -> {
                if (editor != this) return;
                editor = null;
                BarService.clearPreview();
            });
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    if (fromUser) setValue(value);
                }
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {}
            });
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable text) { preview(); }
            });
            mode.setOnCheckedChangeListener((group, checkedId) -> {
                updateMode();
                preview();
            });
            slider.setMin(field == Field.WIDTH || (field == Field.HEIGHT && !separate) ? 1 : 0);
            refreshBounds(switch (field) {
                case WIDTH -> options.widthDp();
                case HEIGHT -> separate ? options.heightDp() : options.freeHeightDp();
                case OFFSET -> options.raiseDp();
            });
        }

        private void refreshBounds(int value) {
            screenWidth = screenWidthDp();
            navHeight = separate ? 0 : NavigationSize.maxHeightDp(MainActivity.this);
            slider.setMax(switch (field) {
                case WIDTH -> screenWidth;
                case HEIGHT -> MAX_HEIGHT;
                case OFFSET -> NavigationSize.maxRaiseDp(MainActivity.this, options.heightDp());
            });
            slider.setProgress(value);
            updateMode();
            setValue(slider.getProgress());
        }

        private void setValue(int value) {
            input.setText(getString(R.string.size_number, value));
            input.setSelection(input.length());
        }

        private boolean systemHeight() {
            return mode.getCheckedRadioButtonId() == R.id.system_height;
        }

        private void updateMode() {
            if (systemHeight() && input.hasFocus()) {
                getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(), 0);
                input.clearFocus();
            }
            dialog.findViewById(R.id.size_controls).setVisibility(systemHeight() ? View.GONE : View.VISIBLE);
            String hint = switch (field) {
                case WIDTH -> getString(R.string.width_hint, slider.getMax());
                case OFFSET -> getString(R.string.offset_hint, slider.getMax());
                case HEIGHT -> systemHeight() ? getString(R.string.system_height_hint)
                        : getString(separate ? R.string.independent_height_hint : R.string.free_height_hint, MAX_HEIGHT);
            };
            ((TextView) dialog.findViewById(R.id.size_hint)).setText(hint);
        }

        private void preview() {
            if (!resumed || !dialog.isShowing()) return;
            int value;
            try {
                value = Integer.parseInt(input.getText().toString());
            } catch (NumberFormatException ex) {
                value = -1;
            }
            boolean valid = value >= slider.getMin() && value <= slider.getMax();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(systemHeight() || valid);
            if (valid) slider.setProgress(value);
            else if (!systemHeight()) return;

            int width = field == Field.WIDTH ? value : Math.min(options.widthDp(), screenWidth);
            int height = field == Field.HEIGHT ? (systemHeight() ? 0 : value) : options.heightDp();
            int actualHeight = height > 0 ? height : separate ? 24 : navHeight;
            TextView dimensions = dialog.findViewById(R.id.size_dimensions);
            if (field == Field.OFFSET) {
                area.showPosition(screenWidth, width, actualHeight, slider.getMax(), value);
                dimensions.setText(getString(R.string.offset_value, value));
                BarService.previewPosition(width, height, value);
            } else {
                area.show(screenWidth, MAX_HEIGHT, width, actualHeight, navHeight);
                dimensions.setText(getString(R.string.size_dimensions, width, actualHeight));
                BarService.previewSize(width, height);
            }
        }

        private void save() {
            int value = slider.getProgress();
            var edit = options.prefs.edit();
            switch (field) {
                case WIDTH -> edit.putInt(Options.WIDTH, value);
                case OFFSET -> edit.putInt(Options.RAISE, value);
                case HEIGHT -> {
                    if (!separate) edit.putBoolean(Options.SYSTEM_HEIGHT, systemHeight());
                    if (!systemHeight()) edit.putInt(options.heightKey(), value);
                }
            }
            edit.apply();
            render();
        }
    }

    private void choose(int title, String key, int selected, int[] values, IntFunction<String> format) {
        String[] labels = new String[values.length];
        int index = -1;
        for (int i = 0; i < values.length; i++) {
            labels[i] = format.apply(values[i]);
            if (values[i] == selected) index = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(labels, index, (dialog, which) -> {
                    options.prefs.edit().putInt(key, values[which]).apply();
                    render();
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }
}
