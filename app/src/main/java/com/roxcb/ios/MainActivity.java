package com.roxcb.ios;

import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.dynamicanimation.animation.SpringForce;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements HomePageAdapter.OnAppActionListener {

    private LinearLayout homeContainer, dockBar, pageDotsContainer;
    private LinearLayout editTopBar, editBottomBar;
    private View blurScrim;
    private LinearLayout folderOverlay, searchOverlay, notifOverlay, controlOverlay, notifListContainer;
    private TextView folderTitle, notifPermBanner, ccTorchBtn;
    private EditText searchInput;
    private ViewPager2 homeViewPager;
    private HomePageAdapter pageAdapter;
    private HomePageAdapter.GridAppAdapter folderAdapter, searchAdapter;
    private VerticalGlassSlider ccBrightnessSlider, ccVolumeSlider;

    private final List<AppInfo> allApps = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean isEditMode = false;
    private String currentOpenFolderName = null;
    private boolean torchOn = false;
    private float downX, downY;
    private boolean gestureHandled = false;

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadInstalledApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LiquidGlassHelper.request120Hz(this);
        setContentView(R.layout.activity_main);

        bindViews();
        applyLiquidGlassStyling();
        setupOverlaysAndControls();
        setupBackNavigation();

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addDataScheme("package");
        ContextCompat.registerReceiver(this, packageReceiver, pkgFilter, ContextCompat.RECEIVER_EXPORTED);

        RoxNotificationService.setListener(items -> runOnUiThread(() -> {
            updateBadges(items);
            if (notifOverlay.getVisibility() == View.VISIBLE) renderNotifications(items);
        }));

        loadInstalledApps();
        ensureOverlayService();
    }

    private void bindViews() {
        homeContainer = findViewById(R.id.homeContainer);
        dockBar = findViewById(R.id.dockBar);
        pageDotsContainer = findViewById(R.id.pageDotsContainer);
        editTopBar = findViewById(R.id.editTopBar);
        editBottomBar = findViewById(R.id.editBottomBar);
        blurScrim = findViewById(R.id.blurScrim);
        folderOverlay = findViewById(R.id.folderOverlay);
        searchOverlay = findViewById(R.id.searchOverlay);
        notifOverlay = findViewById(R.id.notifOverlay);
        controlOverlay = findViewById(R.id.controlOverlay);
        notifListContainer = findViewById(R.id.notifListContainer);
        folderTitle = findViewById(R.id.folderTitle);
        notifPermBanner = findViewById(R.id.notifPermBanner);
        searchInput = findViewById(R.id.searchInput);
        homeViewPager = findViewById(R.id.homeViewPager);
        ccBrightnessSlider = findViewById(R.id.ccBrightnessSlider);
        ccVolumeSlider = findViewById(R.id.ccVolumeSlider);
        ccTorchBtn = findViewById(R.id.ccTorchBtn);
    }

    private void applyLiquidGlassStyling() {
        int softGlass = Color.argb(85, 255, 255, 255);
        int darkGlass = Color.argb(125, 22, 24, 34);

        dockBar.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 30f, softGlass));
        findViewById(R.id.btnSearchPill).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 18f, softGlass, true));
        findViewById(R.id.btnEditDone).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 18f, softGlass, true));
        findViewById(R.id.btnEditWallpaper).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 22f, darkGlass, true));
        findViewById(R.id.btnEditNotifPerm).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 22f, darkGlass, true));
        findViewById(R.id.btnEditSettings).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 22f, darkGlass, true));

        findViewById(R.id.folderRecycler).setBackground(
                LiquidGlassHelper.createPrismaticGlassDrawable(this, 32f, Color.argb(75, 255, 255, 255)));
        searchInput.setBackground(LiquidGlassHelper.createGlassDrawable(this, 24f, darkGlass, true));
        findViewById(R.id.btnCloseSearch).setBackground(
                LiquidGlassHelper.createGlassDrawable(this, 22f, softGlass, false));
        notifPermBanner.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 20f, darkGlass));
        findViewById(R.id.btnClearNotifs).setBackground(
                LiquidGlassHelper.createPrismaticGlassDrawable(this, 27f, softGlass));

        findViewById(R.id.ccWifiTile).setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 24f, darkGlass));
        findViewById(R.id.ccDataTile).setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 24f, darkGlass));
        findViewById(R.id.ccMediaCard).setBackground(LiquidGlassHelper.createGlassDrawable(this, 24f, darkGlass, true));
        ccTorchBtn.setBackground(LiquidGlassHelper.createGlassDrawable(this, 34f, darkGlass, true));
        findViewById(R.id.ccBtBtn).setBackground(LiquidGlassHelper.createGlassDrawable(this, 34f, darkGlass, true));
        findViewById(R.id.ccDndBtn).setBackground(LiquidGlassHelper.createGlassDrawable(this, 34f, darkGlass, true));
        findViewById(R.id.ccSettingsBtn).setBackground(LiquidGlassHelper.createGlassDrawable(this, 34f, darkGlass, true));
        findViewById(R.id.ccCloseBtn).setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 27f, softGlass));
    }

    private void setupOverlaysAndControls() {
        pageAdapter = new HomePageAdapter(this, this);
        homeViewPager.setAdapter(pageAdapter);
        homeViewPager.setPageTransformer((page, position) -> {
            float abs = Math.abs(position);
            page.setScaleY(1f - abs * 0.05f);
            page.setAlpha(1f - abs * 0.35f);
        });
        homeViewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateDots(position);
            }
        });

        RecyclerView folderRv = findViewById(R.id.folderRecycler);
        folderRv.setLayoutManager(new GridLayoutManager(this, 3));
        folderAdapter = new HomePageAdapter.GridAppAdapter(this, new ArrayList<>(), this, false, true);
        folderRv.setAdapter(folderAdapter);
        folderTitle.setOnClickListener(v -> promptRenameCurrentFolder());

        RecyclerView searchRv = findViewById(R.id.searchRecycler);
        searchRv.setLayoutManager(new GridLayoutManager(this, 4));
        searchAdapter = new HomePageAdapter.GridAppAdapter(this, new ArrayList<>(), null);
        searchRv.setAdapter(searchAdapter);

        findViewById(R.id.btnSearchPill).setOnClickListener(v -> openOverlay(searchOverlay, true));
        findViewById(R.id.btnCloseSearch).setOnClickListener(v -> closeAllOverlays());
        folderOverlay.setOnClickListener(v -> closeAllOverlays());
        blurScrim.setOnClickListener(v -> closeAllOverlays());
        findViewById(R.id.ccCloseBtn).setOnClickListener(v -> closeAllOverlays());

        findViewById(R.id.btnEditDone).setOnClickListener(v -> setEditMode(false));
        findViewById(R.id.btnEditWallpaper).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_SET_WALLPAPER)));
        findViewById(R.id.btnEditNotifPerm).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        findViewById(R.id.btnEditSettings).setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));

        notifPermBanner.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        findViewById(R.id.btnClearNotifs).setOnClickListener(v -> {
            RoxNotificationService.clearAllNotifications();
            closeAllOverlays();
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filterSearch(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.ccWifiTile).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        findViewById(R.id.ccDataTile).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)));
        findViewById(R.id.ccBtBtn).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        findViewById(R.id.ccDndBtn).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)));
        findViewById(R.id.ccSettingsBtn).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));

        ccTorchBtn.setOnClickListener(v -> toggleTorch());
        findViewById(R.id.ccMediaPrev).setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        findViewById(R.id.ccMediaPlay).setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        findViewById(R.id.ccMediaNext).setOnClickListener(v -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT));

        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int maxVol = am != null ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int curVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 7;
        ccVolumeSlider.setLabelIcon("VOL");
        ccVolumeSlider.setProgress((float) curVol / Math.max(1, maxVol));
        ccVolumeSlider.setOnProgressChangeListener(f -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(f * maxVol), 0);
        });

        ccBrightnessSlider.setLabelIcon("SUN");
        ccBrightnessSlider.setProgress(0.6f);
        ccBrightnessSlider.setOnProgressChangeListener(f -> {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.05f, f);
            getWindow().setAttributes(lp);
        });
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isAnyOverlayOpen()) {
                    closeAllOverlays();
                } else if (isEditMode) {
                    setEditMode(false);
                } else if (homeViewPager.getCurrentItem() != 0) {
                    homeViewPager.setCurrentItem(0, true);
                }
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!isAnyOverlayOpen() && !isEditMode) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                downX = ev.getRawX();
                downY = ev.getRawY();
                gestureHandled = false;
            } else if (ev.getAction() == MotionEvent.ACTION_MOVE && !gestureHandled) {
                float dx = ev.getRawX() - downX;
                float dy = ev.getRawY() - downY;
                if (Math.abs(dy) > 130 && Math.abs(dy) > Math.abs(dx) * 1.4f) {
                    gestureHandled = true;
                    int width = getResources().getDisplayMetrics().widthPixels;
                    if (dy > 0) {
                        if (downX < width / 2f) {
                            renderNotifications(RoxNotificationService.getCached());
                            openOverlay(notifOverlay, false);
                        } else {
                            openOverlay(controlOverlay, false);
                        }
                    } else {
                        openOverlay(searchOverlay, true);
                    }
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void openOverlay(View overlay, boolean showKeyboard) {
        blurScrim.setVisibility(View.VISIBLE);
        blurScrim.setAlpha(0f);
        blurScrim.animate().alpha(1f).setDuration(200).start();
        LiquidGlassHelper.setGpuBlur(homeContainer, 42f);

        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(0f);
        if (overlay == folderOverlay) {
            overlay.setScaleX(0.75f);
            overlay.setScaleY(0.75f);
            overlay.animate().alpha(1f).setDuration(180).start();
            LiquidGlassHelper.springScale(overlay, 1.0f, SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
        } else {
            overlay.setTranslationY(-180f);
            overlay.animate().alpha(1f).setDuration(180).start();
            LiquidGlassHelper.springTranslationY(overlay, 0f, SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_NO_BOUNCY);
        }

        if (showKeyboard) {
            searchAdapter.updateItems(allApps);
            searchInput.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void closeAllOverlays() {
        LiquidGlassHelper.setGpuBlur(homeContainer, 0f);
        blurScrim.setVisibility(View.GONE);
        folderOverlay.setVisibility(View.GONE);
        searchOverlay.setVisibility(View.GONE);
        notifOverlay.setVisibility(View.GONE);
        controlOverlay.setVisibility(View.GONE);
        searchInput.setText("");
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
    }

    private boolean isAnyOverlayOpen() {
        return folderOverlay.getVisibility() == View.VISIBLE
                || searchOverlay.getVisibility() == View.VISIBLE
                || notifOverlay.getVisibility() == View.VISIBLE
                || controlOverlay.getVisibility() == View.VISIBLE;
    }

    private void setEditMode(boolean enabled) {
        isEditMode = enabled;
        pageAdapter.setEditMode(enabled);
        editTopBar.setVisibility(enabled ? View.VISIBLE : View.GONE);
        editBottomBar.setVisibility(enabled ? View.VISIBLE : View.GONE);
        LiquidGlassHelper.springScale(homeViewPager, enabled ? 0.86f : 1.0f,
                SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
    }

    private void loadInstalledApps() {
        executor.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN, null);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
            List<AppInfo> loaded = new ArrayList<>();
            String myPkg = getPackageName();
            for (ResolveInfo ri : ris) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(myPkg)) continue;
                loaded.add(new AppInfo(ri.loadLabel(pm).toString(), pkg, ri.loadIcon(pm)));
            }
            Collections.sort(loaded, (a, b) -> a.label.compareToIgnoreCase(b.label));

            String savedOrder = getSharedPreferences("roxcb_prefs", MODE_PRIVATE).getString("app_order", "");
            if (!savedOrder.isEmpty()) {
                Map<String, Integer> rank = new HashMap<>();
                String[] parts = savedOrder.split(",");
                for (int r = 0; r < parts.length; r++) rank.put(parts[r], r);
                Collections.sort(loaded, (a, b) -> {
                    int ra = rank.containsKey(a.packageName) ? rank.get(a.packageName) : 99999;
                    int rb = rank.containsKey(b.packageName) ? rank.get(b.packageName) : 99999;
                    if (ra != rb) return Integer.compare(ra, rb);
                    return a.label.compareToIgnoreCase(b.label);
                });
            }

            Map<String, AppInfo> pkgMap = new HashMap<>();
            for (AppInfo a : loaded) pkgMap.put(a.packageName, a);

            LinkedHashMap<String, List<String>> folderDefs = loadFolderDefs(loaded);
            Set<String> inAnyFolder = new HashSet<>();
            List<AppInfo> folderItems = new ArrayList<>();
            for (Map.Entry<String, List<String>> en : folderDefs.entrySet()) {
                List<AppInfo> fApps = new ArrayList<>();
                for (String pkg : en.getValue()) {
                    AppInfo found = pkgMap.get(pkg);
                    if (found != null) {
                        fApps.add(found);
                        inAnyFolder.add(pkg);
                    }
                }
                if (!fApps.isEmpty()) folderItems.add(new AppInfo(en.getKey(), fApps));
            }

            List<AppInfo> mainGridApps = new ArrayList<>();
            for (AppInfo a : loaded) {
                if (!inAnyFolder.contains(a.packageName)) mainGridApps.add(a);
            }

            List<List<AppInfo>> pages = new ArrayList<>();
            List<AppInfo> page1 = new ArrayList<>();
            page1.addAll(folderItems);
            int idx = 0;
            while (idx < mainGridApps.size() && page1.size() < 25) {
                page1.add(mainGridApps.get(idx++));
            }
            pages.add(page1);
            while (idx < mainGridApps.size()) {
                List<AppInfo> p = new ArrayList<>();
                while (idx < mainGridApps.size() && p.size() < 35) {
                    p.add(mainGridApps.get(idx++));
                }
                pages.add(p);
            }

            runOnUiThread(() -> {
                allApps.clear();
                allApps.addAll(loaded);
                pageAdapter.setPages(pages);
                buildDots(pages.size());
                buildDock(loaded);
                updateBadges(RoxNotificationService.getCached());
            });
        });
    }

    private LinkedHashMap<String, List<String>> loadFolderDefs(List<AppInfo> all) {
        LinkedHashMap<String, List<String>> map = new LinkedHashMap<>();
        String raw = getSharedPreferences("roxcb_prefs", MODE_PRIVATE).getString("custom_folders", "");
        if (raw.isEmpty()) {
            List<String> tools = new ArrayList<>();
            for (AppInfo a : all) {
                String low = (a.label + " " + a.packageName).toLowerCase(Locale.getDefault());
                if (tools.size() < 9 && (low.contains("setting") || low.contains("calc")
                        || low.contains("clock") || low.contains("file") || low.contains("termux")
                        || low.contains("tool") || low.contains("note"))) {
                    tools.add(a.packageName);
                }
            }
            if (!tools.isEmpty()) map.put("Tools", tools);
            saveFolderDefs(map);
            return map;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String name = o.getString("name");
                JSONArray pkgs = o.getJSONArray("pkgs");
                List<String> list = new ArrayList<>();
                for (int j = 0; j < pkgs.length(); j++) list.add(pkgs.getString(j));
                map.put(name, list);
            }
        } catch (Exception ignored) {}
        return map;
    }

    private void saveFolderDefs(LinkedHashMap<String, List<String>> map) {
        try {
            JSONArray arr = new JSONArray();
            for (Map.Entry<String, List<String>> en : map.entrySet()) {
                if (en.getValue().isEmpty()) continue;
                JSONObject o = new JSONObject();
                o.put("name", en.getKey());
                JSONArray pkgs = new JSONArray();
                for (String p : en.getValue()) pkgs.put(p);
                o.put("pkgs", pkgs);
                arr.put(o);
            }
            getSharedPreferences("roxcb_prefs", MODE_PRIVATE)
                    .edit().putString("custom_folders", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    @Override
    public void onAddToFolderRequested(AppInfo app) {
        LinkedHashMap<String, List<String>> defs = loadFolderDefs(allApps);
        List<String> names = new ArrayList<>(defs.keySet());
        names.add("+ Create New Folder");
        new AlertDialog.Builder(this)
                .setTitle("Add " + app.label + " to Folder")
                .setItems(names.toArray(new String[0]), (d, which) -> {
                    if (which == names.size() - 1) {
                        EditText et = new EditText(this);
                        et.setHint("Folder name (e.g. Games)");
                        new AlertDialog.Builder(this)
                                .setTitle("New Folder")
                                .setView(et)
                                .setPositiveButton("Create", (d2, w2) -> {
                                    String fname = et.getText().toString().trim();
                                    if (fname.isEmpty()) fname = "Folder";
                                    List<String> list = defs.containsKey(fname) ? defs.get(fname) : new ArrayList<>();
                                    if (!list.contains(app.packageName)) list.add(app.packageName);
                                    defs.put(fname, list);
                                    saveFolderDefs(defs);
                                    loadInstalledApps();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        String chosen = names.get(which);
                        List<String> list = defs.get(chosen);
                        if (list != null && !list.contains(app.packageName)) {
                            list.add(app.packageName);
                            saveFolderDefs(defs);
                            loadInstalledApps();
                        }
                    }
                }).show();
    }

    @Override
    public void onRemoveFromFolderRequested(AppInfo app) {
        if (currentOpenFolderName == null) return;
        LinkedHashMap<String, List<String>> defs = loadFolderDefs(allApps);
        List<String> list = defs.get(currentOpenFolderName);
        if (list != null) {
            list.remove(app.packageName);
            saveFolderDefs(defs);
            closeAllOverlays();
            loadInstalledApps();
        }
    }

    private void promptRenameCurrentFolder() {
        if (currentOpenFolderName == null) return;
        EditText et = new EditText(this);
        et.setText(currentOpenFolderName);
        new AlertDialog.Builder(this)
                .setTitle("Rename Folder")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = et.getText().toString().trim();
                    if (newName.isEmpty() || newName.equals(currentOpenFolderName)) return;
                    LinkedHashMap<String, List<String>> defs = loadFolderDefs(allApps);
                    List<String> pkgs = defs.remove(currentOpenFolderName);
                    if (pkgs != null) {
                        defs.put(newName, pkgs);
                        saveFolderDefs(defs);
                        currentOpenFolderName = newName;
                        folderTitle.setText(newName);
                        loadInstalledApps();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void buildDock(List<AppInfo> apps) {
        dockBar.removeAllViews();
        List<AppInfo> dockApps = new ArrayList<>();
        String[] keys = {"dialer", "phone", "messaging", "mms", "camera", "chrome"};
        for (String k : keys) {
            if (dockApps.size() >= 4) break;
            for (AppInfo a : apps) {
                String s = (a.packageName + " " + a.label).toLowerCase(Locale.getDefault());
                if (s.contains(k) && !dockApps.contains(a)) {
                    dockApps.add(a);
                    break;
                }
            }
        }
        for (AppInfo a : apps) {
            if (dockApps.size() >= 4) break;
            if (!dockApps.contains(a)) dockApps.add(a);
        }

        int iconPx = (int) LiquidGlassHelper.dp(this, 50);
        for (AppInfo app : dockApps) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, iconPx, 1f);
            lp.gravity = Gravity.CENTER;
            iv.setLayoutParams(lp);
            iv.setPadding(10, 0, 10, 0);
            iv.setImageDrawable(app.icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LiquidGlassHelper.applySquircleClip(iv, 14f);
            LiquidGlassHelper.attachSquish(iv);
            iv.setOnClickListener(v -> {
                Intent launch = getPackageManager().getLaunchIntentForPackage(app.packageName);
                if (launch != null) {
                    ActivityOptions opts = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.getWidth(), v.getHeight());
                    startActivity(launch, opts.toBundle());
                }
            });
            dockBar.addView(iv);
        }
    }

    private void buildDots(int count) {
        pageDotsContainer.removeAllViews();
        int size = (int) LiquidGlassHelper.dp(this, 7);
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(6, 0, 6, 0);
            dot.setLayoutParams(lp);
            dot.setBackgroundColor(Color.WHITE);
            LiquidGlassHelper.applySquircleClip(dot, 4f);
            pageDotsContainer.addView(dot);
        }
        updateDots(0);
    }

    private void updateDots(int selected) {
        for (int i = 0; i < pageDotsContainer.getChildCount(); i++) {
            pageDotsContainer.getChildAt(i).setAlpha(i == selected ? 1.0f : 0.35f);
        }
    }

    private void filterSearch(String q) {
        String low = q.toLowerCase(Locale.getDefault()).trim();
        List<AppInfo> res = new ArrayList<>();
        for (AppInfo a : allApps) {
            if (low.isEmpty() || a.label.toLowerCase(Locale.getDefault()).contains(low)) res.add(a);
        }
        searchAdapter.updateItems(res);
    }

    private void updateBadges(List<RoxNotificationService.NotifItem> items) {
        Map<String, Integer> counts = new HashMap<>();
        for (RoxNotificationService.NotifItem n : items) {
            counts.put(n.pkg, counts.getOrDefault(n.pkg, 0) + 1);
        }
        for (AppInfo a : allApps) {
            a.badgeCount = counts.getOrDefault(a.packageName, 0);
        }
        pageAdapter.notifyDataSetChanged();
    }

    private void renderNotifications(List<RoxNotificationService.NotifItem> items) {
        notifListContainer.removeAllViews();
        notifPermBanner.setVisibility(RoxNotificationService.isConnected() ? View.GONE : View.VISIBLE);

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No notifications");
            empty.setTextColor(Color.argb(180, 255, 255, 255));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 60, 0, 0);
            notifListContainer.addView(empty);
            return;
        }

        for (RoxNotificationService.NotifItem n : items) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, (int) LiquidGlassHelper.dp(this, 12));
            card.setLayoutParams(lp);
            int pad = (int) LiquidGlassHelper.dp(this, 16);
            card.setPadding(pad, pad, pad, pad);
            card.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(
                    this, 22f, Color.argb(145, 245, 248, 255)));

            TextView t = new TextView(this);
            t.setText(n.title);
            t.setTextColor(Color.rgb(18, 20, 28));
            t.setTextSize(15f);
            t.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView b = new TextView(this);
            b.setText(n.text);
            b.setTextColor(Color.rgb(55, 60, 72));
            b.setTextSize(13f);
            b.setPadding(0, 6, 0, 0);

            card.addView(t);
            card.addView(b);
            card.setOnClickListener(v -> {
                Intent launch = getPackageManager().getLaunchIntentForPackage(n.pkg);
                if (launch != null) {
                    closeAllOverlays();
                    startActivity(launch);
                }
            });
            notifListContainer.addView(card);
        }
    }

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm != null && cm.getCameraIdList().length > 0) {
                torchOn = !torchOn;
                cm.setTorchMode(cm.getCameraIdList()[0], torchOn);
                ccTorchBtn.setBackground(LiquidGlassHelper.createGlassDrawable(
                        this, 34f,
                        torchOn ? Color.argb(225, 255, 255, 255) : Color.argb(125, 22, 24, 34), true));
                ccTorchBtn.setTextColor(torchOn ? Color.BLACK : Color.WHITE);
            }
        } catch (Exception ignored) {}
    }

    private void sendMediaKey(int keyCode) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am != null) {
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
            am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
        }
    }

    @Override
    public void onFolderClicked(AppInfo folder, View anchor) {
        currentOpenFolderName = folder.label;
        folderTitle.setText(folder.label);
        folderAdapter.updateItems(folder.folderApps);
        openOverlay(folderOverlay, false);
    }

    @Override
    public void onOrderChanged(List<List<AppInfo>> updatedPages) {
        StringBuilder sb = new StringBuilder();
        for (List<AppInfo> page : updatedPages) {
            for (AppInfo a : page) {
                if (!a.isFolder) {
                    if (sb.length() > 0) sb.append(",");
                    sb.append(a.packageName);
                }
            }
        }
        getSharedPreferences("roxcb_prefs", MODE_PRIVATE)
                .edit().putString("app_order", sb.toString()).apply();
    }

    @Override
    public void onEmptyLongPress() {
        setEditMode(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ensureOverlayService();
    }

    private void ensureOverlayService() {
        if (Settings.canDrawOverlays(this)) {
            ContextCompat.startForegroundService(this, new Intent(this, RoxOverlayService.class));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(packageReceiver);
        executor.shutdown();
    }
}
