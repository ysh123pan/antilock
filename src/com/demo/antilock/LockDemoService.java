package com.demo.antilock;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 演示 + 护盾：
 *  - showDemo(accMode, fight)：两种锁机弹窗演示
 *  - showShield(fight)：护盾球 + 紧急面板，挂在 TYPE_ACCESSIBILITY_OVERLAY（比普通悬浮窗高一层）
 *  - fight=true 时每 0.4~0.5 秒 bringToFront + updateViewLayout，钉在最前，锁机窗口盖不住
 */
public class LockDemoService extends AccessibilityService {

    private static LockDemoService inst;

    /** 自动卸载：武装状态。点了「卸载」后由无障碍代点系统确认框 */
    private boolean uninstallArmed = false;
    private int uninstallClicks = 0;
    private long uninstallDeadline = 0L;
    private String lastClickKey = "";
    private long lastClickAt = 0L;

    private WindowManager wm;
    private View win;
    private WindowManager.LayoutParams wlp;
    private boolean fightTop = false;
    private Handler ui = new Handler(Looper.getMainLooper());
    private Runnable fightTask;

    public boolean demoAccMode = true;

    // 护盾
    private View shieldBall;
    private LinearLayout shieldPanel;
    private WindowManager.LayoutParams sblp;
    private WindowManager.LayoutParams splp;
    public boolean shieldOn = false;
    private Runnable shieldFight;

