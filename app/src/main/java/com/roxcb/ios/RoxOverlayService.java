package com.roxcb.ios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import androidx.dynamicanimation.animation.SpringForce;
import java.util.List;

public class RoxOverlayService extends Service {

    private WindowManager wm;
    private View leftTrigger, rightTrigger;
    private View activePanel;
    private boolean torchOn = false;

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundSilent();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (Settings.canDrawOverlays(this)) {
            setupTopEdgeTriggers();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (leftTrigger == null && Settings.canDrawOverlays(this)) {
            setupTopEdgeTriggers();
        }
        return START_STICKY;
    }

    private void startForegroundSilent() {
        String channelId = "roxcb_glass_overlay";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    channelId, "ROXCB iOS Glass Panels", NotificationManager.IMPORTANCE_MIN);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(this, channelId)
                : new Notification.Builder(this);
        Notification n = b.setContentTitle("ROXCB iOS Liquid Glass Active")
                .setContentText("Top-left: Notifications | Top-right: Control Center")
                .setSmallIcon(R.drawable.ic_launcher)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(101, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(101, n);
        }
    }

    private void setupTopEdgeTriggers() {
        int halfW = getResources().getDisplayMetrics().widthPixels / 2;
        int stripH = (int) LiquidGlassHelper.dp(this, 28);

        leftTrigger = createTriggerView(true);
        rightTrigger = createTriggerView(false);

        WindowManager.LayoutParams lpLeft = makeTriggerLp(halfW, stripH, Gravity.TOP | Gravity.START);
        WindowManager.LayoutParams lpRight = makeTriggerLp(halfW, stripH, Gravity.TOP | Gravity.END);

        try {
            wm.addView(leftTrigger, lpLeft);
            wm.addView(rightTrigger, lpRight);
        } catch (Exception ignored) {}
    }

    private WindowManager.LayoutParams makeTriggerLp(int w, int h, int gravity) {
        int type = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = gravity;
        return lp;
    }

    private View createTriggerView(boolean isLeftNotif) {
        View v = new View(this);
        v.setBackgroundColor(Color.TRANSPARENT);
        v.setOnTouchListener(new View.OnTouchListener() {
            float startY;
            boolean triggered;
            @Override
            public boolean onTouch(View view, MotionEvent ev) {
                if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                    startY = ev.getRawY();
                    triggered = false;
                    return true;
                } else if (ev.getAction() == MotionEvent.ACTION_MOVE && !triggered) {
                    if (ev.getRawY() - startY > 45) {
                        triggered = true;
                        if (isLeftNotif) showNotificationPanel();
                        else showControlCenterPanel();
                    }
                    return true;
                }
                return false;
            }
        });
        return v;
    }

    private void attachPanel(View panel) {
        removeActivePanel();
        activePanel = panel;
        int type = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_DIM_BEHIND,
                PixelFormat.TRANSLUCENT);
        lp.dimAmount = 0.25f;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            lp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            lp.setBlurBehindRadius(75);
        }

        panel.setAlpha(0f);
        panel.setTranslationY(-180f);
        try {
            wm.addView(panel, lp);
            panel.animate().alpha(1f).setDuration(180).start();
            LiquidGlassHelper.springTranslationY(
                    panel, 0f, SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_NO_BOUNCY);
        } catch (Exception ignored) {}
    }

    private void removeActivePanel() {
        if (activePanel != null) {
            try { wm.removeView(activePanel); } catch (Exception ignored) {}
            activePanel = null;
        }
    }

    private void showNotificationPanel() {
        int pad = (int) LiquidGlassHelper.dp(this, 20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.argb(95, 10, 14, 22));
        root.setPadding(pad, (int) LiquidGlassHelper.dp(this, 44), pad, pad);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.BOTTOM);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(38f);
        clock.setTypeface(null, Typeface.BOLD);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE, d MMM");
        date.setFormat24Hour("EEE, d MMM");
        date.setTextColor(Color.rgb(225, 230, 240));
        date.setTextSize(16f);
        date.setPadding((int) LiquidGlassHelper.dp(this, 10), 0, 0, (int) LiquidGlassHelper.dp(this, 6));

        header.addView(clock);
        header.addView(date);
        root.addView(header);

        if (!RoxNotificationService.isConnected()) {
            TextView perm = new TextView(this);
            perm.setText("Tap here to enable Notification Access for live Liquid Glass cards");
            perm.setTextColor(Color.WHITE);
            perm.setTextSize(14f);
            perm.setPadding(pad, pad, pad, pad);
            perm.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(
                    this, 22f, Color.argb(140, 24, 28, 40)));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            plp.setMargins(0, pad, 0, 0);
            perm.setLayoutParams(plp);
            perm.setOnClickListener(v -> {
                removeActivePanel();
                Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            });
            root.addView(perm);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(0, pad, 0, pad);

        List<RoxNotificationService.NotifItem> items = RoxNotificationService.getCached();
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No notifications");
            empty.setTextColor(Color.argb(190, 255, 255, 255));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 80, 0, 0);
            listBox.addView(empty);
        } else {
            for (RoxNotificationService.NotifItem n : items) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                clp.setMargins(0, 0, 0, (int) LiquidGlassHelper.dp(this, 12));
                card.setLayoutParams(clp);
                int cp = (int) LiquidGlassHelper.dp(this, 16);
                card.setPadding(cp, cp, cp, cp);
                card.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(
                        this, 22f, Color.argb(150, 242, 246, 255)));
                LiquidGlassHelper.attachSquish(card);

                TextView t = new TextView(this);
                t.setText(n.title);
                t.setTextColor(Color.rgb(18, 22, 32));
                t.setTextSize(15f);
                t.setTypeface(null, Typeface.BOLD);

                TextView b = new TextView(this);
                b.setText(n.text);
                b.setTextColor(Color.rgb(55, 62, 76));
                b.setTextSize(13f);
                b.setPadding(0, 6, 0, 0);

                card.addView(t);
                card.addView(b);
                card.setOnClickListener(v -> {
                    removeActivePanel();
                    Intent launch = getPackageManager().getLaunchIntentForPackage(n.pkg);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launch);
                    }
                });
                listBox.addView(card);
            }
        }
        scroll.addView(listBox);
        root.addView(scroll);

        TextView closeBtn = makeCircleGlassBtn("X", Color.argb(115, 255, 255, 255));
        closeBtn.setOnClickListener(v -> removeActivePanel());
        closeBtn.setOnLongClickListener(v -> {
            RoxNotificationService.clearAllNotifications();
            removeActivePanel();
            return true;
        });
        root.addView(closeBtn);

        attachPanel(root);
    }

    private void showControlCenterPanel() {
        int pad = (int) LiquidGlassHelper.dp(this, 20);
        int darkGlass = Color.argb(135, 22, 26, 38);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.argb(95, 10, 14, 22));
        root.setPadding(pad, (int) LiquidGlassHelper.dp(this, 44), pad, pad);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE, d MMM");
        date.setFormat24Hour("EEE, d MMM");
        date.setTextColor(Color.WHITE);
        date.setTextSize(18f);
        date.setTypeface(null, Typeface.BOLD);
        date.setPadding(0, 0, 0, pad);
        root.addView(date);

        // Top Row: Wi-Fi & Mobile Data
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) LiquidGlassHelper.dp(this, 68)));

        TextView wifi = makePillTile("Wi-Fi", darkGlass);
        wifi.setOnClickListener(v -> openSetting(Settings.ACTION_WIFI_SETTINGS));
        TextView data = makePillTile("Mobile Data", darkGlass);
        data.setOnClickListener(v -> openSetting(Settings.ACTION_DATA_ROAMING_SETTINGS));
        topRow.addView(wifi);
        topRow.addView(data);
        root.addView(topRow);

        // Middle Row: Media Player + Vertical Brightness & Volume Sliders
        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) LiquidGlassHelper.dp(this, 190));
        mlp.setMargins(0, (int) LiquidGlassHelper.dp(this, 16), 0, (int) LiquidGlassHelper.dp(this, 18));
        midRow.setLayoutParams(mlp);

        LinearLayout mediaCard = new LinearLayout(this);
        mediaCard.setOrientation(LinearLayout.VERTICAL);
        mediaCard.setGravity(Gravity.CENTER);
        mediaCard.setBackground(LiquidGlassHelper.createGlassDrawable(this, 24f, darkGlass, true));
        LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2f);
        mclp.setMargins(0, 0, (int) LiquidGlassHelper.dp(this, 10), 0);
        mediaCard.setLayoutParams(mclp);

        TextView mt = new TextView(this);
        mt.setText("Media Player");
        mt.setTextColor(Color.WHITE);
        mt.setTextSize(15f);
        mt.setTypeface(null, Typeface.BOLD);
        mt.setPadding(0, 0, 0, (int) LiquidGlassHelper.dp(this, 18));
        mediaCard.addView(mt);

        LinearLayout mBtns = new LinearLayout(this);
        mBtns.setGravity(Gravity.CENTER);
        mBtns.addView(makeMediaBtn("|<", KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        mBtns.addView(makeMediaBtn("||", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        mBtns.addView(makeMediaBtn(">|", KeyEvent.KEYCODE_MEDIA_NEXT));
        mediaCard.addView(mBtns);
        midRow.addView(mediaCard);

        VerticalGlassSlider brightSlider = new VerticalGlassSlider(this, null);
        LinearLayout.LayoutParams bslp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        bslp.setMargins(0, 0, (int) LiquidGlassHelper.dp(this, 8), 0);
        brightSlider.setLayoutParams(bslp);
        brightSlider.setLabelIcon("SUN");
        try {
            int curB = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 140);
            brightSlider.setProgress(curB / 255f);
        } catch (Exception ignored) { brightSlider.setProgress(0.6f); }
        brightSlider.setOnProgressChangeListener(f -> {
            if (Settings.System.canWrite(this)) {
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS,
                        Math.max(10, Math.round(f * 255)));
            }
        });
        midRow.addView(brightSlider);

        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int maxV = am != null ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int curV = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 7;
        VerticalGlassSlider volSlider = new VerticalGlassSlider(this, null);
        volSlider.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        volSlider.setLabelIcon("VOL");
        volSlider.setProgress((float) curV / Math.max(1, maxV));
        volSlider.setOnProgressChangeListener(f -> {
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(f * maxV), 0);
        });
        midRow.addView(volSlider);
        root.addView(midRow);

        // Quick Circular Toggles
        LinearLayout toggles = new LinearLayout(this);
        toggles.setGravity(Gravity.CENTER);
        TextView torch = makeToggleTile("Torch", darkGlass);
        torch.setOnClickListener(v -> toggleTorch(torch));
        TextView bt = makeToggleTile("BT", darkGlass);
        bt.setOnClickListener(v -> openSetting(Settings.ACTION_BLUETOOTH_SETTINGS));
        TextView dnd = makeToggleTile("Sound", darkGlass);
        dnd.setOnClickListener(v -> openSetting(Settings.ACTION_SOUND_SETTINGS));
        TextView set = makeToggleTile("Setup", darkGlass);
        set.setOnClickListener(v -> openSetting(Settings.ACTION_SETTINGS));
        toggles.addView(torch);
        toggles.addView(bt);
        toggles.addView(dnd);
        toggles.addView(set);
        root.addView(toggles);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(1, 0, 1f));
        spacer.setOnClickListener(v -> removeActivePanel());
        root.addView(spacer);

        TextView close = makeCircleGlassBtn("X", Color.argb(115, 255, 255, 255));
        close.setOnClickListener(v -> removeActivePanel());
        root.addView(close);

        attachPanel(root);
    }

    private TextView makePillTile(String label, int bg) {
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lp.setMargins(6, 0, 6, 0);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 24f, bg));
        LiquidGlassHelper.attachSquish(tv);
        return tv;
    }

    private TextView makeToggleTile(String label, int bg) {
        int sz = (int) LiquidGlassHelper.dp(this, 68);
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.setMargins(10, 0, 10, 0);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(LiquidGlassHelper.createGlassDrawable(this, 34f, bg, true));
        LiquidGlassHelper.attachSquish(tv);
        return tv;
    }

    private TextView makeCircleGlassBtn(String text, int bg) {
        int sz = (int) LiquidGlassHelper.dp(this, 56);
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, 12, 0, 12);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(18f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(LiquidGlassHelper.createPrismaticGlassDrawable(this, 28f, bg));
        LiquidGlassHelper.attachSquish(tv);
        return tv;
    }

    private TextView makeMediaBtn(String text, int keyCode) {
        int sz = (int) LiquidGlassHelper.dp(this, 44);
        TextView tv = new TextView(this);
        tv.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        tv.setGravity(Gravity.CENTER);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setOnClickListener(v -> {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) {
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
            }
        });
        return tv;
    }

    private void openSetting(String action) {
        removeActivePanel();
        Intent i = new Intent(action);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void toggleTorch(TextView btn) {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm != null && cm.getCameraIdList().length > 0) {
                torchOn = !torchOn;
                cm.setTorchMode(cm.getCameraIdList()[0], torchOn);
                btn.setBackground(LiquidGlassHelper.createGlassDrawable(
                        this, 34f,
                        torchOn ? Color.argb(230, 255, 255, 255) : Color.argb(135, 22, 26, 38), true));
                btn.setTextColor(torchOn ? Color.BLACK : Color.WHITE);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        removeActivePanel();
        try { if (leftTrigger != null) wm.removeView(leftTrigger); } catch (Exception ignored) {}
        try { if (rightTrigger != null) wm.removeView(rightTrigger); } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
