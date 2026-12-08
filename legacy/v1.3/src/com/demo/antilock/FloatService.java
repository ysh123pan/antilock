package com.demo.antilock;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** 右下角小窗：点一下弹出「你是否被锁机了」面板 */
public class FloatService extends Service {

    public static volatile boolean isRunning = false;

    private WindowManager wm;
    private View bubble;
    private View panel;
    private WindowManager.LayoutParams bubbleLp;
    private WindowManager.LayoutParams panelLp;
    private Handler ui = new Handler(Looper.getMainLooper());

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

    private WindowManager.LayoutParams lp(int type, int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, type, flags,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    private int overlayType() {
        if (Build.VERSION.SDK_INT >= 26) return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private boolean canOverlay() {
        if (Build.VERSION.SDK_INT >= 23) return Settings.canDrawOverlays(this);
        return true;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundCompat();
        if (!canOverlay()) {
            Toast.makeText(this, "没有悬浮窗权限，小窗开不起来", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        showBubble();
        isRunning = true;
    }

    private void startForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                NotificationChannel ch = new NotificationChannel("antilock", "锁机防护", NotificationManager.IMPORTANCE_LOW);
                nm.createNotificationChannel(ch);
            }
            PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, "antilock");
            else b = new Notification.Builder(this);
            b.setContentTitle("锁机防护运行中")
                    .setContentText("右下角小窗已就位，点一下就能查")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentIntent(pi)
                    .setOngoing(true);
            startForeground(11, b.build());
        } catch (Exception ignored) {}
    }

    private void showBubble() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);

        TextView shield = new TextView(this);
        shield.setText("防");
        shield.setTextSize(18f);
        shield.setTextColor(Color.WHITE);
        shield.setTypeface(Typeface.DEFAULT_BOLD);
        shield.setGravity(Gravity.CENTER);
        shield.setBackground(round(Color.parseColor("#D93B3B"), 28, 2, Color.parseColor("#FFFFFF")));
        box.addView(shield, new LinearLayout.LayoutParams(dp(56), dp(56)));

        bubbleLp = lp(overlayType(), dp(64), dp(64),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        bubbleLp.x = sw - dp(76);
        bubbleLp.y = (int) (sh * 0.62f);

        box.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private int startX, startY;
            private boolean moved;

            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = bubbleLp.x;
                        startY = bubbleLp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - downX);
                        int dy = (int) (e.getRawY() - downY);
                        if (Math.abs(dx) > 12 || Math.abs(dy) > 12) moved = true;
                        if (moved) {
                            bubbleLp.x = startX + dx;
                            bubbleLp.y = startY + dy;
                            try { wm.updateViewLayout(bubble, bubbleLp); } catch (Exception ignored) {}
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) togglePanel();
                        return true;
                }
                return false;
            }
        });

        bubble = box;
        try { wm.addView(bubble, bubbleLp); } catch (Exception e) {
            Toast.makeText(this, "小窗添加失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void togglePanel() {
        if (panel != null) {
            hidePanel();
            return;
        }
        if (!canOverlay()) {
            Toast.makeText(this, "悬浮窗权限被关了，小窗用不了", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackground(round(Color.WHITE, 16, 1, Color.parseColor("#E3E7EE")));

        TextView title = new TextView(this);
        title.setText("你是否被锁机了？");
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#12253F"));
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("手机卡住、乱弹窗、退不出去 → 点「立即扫描」，看谁在搞事。");
        sub.setTextSize(12f);
        sub.setTextColor(Color.parseColor("#6B7684"));
        sub.setPadding(0, dp(6), 0, dp(10));
        card.addView(sub);

        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(listBox);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(10), 0, 0);

        Button bScan = smallBtn("立即扫描", Color.WHITE, Color.parseColor("#D93B3B"));
        Button bHome = smallBtn("回桌面", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        Button bClose = smallBtn("关小窗", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));

        btns.addView(bScan, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, dp(38), 1f);
        m1.leftMargin = dp(8);
        btns.addView(bHome, m1);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, dp(38), 1f);
        m2.leftMargin = dp(8);
        btns.addView(bClose, m2);
        card.addView(btns);

        bScan.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { scanInline(listBox); }
        });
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
            public void onClick(View v) {
                hidePanel();
                stopSelf();
            }
        });

        panelLp = lp(overlayType(), dp(300), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        panelLp.gravity = Gravity.CENTER;
        panelLp.x = 0;
        panelLp.y = 0;

        panel = card;
        try { wm.addView(panel, panelLp); } catch (Exception e) {
            panel = null;
            Toast.makeText(this, "面板弹出失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }
        scanInline(listBox);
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

    private void hidePanel() {
        if (panel != null) {
            try { wm.removeView(panel); } catch (Exception ignored) {}
            panel = null;
        }
    }

    private void scanInline(final LinearLayout box) {
        box.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("扫描中…");
        loading.setTextSize(12f);
        loading.setTextColor(Color.parseColor("#9AA3AE"));
        box.addView(loading);

        new Thread(new Runnable() {
            public void run() {
                final List<RiskScanner.Item> items;
                try {
                    items = RiskScanner.scan(FloatService.this);
                } catch (Exception e) {
                    return;
                }
                ui.post(new Runnable() {
                    public void run() {
                        fillList(box, items);
                    }
                });
            }
        }).start();
    }

    private void fillList(LinearLayout box, List<RiskScanner.Item> items) {
        box.removeAllViews();
        if (panel == null) return;
        int shown = 0;
        for (RiskScanner.Item it : items) {
            if (it.system) continue;
            if (shown >= 4) break;
            shown++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText(it.label);
            name.setTextSize(13f);
            name.setTextColor(Color.parseColor("#12253F"));
            name.setTypeface(Typeface.DEFAULT_BOLD);
            col.addView(name);
            TextView tags = new TextView(this);
            tags.setText(join(it.tags));
            tags.setTextSize(10f);
            tags.setTextColor(it.score >= 30 ? Color.parseColor("#D93B3B") : Color.parseColor("#9AA3AE"));
            col.addView(tags);

            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

            Button kill = smallBtn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
            final String pkg = it.pkg;
            final String label = it.label;
            kill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { kill(pkg, label); }
            });
            row.addView(kill, new LinearLayout.LayoutParams(dp(58), dp(30)));

            Button det = smallBtn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
            det.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    try {
                        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception ignored) {}
                }
            });
            LinearLayout.LayoutParams dm = new LinearLayout.LayoutParams(dp(58), dp(30));
            dm.leftMargin = dp(6);
            row.addView(det, dm);

            box.addView(row);
        }
        if (shown == 0) {
            TextView ok = new TextView(this);
            ok.setText("没发现明显可疑的应用。");
            ok.setTextSize(12f);
            ok.setTextColor(Color.parseColor("#2E7D32"));
            box.addView(ok);
        }
    }

    private String join(List<String> tags) {
        StringBuilder sb = new StringBuilder();
        for (String t : tags) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(t);
        }
        return sb.toString();
    }

    private void kill(String pkg, String label) {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            am.killBackgroundProcesses(pkg);
            Toast.makeText(this, "已强停：" + label, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "强停失败", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        hidePanel();
        if (bubble != null) {
            try { wm.removeView(bubble); } catch (Exception ignored) {}
            bubble = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