    public static LockDemoService get() { return inst; }
    public static boolean isConnected() { return inst != null; }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        inst = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override
    public void onDestroy() {
        inst = null;
        stopFight();
        hideDemo();
        hideShield();
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!uninstallArmed) return;
        try {
            if (event != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                ui.postDelayed(new Runnable() {
                    public void run() { autoClickOnce(); }
                }, 250L);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onInterrupt() {}

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable round(int color, int radius, int stroke, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke > 0) g.setStroke(dp(stroke), strokeColor);
        return g;
    }

    // ================= 演示弹窗 =================

    public void showDemo(boolean accMode, boolean fight) {
        hideDemo();
        if (wm == null) wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(round(Color.parseColor("#1B1F2A"), 0, 0, 0));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(24), dp(24), dp(24), dp(24));

        TextView icon = new TextView(this);
        icon.setText("🔒");
        icon.setTextSize(46f);
        icon.setGravity(Gravity.CENTER);
        col.addView(icon);

        TextView title = new TextView(this);
        title.setText("你的手机已被锁定");
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(14), 0, dp(8));
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText((accMode ? "弹窗方式：无障碍窗口（TYPE_ACCESSIBILITY_OVERLAY）" : "弹窗方式：普通悬浮窗（TYPE_APPLICATION_OVERLAY）")
                + "\n" + (fight ? "置顶模式：一直在抢最前" : "置顶模式：不抢")
                + "\n\n这是「锁机防护」的演示弹窗，不会扣钱、不会锁系统，点下面按钮立即解除。");
        sub.setTextSize(12f);
        sub.setTextColor(Color.parseColor("#B9C2CE"));
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);

        Button un = new Button(this);
        un.setText("解除（关闭演示）");
        un.setTextSize(14f);
        un.setTextColor(Color.WHITE);
        un.setAllCaps(false);
        un.setBackground(round(Color.parseColor("#D93B3B"), 12, 0, 0));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(dp(200), dp(44));
        ulp.topMargin = dp(22);
        col.addView(un, ulp);
        un.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stopFight();
                hideDemo();
            }
        });

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        int type = accMode ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;

        wlp = new WindowManager.LayoutParams(-1, -1, type,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        wlp.gravity = Gravity.TOP | Gravity.START;

        demoAccMode = accMode;
        win = root;
        try {
            wm.addView(win, wlp);
        } catch (Exception e) {
            win = null;
            Toast.makeText(this, "弹窗失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        fightTop = fight;
        if (fightTop) startFight();
    }

    private void startFight() {
        stopFight();
        fightTask = new Runnable() {
            private int tick = 0;
            public void run() {
                if (win == null) return;
                try {
                    win.bringToFront();
                    wm.updateViewLayout(win, wlp);
                } catch (Exception ignored) {}
                // ROOT 通道：光靠 bringToFront 只能压住同级窗口，
                // 每 2 秒再让 root 把本应用拉回前台一次，把遮挡它的 Activity 直接压到后面。
                tick++;
                if (tick % 5 == 0 && RootHelper.available()) {
                    try {
                        RootHelper.startSelf(getPackageName(), "com.demo.antilock.MainActivity");
                    } catch (Exception ignored) {}
                }
                ui.postDelayed(this, 400);
            }
        };
        ui.postDelayed(fightTask, 400);
    }

    private void stopFight() {
        if (fightTask != null) {
            ui.removeCallbacks(fightTask);
            fightTask = null;
        }
        fightTop = false;
    }

    public void hideDemo() {
        if (win != null && wm != null) {
            try { wm.removeView(win); } catch (Exception ignored) {}
            win = null;
        }
    }

    public boolean isDemoVisible() { return win != null; }

    // ================= 护盾球 + 紧急面板 =================

    public void showShield(boolean fight) {
        if (wm == null) wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (shieldBall != null) return;

        LinearLayout ball = new LinearLayout(this);
        ball.setGravity(Gravity.CENTER);
        TextView shield = new TextView(this);
        shield.setText("护");
        shield.setTextSize(18f);
        shield.setTextColor(Color.WHITE);
        shield.setTypeface(Typeface.DEFAULT_BOLD);
        shield.setGravity(Gravity.CENTER);
        shield.setBackground(round(Color.parseColor("#0E7C4A"), 28, 2, Color.WHITE));
        ball.addView(shield, new LinearLayout.LayoutParams(dp(56), dp(56)));

        sblp = new WindowManager.LayoutParams(dp(64), dp(64),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        sblp.gravity = Gravity.TOP | Gravity.START;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        sblp.x = sw - dp(76);
        sblp.y = (int) (sh * 0.55f);

        ball.setOnTouchListener(new View.OnTouchListener() {
            private float dx, dy;
            private int sx, sy;
            private boolean moved;

            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX();
                        dy = e.getRawY();
                        sx = sblp.x;
                        sy = sblp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int mx = (int) (e.getRawX() - dx);
                        int my = (int) (e.getRawY() - dy);
                        if (Math.abs(mx) > 12 || Math.abs(my) > 12) moved = true;
                        if (moved) {
                            sblp.x = sx + mx;
                            sblp.y = sy + my;
                            try { wm.updateViewLayout(shieldBall, sblp); } catch (Exception ignored) {}
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) toggleShieldPanel();
                        return true;
                }
                return false;
            }
        });

        shieldBall = ball;
        try {
            wm.addView(shieldBall, sblp);
        } catch (Exception e) {
            shieldBall = null;
            Toast.makeText(this, "护盾添加失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        shieldOn = true;
        if (fight) startShieldFight();
    }

    /** 搜索框聚焦时临时收起护盾，避免无障碍窗口盖住输入法 */
    private boolean shieldPaused = false;

    public void hideShieldTemporarily() {
        if (!shieldOn) return;
        shieldPaused = true;
        hideShield();
    }

    public void restoreShieldIfPaused() {
        if (!shieldPaused) return;
        shieldPaused = false;
        showShield(fightTop);
    }

    public void hideShield() {
        stopShieldFight();
        if (shieldPanel != null && wm != null) {
            try { wm.removeView(shieldPanel); } catch (Exception ignored) {}
            shieldPanel = null;
        }
        if (shieldBall != null && wm != null) {
            try { wm.removeView(shieldBall); } catch (Exception ignored) {}
            shieldBall = null;
        }
        shieldOn = false;
    }

    private void startShieldFight() {
        stopShieldFight();
        shieldFight = new Runnable() {
            public void run() {
                try {
                    if (shieldBall != null) {
                        shieldBall.bringToFront();
                        wm.updateViewLayout(shieldBall, sblp);
                    }
                    if (shieldPanel != null) {
                        shieldPanel.bringToFront();
                        wm.updateViewLayout(shieldPanel, splp);
                    }
                } catch (Exception ignored) {}
                ui.postDelayed(this, 500);
            }
        };
        ui.postDelayed(shieldFight, 500);
    }

    private void stopShieldFight() {
        if (shieldFight != null) {
            ui.removeCallbacks(shieldFight);
            shieldFight = null;
        }
    }

    private List<RiskScanner.Item> fullList = null;

    private void toggleShieldPanel() {
        if (shieldPanel != null) {
            hideShieldPanel();
            return;
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackground(round(Color.WHITE, 18, 1, Color.parseColor("#E3E7EE")));

        TextView title = new TextView(this);
        title.setText("屏幕被谁遮住了？");
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#12253F"));
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("全部应用都在这里，按风险从高到低排；上面的搜索框可直接找你认识的那个。卸载=弹系统确认并自动点掉。");
        sub.setTextSize(11f);
        sub.setTextColor(Color.parseColor("#6B7684"));
        sub.setPadding(0, dp(6), 0, dp(8));
        card.addView(sub);

        EditText search = new EditText(this);
        search.setHint("搜索应用名 / 包名");
        search.setSingleLine(true);
        search.setTextSize(12f);
        search.setTextColor(Color.parseColor("#12253F"));
        search.setHintTextColor(Color.parseColor("#9AA3AE"));
        search.setPadding(dp(10), dp(6), dp(10), dp(6));
        search.setBackground(round(Color.parseColor("#F2F4F8"), 10, 1, Color.parseColor("#E3E7EE")));
        card.addView(search, new LinearLayout.LayoutParams(-1, dp(40)));

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(0, dp(8), 0, 0);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(listBox);
        card.addView(sv, new LinearLayout.LayoutParams(-1, dp(330)));

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        Button bHome = smallBtn("回桌面", Color.WHITE, Color.parseColor("#0E7C4A"));
        Button bClose = smallBtn("收起", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        btns.addView(bHome, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(0, dp(38), 1f);
        m.leftMargin = dp(8);
        btns.addView(bClose, m);
        card.addView(btns);

        bHome.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_HOME);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        });
        bClose.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { hideShieldPanel(); }
        });

        splp = new WindowManager.LayoutParams(dp(320), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        splp.gravity = Gravity.CENTER;

        shieldPanel = card;
        try {
            wm.addView(shieldPanel, splp);
        } catch (Exception e) {
            shieldPanel = null;
            Toast.makeText(this, "面板弹出失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }

        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) {
                renderShieldList(listBox, String.valueOf(e));
            }
        });

        loadApps(listBox, search);
    }

    private void loadApps(final LinearLayout box, final EditText search) {
        TextView loading = new TextView(this);
        loading.setText("扫描中…");
        loading.setTextSize(12f);
        loading.setTextColor(Color.parseColor("#9AA3AE"));
        box.addView(loading);
        new Thread(new Runnable() {
            public void run() {
                final List<RiskScanner.Item> items;
                try { items = RiskScanner.scanAll(LockDemoService.this); }
                catch (Exception e) { return; }
                ui.post(new Runnable() {
                    public void run() {
                        fullList = items;
                        renderShieldList(box, String.valueOf(search.getText()));
                    }
                });
            }
        }).start();
    }

    /** 有搜索词 → 匹配的全部；没搜索词 → 风险最高的前 3 个 */
    private void renderShieldList(LinearLayout box, String query) {
        box.removeAllViews();
        if (shieldPanel == null) return;
        if (fullList == null) return;

        String q = query == null ? "" : query.trim().toLowerCase();
        int shown = 0;

        for (RiskScanner.Item it : fullList) {
            if (it.system) continue;
            if (q.length() > 0) {
                String label = it.label == null ? "" : it.label.toLowerCase();
                if (!label.contains(q) && !it.pkg.toLowerCase().contains(q)) continue;
            }
            shown++;
            box.addView(shieldRow(it));
        }
        if (shown == 0) {
            TextView ok = new TextView(this);
            ok.setText(fullList.isEmpty() ? "没读到应用列表。" : ("没有匹配 \"" + query + "\" 的应用。"));
            ok.setTextSize(12f);
            ok.setTextColor(Color.parseColor("#9AA3AE"));
            box.addView(ok);
        }
    }

    private View shieldRow(final RiskScanner.Item it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        LinearLayout line1 = new LinearLayout(this);
        line1.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText(it.label);
        name.setTextSize(13f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Color.parseColor("#12253F"));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        line1.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView risk = new TextView(this);
        risk.setText(it.score >= 55 ? "高危" : (it.score >= 30 ? "中风险" : "低风险"));
        risk.setTextSize(10f);
        risk.setTextColor(it.score >= 55 ? Color.parseColor("#D93B3B") : (it.score >= 30 ? Color.parseColor("#E08A1E") : Color.parseColor("#9AA3AE")));
        line1.addView(risk);
        row.addView(line1);

        TextView tag = new TextView(this);
        tag.setText(join(it.tags) + " · " + it.pkg);
        tag.setTextSize(10f);
        tag.setTextColor(Color.parseColor("#6B7684"));
        tag.setPadding(0, dp(2), 0, dp(6));
        row.addView(tag);

        LinearLayout acts = new LinearLayout(this);
        Button kill = smallBtn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
        Button un = smallBtn("卸载", Color.WHITE, Color.parseColor("#D93B3B"));
        Button det = smallBtn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));

        acts.addView(kill, new LinearLayout.LayoutParams(dp(60), dp(30)));
        LinearLayout.LayoutParams um = new LinearLayout.LayoutParams(dp(60), dp(30));
        um.leftMargin = dp(6);
        acts.addView(un, um);
        LinearLayout.LayoutParams dm = new LinearLayout.LayoutParams(dp(60), dp(30));
        dm.leftMargin = dp(6);
        acts.addView(det, dm);
        row.addView(acts);

        kill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                    am.killBackgroundProcesses(it.pkg);
                    Toast.makeText(LockDemoService.this, "已强停：" + it.label, Toast.LENGTH_SHORT).show();
                } catch (Exception ignored) {}
            }
        });
        un.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { autoUninstall(it.pkg, it.label); }
        });
        det.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + it.pkg));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        });
        return row;
    }


    // ================= 贴卡结果 · 全屏悬浮窗（返回键关不掉） =================

    private View resultView;

    /** 贴卡后直接盖一层全屏悬浮窗，只有点「收起」才能关 */
    public void showResultOverlay(java.util.List<RiskScanner.Item> list) {
        hideResultOverlay();
        if (wm == null) wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) return;

        java.util.List<RiskScanner.Item> items = list == null
                ? new java.util.ArrayList<RiskScanner.Item>() : list;
        int hi = 0, mid = 0;
        for (RiskScanner.Item it : items) {
            if (it.score >= 55) hi++;
            else if (it.score >= 30) mid++;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B0F14"));
        root.setPadding(dp(18), dp(40), dp(18), dp(20));

        TextView kicker = new TextView(this);
        kicker.setText("NFC TRIGGERED · 贴卡完成");
        kicker.setTextSize(11f);
        kicker.setTextColor(Color.parseColor("#00F5A0"));
        kicker.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(kicker);

        TextView title = new TextView(this);
        title.setText("屏幕上被谁盖了一层");
        title.setTextSize(24f);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(8), 0, 0);
        root.addView(title);

        TextView sum = new TextView(this);
        sum.setText("共 " + items.size() + " 个 ｜ 高危 " + hi + " · 中风险 " + mid);
        sum.setTextSize(13f);
        sum.setTextColor(Color.parseColor("#8A94A3"));
        sum.setPadding(0, dp(6), 0, dp(10));
        root.addView(sum);

        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("没发现具备锁机能力的应用。");
            none.setTextSize(15f);
            none.setTextColor(Color.parseColor("#8A94A3"));
            box.addView(none);
        }
        for (RiskScanner.Item it : items) box.addView(resultRow(it));
        sc.addView(box);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        Button close = new Button(this);
        close.setText("收起（返回键无效）");
        close.setTextSize(15f);
        close.setTextColor(Color.parseColor("#E8F0F8"));
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(Color.parseColor("#16202B"));
        cbg.setCornerRadius(dp(10));
        close.setBackground(cbg);
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { hideResultOverlay(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(52));
        clp.topMargin = dp(10);
        root.addView(close, clp);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                // 不加 FLAG_NOT_FOCUSABLE 之外还要保证按键不派发给它 → 返回键自然关不掉
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        try {
            wm.addView(root, lp);
            resultView = root;
        } catch (Exception e) {
            Toast.makeText(this, "悬浮窗开不出来：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void hideResultOverlay() {
        if (resultView != null && wm != null) {
            try { wm.removeView(resultView); } catch (Exception ignored) {}
        }
        resultView = null;
    }

    private View resultRow(final RiskScanner.Item it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        int color = it.score >= 55 ? 0xFFD93B3B : (it.score >= 30 ? 0xFFE08A1E : 0xFF8A94A3);
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(Color.WHITE);
        bgd.setCornerRadius(dp(12));
        bgd.setStroke(dp(1), it.score >= 30 ? color : 0xFFE3E7EE);
        box.setBackground(bgd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.setLayoutParams(lp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(it.label + (it.system ? "（系统）" : ""));
        name.setTextSize(15f);
        name.setTextColor(Color.parseColor("#12253F"));
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView score = new TextView(this);
        score.setText(it.score >= 55 ? "高危" : (it.score >= 30 ? "中风险" : "低风险"));
        score.setTextSize(12f);
        score.setTextColor(color);
        score.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(score);
        box.addView(head);

        TextView pkg = new TextView(this);
        pkg.setText(it.pkg);
        pkg.setTextSize(11f);
        pkg.setTextColor(Color.parseColor("#9AA3AE"));
        pkg.setPadding(0, dp(4), 0, dp(8));
        box.addView(pkg);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button bKill = smallBtn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
        Button bUn = smallBtn("卸载", Color.parseColor("#12253F"), Color.parseColor("#EEF1F6"));
        Button bInfo = smallBtn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        LinearLayout.LayoutParams am = new LinearLayout.LayoutParams(dp(72), dp(34));
        am.rightMargin = dp(8);
        actions.addView(bKill, am);
        LinearLayout.LayoutParams am2 = new LinearLayout.LayoutParams(dp(72), dp(34));
        am2.rightMargin = dp(8);
        actions.addView(bUn, am2);
        actions.addView(bInfo);
        box.addView(actions);

        bKill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    am.killBackgroundProcesses(it.pkg);
                    Toast.makeText(LockDemoService.this, "已请求强停：" + it.label, Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(LockDemoService.this, "强停失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
        bUn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                hideResultOverlay();   // 先把这层收了，否则挡住系统页面
                autoUninstall(it.pkg, it.label);
            }
        });
        bInfo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + it.pkg));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        });
        return box;
    }

    /** 自动卸载：先进「应用详情」页，再让无障碍点页面里那个「卸载」，最后点确认框 */
    public void autoUninstall(final String pkg, final String label) {
        uninstallArmed = true;
        uninstallClicks = 0;
        lastClickKey = "";
        lastClickAt = 0L;
        uninstallDeadline = System.currentTimeMillis() + 22000L;

        // 护盾球会挡在系统页面上，先收起来，等流程走完再放回去
        boolean hadShield = shieldingNow();
        if (hadShield) hideShieldTemporarily();

        // PackageInstaller 在国产 ROM 上经常发不出去，直接走详情页最稳：
        // 详情页里的「卸载」是系统界面上的真按钮，无障碍点得到。
        boolean fired = false;
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            fired = true;
        } catch (Exception ignored) {}

        if (!fired) {
            try {
                Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                fired = true;
            } catch (Exception e) {
                uninstallArmed = false;
                Toast.makeText(this, "打不开应用详情页：" + e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
        }

        Toast.makeText(this, "正在卸载：" + label + "\n（详情页 → 卸载 → 确认，全程自动）", Toast.LENGTH_LONG).show();

        // 每 0.4 秒试一次，覆盖「详情页卸载 → 确认框 → 再确定」的多级流程
        for (int k = 0; k < 54; k++) {
            ui.postDelayed(new Runnable() {
                public void run() { autoClickOnce(); }
            }, 600L + k * 400L);
        }
        if (hadShield) {
            ui.postDelayed(new Runnable() {
                public void run() { restoreShieldIfPaused(); }
            }, 23000L);
        }
    }

    private boolean shieldingNow() {
        return shieldBall != null;
    }

    /** 仅在系统卸载界面上代点，避免误触别的窗口 */
    private void autoClickOnce() {
        if (!uninstallArmed) return;
        if (System.currentTimeMillis() > uninstallDeadline) { uninstallArmed = false; return; }
        if (uninstallClicks >= 4) { uninstallArmed = false; return; }

        try {
            android.view.accessibility.AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return;
            String pkgName = root.getPackageName() == null ? "" : root.getPackageName().toString();
            if (!isInstallerWindow(pkgName)) return;

            // 同一个窗口 1.5 秒内不重复点，避免把同一个按钮点两次
            String key = pkgName + "/" + root.getWindowId();
            long now = System.currentTimeMillis();
            if (key.equals(lastClickKey) && now - lastClickAt < 1500L) return;

            String[] words = {"卸载", "卸载应用", "确定", "OK", "继续卸载", "仍要卸载", "立即卸载"};
            if (clickByText(root, words, 0)) {
                uninstallClicks++;
                lastClickKey = key;
                lastClickAt = now;
                if (uninstallClicks >= 4) uninstallArmed = false;
            }
            // 关键：这里以前「点过一次没找到按钮就收手」，导致
            // 详情页点完、系统确认框还没弹出来的那 0.4 秒里就解除武装，
            // 确认框弹出来时已经没人点了。现在一直等到超时或点满 4 次。
        } catch (Exception ignored) {}
    }

    private boolean isInstallerWindow(String p) {
        if (p == null || p.isEmpty()) return false;
        String lp = p.toLowerCase();
        return lp.contains("packageinstaller") || lp.equals("android")
                || lp.contains("installer") || lp.contains("settings")
                || lp.contains("securitycenter") || lp.contains("security");
    }

    /** 在当前窗口里找卸载确认按钮并点它 */
    private void clickUninstallDialog() {
        try {
            android.view.accessibility.AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return;
            if (clickByText(root, new String[]{"卸载", "确定", "OK", "继续卸载"}, 0)) {
                Toast.makeText(this, "已点击卸载确认", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ignored) {}
    }

    private boolean clickByText(android.view.accessibility.AccessibilityNodeInfo node, String[] texts, int depth) {
        if (node == null || depth > 12) return false;
        CharSequence txt = node.getText();
        CharSequence desc = node.getContentDescription();
        String s = (txt == null ? "" : txt.toString()).trim();
        String ds = (desc == null ? "" : desc.toString()).trim();
        for (String t : texts) {
            if (s.equals(t) || ds.equals(t)) {
                if (node.isClickable()) {
                    node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
                    return true;
                }
                android.view.accessibility.AccessibilityNodeInfo parent = node.getParent();
                if (parent != null && parent.isClickable()) {
                    parent.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
                    return true;
                }
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (clickByText(node.getChild(i), texts, depth + 1)) return true;
        }
        return false;
    }

    private void hideShieldPanel() {
        if (shieldPanel != null && wm != null) {
            try { wm.removeView(shieldPanel); } catch (Exception ignored) {}
            shieldPanel = null;
        }
    }

    private Button smallBtn(String t, int color, int bgColor) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(12f);
        b.setTextColor(color);
        b.setAllCaps(false);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(round(bgColor, 10, 0, 0));
        return b;
    }

    private String join(List<String> tags) {
        StringBuilder sb = new StringBuilder();
        for (String t : tags) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(t);
        }
        return sb.toString();
    }
}
