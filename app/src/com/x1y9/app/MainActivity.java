package com.x1y9.app;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = 0xFFF5F5F7;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1A1A1A;
    private static final int SUB = 0xFF8C8C93;
    private static final int ACCENT = 0xFF3482FF;
    private static final int DIVIDER = 0xFFF0F0F2;

    private SharedPreferences prefs;
    private TextView status;
    private TextView appValue;
    private TextView dtAppValue;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFFF5F5F7);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        prefs = getSharedPreferences("pen", MODE_PRIVATE);
        if (!prefs.contains("tail")) {
            prefs.edit()
                .putBoolean("double_tap", prefs.getBoolean("double_tap", true))
                .putBoolean("swipe", prefs.getBoolean("swipe", true))
                .putBoolean("squeeze", prefs.getBoolean("squeeze", true))
                .putBoolean("tail", true)
                .putInt("force", prefs.getInt("force", 4))
                .putInt("writing_strength", prefs.getInt("writing_strength", 5))
                .putInt("eraser_strength", prefs.getInt("eraser_strength", 3))
                .apply();
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(22);
        root.setPadding(pad, dp(26), pad, dp(34));
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Header
        TextView title = new TextView(this);
        title.setText("联想手写笔 Pro 2");
        title.setTextSize(30);
        title.setTextColor(TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        root.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("HyperOS 4.0.6 适配版 · 版本 2.0");
        subtitle.setTextSize(14);
        subtitle.setTextColor(SUB);
        subtitle.setPadding(0, dp(4), 0, dp(14));
        root.addView(subtitle);

        // ===== Gesture card =====
        LinearLayout gestureCard = card(root);
        gestureCard.addView(sectionTitle("手势"));
        gestureCard.addView(switchRow("double_tap", "触控区轻击 2 次", "打开所选应用（任意界面生效）", true));
        gestureCard.addView(divider());
        dtAppValue = new TextView(this);
        dtAppValue.setTextSize(16);
        dtAppValue.setTextColor(ACCENT);
        LinearLayout dtRow = row("轻击 2 次打开的应用", dtAppValue);
        dtRow.setOnClickListener(v -> pickApp(true));
        gestureCard.addView(dtRow);
        gestureCard.addView(divider());
        gestureCard.addView(switchRow("swipe", "侧身键上滑 / 下滑", "上滑复制、下滑粘贴", true));
        gestureCard.addView(divider());
        gestureCard.addView(switchRow("squeeze", "捏笔身", "唤起小爱同学", true));

        // ===== Top button card =====
        LinearLayout topCard = card(root);
        topCard.addView(sectionTitle("顶部按键"));
        topCard.addView(switchRow("tail", "双击顶部按键", "以悬浮小窗打开指定应用", true));
        topCard.addView(divider());
        appValue = new TextView(this);
        appValue.setTextSize(16);
        appValue.setTextColor(ACCENT);
        LinearLayout appRow = row("小窗打开的应用", appValue);
        appRow.setOnClickListener(v -> pickApp(false));
        topCard.addView(appRow);
        TextView tip = new TextView(this);
        tip.setText("双击顶部按键时，所选应用会以小窗（自由窗口）形式打开。");
        tip.setTextSize(12);
        tip.setTextColor(SUB);
        tip.setPadding(0, dp(8), 0, dp(2));
        topCard.addView(tip);

        // ===== Haptics card =====
        LinearLayout hapticCard = card(root);
        hapticCard.addView(sectionTitle("触感"));
        addSeek(hapticCard, "force", "捏笔力度", "建议 4；数值越大越不易误触", 1, 4, 4, false);
        hapticCard.addView(divider());
        addSeek(hapticCard, "writing_strength", "书写触感强度", "全系统书写时生效，0 关闭，5 最强", 0, 5, 5, true);
        hapticCard.addView(divider());
        addSeek(hapticCard, "eraser_strength", "倒置橡皮触感强度", "0 关闭，1 最轻，5 最强", 0, 5, 3, true);
        TextView htip = new TextView(this);
        htip.setText("松开滑块自动保存，下一笔生效。");
        htip.setTextSize(12);
        htip.setTextColor(SUB);
        htip.setPadding(0, dp(8), 0, dp(2));
        hapticCard.addView(htip);

        // ===== Connection card =====
        LinearLayout connCard = card(root);
        connCard.addView(sectionTitle("连接与状态"));
        status = new TextView(this);
        status.setText("正在启动…");
        status.setTextSize(14);
        status.setTextColor(SUB);
        status.setPadding(0, dp(4), 0, dp(12));
        connCard.addView(status);
        connCard.addView(switchRow("auto_recover", "磁吸拿起自动恢复", "磁吸静置超过 10 秒后拿起时，仅重连手写笔 HID（约 0.5 秒恢复，不影响耳机/键盘）；静置超过 1 小时则保持待机，下次拿起只恢复一次", true));
        connCard.addView(divider());
        connCard.addView(primaryButton("重新连接手写笔", v -> restart()));
        connCard.addView(space(dp(10)));
        connCard.addView(secondaryButton("打开蓝牙设备", v -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))));

        // Footer
        TextView footer = new TextView(this);
        footer.setText("作者：7-Shadow  ·  版本 2.0");
        footer.setTextSize(13);
        footer.setTextColor(SUB);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(18), 0, dp(6));
        root.addView(footer);

        setContentView(scroll);
        refreshAppLabel();
        if (android.os.Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS}, 7);
        else restart();
    }

    // ---------- UI helpers ----------
    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }

    private LinearLayout card(LinearLayout root) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(22));
        c.setBackground(bg);
        c.setPadding(dp(20), dp(14), dp(20), dp(14));
        c.setElevation(dp(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        root.addView(c, lp);
        return c;
    }

    private TextView sectionTitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTextColor(ACCENT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setPadding(dp(2), dp(6), 0, dp(6));
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(2); lp.bottomMargin = dp(2);
        v.setLayoutParams(lp);
        return v;
    }

    private View space(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, h));
        return v;
    }

    private LinearLayout row(String label, View control) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        r.setMinimumHeight(dp(48));
        r.setBackgroundColor(Color.TRANSPARENT);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(16);
        t.setTextColor(TEXT);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        r.addView(t, tlp);
        r.addView(control);
        return r;
    }

    private LinearLayout switchRow(String key, String title, String sub, boolean def) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));
        r.setMinimumHeight(dp(54));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(16);
        t.setTextColor(TEXT);
        col.addView(t);
        TextView s = new TextView(this);
        s.setText(sub);
        s.setTextSize(12);
        s.setTextColor(SUB);
        s.setPadding(0, dp(2), 0, 0);
        col.addView(s);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch sw = new Switch(this);
        sw.setShowText(false);
        sw.setChecked(prefs.getBoolean(key, def));
        ColorStateList thumb = new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {} },
                new int[]{ACCENT, 0xFFFFFFFF});
        ColorStateList track = new ColorStateList(
                new int[][]{ {android.R.attr.state_checked}, {} },
                new int[]{0xFFBBD6FF, 0xFFDDDDE2});
        sw.setThumbTintList(thumb);
        sw.setTrackTintList(track);
        sw.setOnCheckedChangeListener((b, v) -> { prefs.edit().putBoolean(key, v).apply(); restart(); });
        r.addView(sw);
        return r;
    }

    private void addSeek(LinearLayout card, String key, String label, String hint, int min, int max, int def, boolean stopOnZero) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(12), 0, dp(2));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(16);
        t.setTextColor(TEXT);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView val = new TextView(this);
        val.setTextSize(15);
        val.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        val.setTextColor(ACCENT);
        val.setGravity(Gravity.CENTER);
        val.setMinWidth(dp(64));
        GradientDrawable badge = new GradientDrawable();
        badge.setColor(0xFFEAF2FF);
        badge.setCornerRadius(dp(14));
        val.setBackground(badge);
        val.setPadding(dp(12), dp(4), dp(12), dp(4));
        val.setText(seekText(key, prefs.getInt(key, def), stopOnZero));
        head.addView(val);
        card.addView(head);

        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(prefs.getInt(key, def) - min);
        bar.setProgressTintList(null);
        bar.setThumbTintList(null);
        bar.setSplitTrack(false);
        // 更粗的圆角轨道 + 更大的白色圆钮，方便手指/手写笔调节
        int trackH = dp(12);
        GradientDrawable bgTrack = new GradientDrawable();
        bgTrack.setColor(0xFFE4E4EA);
        bgTrack.setCornerRadius(dp(8));
        bgTrack.setSize(0, trackH);
        GradientDrawable progTrack = new GradientDrawable();
        progTrack.setColor(ACCENT);
        progTrack.setCornerRadius(dp(8));
        progTrack.setSize(0, trackH);
        ClipDrawable clip = new ClipDrawable(progTrack, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{bgTrack, clip});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        bar.setProgressDrawable(layers);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        thumb.setStroke(dp(4), ACCENT);
        thumb.setSize(dp(32), dp(32));
        bar.setThumb(thumb);
        bar.setThumbOffset(dp(2));
        bar.setMinimumHeight(dp(64));
        bar.setPadding(dp(10), dp(16), dp(10), dp(16));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                val.setText(seekText(key, p + min, stopOnZero));
                if (user) s.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                int v = s.getProgress() + min;
                prefs.edit().putInt(key, v).apply();
                if (stopOnZero && v == 0)
                    startService(new Intent(MainActivity.this, PenBridgeService.class).setAction("com.x1y9.probe.HAPTIC_STOP"));
            }
        });
        card.addView(bar);
        // 刻度数字（按圆钮实际行程精确对齐）
        final int tMin = min, tMax = max;
        View ticks = new View(this) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                p.setColor(SUB);
                p.setTextSize(dp(11));
                p.setTextAlign(android.graphics.Paint.Align.CENTER);
                float inset = dp(30);
                float left = inset, right = getWidth() - inset;
                float baseline = getHeight() * 0.78f;
                for (int i = tMin; i <= tMax; i++) {
                    float x = left + (right - left) * (i - tMin) / (float) (tMax - tMin);
                    canvas.drawText(String.valueOf(i), x, baseline, p);
                }
            }
        };
        card.addView(ticks, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16)));
        TextView h = new TextView(this);
        h.setText(hint);
        h.setTextSize(12);
        h.setTextColor(SUB);
        h.setPadding(0, dp(4), 0, dp(4));
        card.addView(h);
    }

    private String seekText(String key, int v, boolean stopOnZero) {
        if (stopOnZero && v == 0) return "关闭";
        return v + ("force".equals(key) ? " / 4" : " / 5");
    }

    private Button primaryButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ACCENT);
        bg.setCornerRadius(dp(24));
        b.setBackground(bg);
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        return b;
    }

    private Button secondaryButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(ACCENT);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFEAF2FF);
        bg.setCornerRadius(dp(24));
        b.setBackground(bg);
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        return b;
    }

    // ---------- App picker ----------
    private void refreshAppLabel() {
        if (appValue != null) {
            String label = prefs.getString("top_button_label", "");
            if (label == null || label.isEmpty()) label = "录音机（默认）";
            appValue.setText(label);
        }
        if (dtAppValue != null) {
            String label = prefs.getString("double_tap_label", "");
            if (label == null || label.isEmpty()) label = "联想便签（默认）";
            dtAppValue.setText(label);
        }
    }

    private void pickApp(final boolean doubleTap) {
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = getPackageManager().queryIntentActivities(main, 0);
        final List<ResolveInfo> apps = new ArrayList<>();
        for (ResolveInfo ri : list) {
            if (ri.activityInfo == null) continue;
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            boolean dup = false;
            for (ResolveInfo e : apps) {
                if (e.activityInfo.packageName.equals(ri.activityInfo.packageName)
                        && e.activityInfo.name.equals(ri.activityInfo.name)) { dup = true; break; }
            }
            if (!dup) apps.add(ri);
        }
        final Collator coll = Collator.getInstance(Locale.CHINA);
        Collections.sort(apps, new Comparator<ResolveInfo>() {
            public int compare(ResolveInfo a, ResolveInfo b) {
                return coll.compare(String.valueOf(a.loadLabel(getPackageManager())), String.valueOf(b.loadLabel(getPackageManager())));
            }
        });
        final String compKey = doubleTap ? "double_tap_component" : "top_button_component";
        final String labelKey = doubleTap ? "double_tap_label" : "top_button_label";
        final String defLabel = doubleTap ? "联想便签（默认）" : "录音机（默认）";
        final String defPkg = doubleTap ? "com.zui.notes" : "com.android.soundrecorder";
        final String dialogTitle = doubleTap ? "轻击 2 次打开的应用" : "选择小窗应用";
        final String dialogSub = doubleTap ? "在任意界面轻击触控区 2 次即可打开所选应用" : "双击顶部按键时，以小窗打开所选应用";
        final int totalRows = apps.size() + 1 + (doubleTap ? 1 : 0);

        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(28));
        box.setBackground(bg);
        box.setClipToOutline(true);

        TextView title = new TextView(this);
        title.setText(dialogTitle);
        title.setTextSize(19);
        title.setTextColor(TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setPadding(dp(20), dp(22), dp(20), dp(8));
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText(dialogSub);
        sub.setTextSize(12);
        sub.setTextColor(SUB);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(dp(20), 0, dp(20), dp(10));
        box.addView(sub);

        LinearLayout listView = new LinearLayout(this);
        listView.setOrientation(LinearLayout.VERTICAL);
        listView.setPadding(dp(8), 0, dp(8), dp(8));
        Drawable ripple = ripple();
        String curComp = prefs.getString(compKey, "");
        String curLabel = prefs.getString(labelKey, "");

        // 默认项
        Drawable defIcon = null;
        try { defIcon = getPackageManager().getApplicationIcon(defPkg); } catch (Exception ignore) {}
        listView.addView(appRow(defLabel, defIcon, curComp.isEmpty(), ripple, v -> {
            prefs.edit().remove(compKey).remove(labelKey).apply();
            refreshAppLabel();
            restart();
            d.dismiss();
        }));
        for (int i = 0; i < apps.size(); i++) {
            final int idx = i;
            ResolveInfo ri = apps.get(i);
            final String comp = ri.activityInfo.packageName + "/" + ri.activityInfo.name;
            final String label = String.valueOf(ri.loadLabel(getPackageManager()));
            boolean selected = comp.equals(curComp) || label.equals(curLabel);
            listView.addView(appRow(label, ri.loadIcon(getPackageManager()), selected, ripple, v -> {
                prefs.edit().putString(compKey, comp)
                        .putString(labelKey, label).apply();
                refreshAppLabel();
                restart();
                d.dismiss();
            }));
        }
        if (doubleTap) {
            listView.addView(appRow("切换画笔 / 橡皮擦", null, "toggle".equals(curComp), ripple, v -> {
                prefs.edit().putString(compKey, "toggle")
                        .putString(labelKey, "切换画笔 / 橡皮擦").apply();
                refreshAppLabel();
                restart();
                d.dismiss();
            }));
        }

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(listView);
        int listH = Math.min(dp(64) * totalRows + dp(8), dp(430));
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, listH));

        View line = new View(this);
        line.setBackgroundColor(DIVIDER);
        box.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        TextView cancel = new TextView(this);
        cancel.setText("取消");
        cancel.setTextSize(16);
        cancel.setTextColor(ACCENT);
        cancel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        cancel.setGravity(Gravity.CENTER);
        cancel.setMinHeight(dp(54));
        cancel.setBackground(ripple);
        cancel.setOnClickListener(v -> d.dismiss());
        box.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        d.setContentView(box);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.45f;
            w.setAttributes(lp);
        }
        d.show();
        if (w != null) {
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(dp(560), Math.round(screenW * 0.62f));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private Drawable ripple() {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return getDrawable(tv.resourceId);
    }

    private LinearLayout appRow(String label, Drawable icon, boolean selected, Drawable ripple, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(58));
        r.setPadding(dp(14), dp(8), dp(14), dp(8));
        r.setBackground(ripple);
        r.setOnClickListener(l);
        if (icon != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(icon);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
            ilp.rightMargin = dp(14);
            r.addView(iv, ilp);
        } else {
            View ph = new View(this);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
            ilp.rightMargin = dp(14);
            r.addView(ph, ilp);
        }
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(16);
        t.setTextColor(selected ? ACCENT : TEXT);
        if (selected) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (selected) {
            TextView chk = new TextView(this);
            chk.setText("✓");
            chk.setTextSize(17);
            chk.setTextColor(ACCENT);
            chk.setTypeface(Typeface.DEFAULT_BOLD);
            r.addView(chk);
        }
        return r;
    }

    private void restart() {
        PenBridgeService.start(this);
        startService(new Intent(this, PenBridgeService.class).setAction("reconfigure"));
        if (status != null) status.setText("适配服务已启动，设置会实时生效。");
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r, p, g);
        if (r == 7) restart();
    }
}
