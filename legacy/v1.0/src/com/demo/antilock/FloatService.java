package com.demo.antilock;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.demo.antilock.RiskScanner;
import java.util.List;

/* loaded from: classes.dex */
public class FloatService extends Service {
    public static volatile boolean isRunning = false;
    private View bubble;
    private WindowManager.LayoutParams bubbleLp;
    private View panel;
    private WindowManager.LayoutParams panelLp;
    private Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;

    private int dp(int i) {
        return (int) TypedValue.applyDimension(1, i, getResources().getDisplayMetrics());
    }

    private GradientDrawable round(int i, int i2, int i3, int i4) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        if (i3 > 0) {
            gradientDrawable.setStroke(dp(i3), i4);
        }
        return gradientDrawable;
    }

    private WindowManager.LayoutParams lp(int i, int i2, int i3, int i4) {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams(i2, i3, i, i4, -3);
        layoutParams.gravity = 8388659;
        return layoutParams;
    }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= 26 ? 2038 : 2002;
    }

    private boolean canOverlay() {
        if (Build.VERSION.SDK_INT >= 23) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        startForegroundCompat();
        if (!canOverlay()) {
            Toast.makeText(this, "没有悬浮窗权限，小窗开不起来", 1).show();
            stopSelf();
        } else {
            this.wm = (WindowManager) getSystemService("window");
            showBubble();
            isRunning = true;
        }
    }

    private void startForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                ((NotificationManager) getSystemService("notification")).createNotificationChannel(new NotificationChannel("antilock", "锁机防护", 2));
            }
            PendingIntent activity = PendingIntent.getActivity(this, 0, new Intent(this, (Class<?>) MainActivity.class), 134217728);
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "antilock") : new Notification.Builder(this);
            builder.setContentTitle("锁机防护运行中").setContentText("右下角小窗已就位，点一下就能查").setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentIntent(activity).setOngoing(true);
            startForeground(11, builder.build());
        } catch (Exception e) {
        }
    }

    private void showBubble() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setGravity(17);
        TextView textView = new TextView(this);
        textView.setText("防");
        textView.setTextSize(18.0f);
        textView.setTextColor(-1);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setGravity(17);
        textView.setBackground(round(Color.parseColor("#D93B3B"), 28, 2, Color.parseColor("#FFFFFF")));
        linearLayout.addView(textView, new LinearLayout.LayoutParams(dp(56), dp(56)));
        this.bubbleLp = lp(overlayType(), dp(64), dp(64), 520);
        int i = getResources().getDisplayMetrics().widthPixels;
        int i2 = getResources().getDisplayMetrics().heightPixels;
        this.bubbleLp.x = i - dp(76);
        this.bubbleLp.y = (int) (i2 * 0.62f);
        linearLayout.setOnTouchListener(new View.OnTouchListener() { // from class: com.demo.antilock.FloatService.1
            private float downX;
            private float downY;
            private boolean moved;
            private int startX;
            private int startY;

            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent motionEvent) {
                switch (motionEvent.getAction()) {
                    case 0:
                        this.downX = motionEvent.getRawX();
                        this.downY = motionEvent.getRawY();
                        this.startX = FloatService.this.bubbleLp.x;
                        this.startY = FloatService.this.bubbleLp.y;
                        this.moved = false;
                        return true;
                    case 1:
                        if (!this.moved) {
                            FloatService.this.togglePanel();
                        }
                        return true;
                    case 2:
                        int rawX = (int) (motionEvent.getRawX() - this.downX);
                        int rawY = (int) (motionEvent.getRawY() - this.downY);
                        if (Math.abs(rawX) > 12 || Math.abs(rawY) > 12) {
                            this.moved = true;
                        }
                        if (this.moved) {
                            FloatService.this.bubbleLp.x = this.startX + rawX;
                            FloatService.this.bubbleLp.y = this.startY + rawY;
                            try {
                                FloatService.this.wm.updateViewLayout(FloatService.this.bubble, FloatService.this.bubbleLp);
                            } catch (Exception e) {
                            }
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        this.bubble = linearLayout;
        try {
            this.wm.addView(linearLayout, this.bubbleLp);
        } catch (Exception e) {
            Toast.makeText(this, "小窗添加失败：" + e.getMessage(), 0).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void togglePanel() {
        if (this.panel != null) {
            hidePanel();
            return;
        }
        if (!canOverlay()) {
            Toast.makeText(this, "悬浮窗权限被关了，小窗用不了", 0).show();
            return;
        }
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(16), dp(16), dp(16), dp(14));
        linearLayout.setBackground(round(-1, 16, 1, Color.parseColor("#E3E7EE")));
        TextView textView = new TextView(this);
        textView.setText("你是否被锁机了？");
        textView.setTextSize(17.0f);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setTextColor(Color.parseColor("#12253F"));
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText("手机卡住、乱弹窗、退不出去 → 点「立即扫描」，看谁在搞事。");
        textView2.setTextSize(12.0f);
        textView2.setTextColor(Color.parseColor("#6B7684"));
        textView2.setPadding(0, dp(6), 0, dp(10));
        linearLayout.addView(textView2);
        final LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(0, dp(10), 0, 0);
        Button smallBtn = smallBtn("立即扫描", -1, Color.parseColor("#D93B3B"));
        Button smallBtn2 = smallBtn("回桌面", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        Button smallBtn3 = smallBtn("关小窗", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        linearLayout3.addView(smallBtn, new LinearLayout.LayoutParams(0, dp(38), 1.0f));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        layoutParams.leftMargin = dp(8);
        linearLayout3.addView(smallBtn2, layoutParams);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        layoutParams2.leftMargin = dp(8);
        linearLayout3.addView(smallBtn3, layoutParams2);
        linearLayout.addView(linearLayout3);
        smallBtn.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.FloatService.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FloatService.this.scanInline(linearLayout2);
            }
        });
        smallBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.FloatService.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                try {
                    Intent intent = new Intent("android.intent.action.MAIN");
                    intent.addCategory("android.intent.category.HOME");
                    intent.addFlags(268435456);
                    FloatService.this.startActivity(intent);
                } catch (Exception e) {
                }
            }
        });
        smallBtn3.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.FloatService.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                FloatService.this.hidePanel();
                FloatService.this.stopSelf();
            }
        });
        WindowManager.LayoutParams lp = lp(overlayType(), dp(300), -2, 8);
        this.panelLp = lp;
        lp.gravity = 17;
        this.panelLp.x = 0;
        this.panelLp.y = 0;
        this.panel = linearLayout;
        try {
            this.wm.addView(linearLayout, this.panelLp);
            scanInline(linearLayout2);
        } catch (Exception e) {
            this.panel = null;
            Toast.makeText(this, "面板弹出失败：" + e.getMessage(), 0).show();
        }
    }

    private Button smallBtn(String str, int i, int i2) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(12.0f);
        button.setTextColor(i);
        button.setAllCaps(false);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(round(i2, 10, 0, 0));
        return button;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void hidePanel() {
        View view = this.panel;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception e) {
            }
            this.panel = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void scanInline(final LinearLayout linearLayout) {
        linearLayout.removeAllViews();
        TextView textView = new TextView(this);
        textView.setText("扫描中…");
        textView.setTextSize(12.0f);
        textView.setTextColor(Color.parseColor("#9AA3AE"));
        linearLayout.addView(textView);
        new Thread(new Runnable() { // from class: com.demo.antilock.FloatService.5
            @Override // java.lang.Runnable
            public void run() {
                try {
                    final List<RiskScanner.Item> scan = RiskScanner.scan(FloatService.this);
                    FloatService.this.ui.post(new Runnable() { // from class: com.demo.antilock.FloatService.5.1
                        @Override // java.lang.Runnable
                        public void run() {
                            FloatService.this.fillList(linearLayout, scan);
                        }
                    });
                } catch (Exception e) {
                }
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void fillList(LinearLayout linearLayout, List<RiskScanner.Item> list) {
        linearLayout.removeAllViews();
        if (this.panel == null) {
            return;
        }
        int i = 0;
        for (RiskScanner.Item item : list) {
            if (!item.system) {
                if (i >= 4) {
                    break;
                }
                i++;
                LinearLayout linearLayout2 = new LinearLayout(this);
                linearLayout2.setOrientation(0);
                linearLayout2.setGravity(16);
                linearLayout2.setPadding(0, dp(6), 0, dp(6));
                LinearLayout linearLayout3 = new LinearLayout(this);
                linearLayout3.setOrientation(1);
                TextView textView = new TextView(this);
                textView.setText(item.label);
                textView.setTextSize(13.0f);
                textView.setTextColor(Color.parseColor("#12253F"));
                textView.setTypeface(Typeface.DEFAULT_BOLD);
                linearLayout3.addView(textView);
                TextView textView2 = new TextView(this);
                textView2.setText(join(item.tags));
                textView2.setTextSize(10.0f);
                textView2.setTextColor(item.score >= 30 ? Color.parseColor("#D93B3B") : Color.parseColor("#9AA3AE"));
                linearLayout3.addView(textView2);
                linearLayout2.addView(linearLayout3, new LinearLayout.LayoutParams(0, -2, 1.0f));
                Button smallBtn = smallBtn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
                final String str = item.pkg;
                final String str2 = item.label;
                smallBtn.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.FloatService.6
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        FloatService.this.kill(str, str2);
                    }
                });
                linearLayout2.addView(smallBtn, new LinearLayout.LayoutParams(dp(58), dp(30)));
                Button smallBtn2 = smallBtn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
                smallBtn2.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.FloatService.7
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        try {
                            Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + str));
                            intent.addFlags(268435456);
                            FloatService.this.startActivity(intent);
                        } catch (Exception e) {
                        }
                    }
                });
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dp(58), dp(30));
                layoutParams.leftMargin = dp(6);
                linearLayout2.addView(smallBtn2, layoutParams);
                linearLayout.addView(linearLayout2);
            }
        }
        if (i == 0) {
            TextView textView3 = new TextView(this);
            textView3.setText("没发现明显可疑的应用。");
            textView3.setTextSize(12.0f);
            textView3.setTextColor(Color.parseColor("#2E7D32"));
            linearLayout.addView(textView3);
        }
    }

    private String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String str : list) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(str);
        }
        return sb.toString();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void kill(String str, String str2) {
        try {
            ((ActivityManager) getSystemService("activity")).killBackgroundProcesses(str);
            Toast.makeText(this, "已强停：" + str2, 0).show();
        } catch (Exception e) {
            Toast.makeText(this, "强停失败", 0).show();
        }
    }

    @Override // android.app.Service
    public void onDestroy() {
        isRunning = false;
        hidePanel();
        View view = this.bubble;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception e) {
            }
            this.bubble = null;
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }
}
