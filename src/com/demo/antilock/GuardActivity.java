package com.demo.antilock;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 系统级保护页（ROOT 通道）。
 *
 * 为什么用 Activity 而不是悬浮窗：
 *   应用层悬浮窗最高只到 TYPE_ACCESSIBILITY_OVERLAY，压不住系统对话框、输入法、
 *   以及零散的高层窗口。而一个处于前台的 Activity，天然盖在所有应用悬浮窗之上。
 *   所以 root 下的"强制置顶"不是把窗口调高，而是把自己这个页面反复提到前台，
 *   并且把挡路的进程直接 force-stop 掉。
 *
 * 边界：这里只允许"夺回自己的屏幕"，页面永远留一个显眼的退出按钮，
 * 返回键也可以退出，不做任何锁机动作——协议 4.6(e)。
 */
public class GuardActivity extends Activity {

    private volatile boolean running = true;
    private Thread loop;
    private TextView tvTop;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawableResource(android.R.color.black);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#05070B"));
        root.setPadding(dp(28), dp(40), dp(28), dp(40));

        TextView kick = tv("ROOT · SYSTEM GUARD", 13f, "#3DDCFF", true);
        kick.setLetterSpacing(0.2f);
        root.addView(kick);

        TextView h = tv("屏幕保护中", 30f, "#E8F0F8", true);
        h.setPadding(0, dp(14), 0, 0);
        root.addView(h);

        TextView d = tv("这个页面在前台，第三方悬浮窗、无障碍遮罩都被压到下层。\n"
                + "如果还有东西盖上来，root 会立刻把这个页面重新提到前台，把它压回下层。", 14f, "#8A96A6", false);
        d.setGravity(Gravity.CENTER);
        d.setPadding(0, dp(12), 0, dp(20));
        root.addView(d);

        tvTop = tv("正在读取当前顶层应用…", 12f, "#00F5A0", false);
        tvTop.setGravity(Gravity.CENTER);
        tvTop.setPadding(dp(12), dp(10), dp(12), dp(10));
        root.addView(tvTop);

        Button exit = new Button(this);
        exit.setText("退出保护");
        exit.setTextSize(16f);
        exit.setTextColor(Color.WHITE);
        exit.setAllCaps(false);
        exit.setBackgroundColor(Color.parseColor("#D93B3B"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.topMargin = dp(26);
        root.addView(exit, lp);
        exit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                running = false;
                finish();
            }
        });

        setContentView(root);

        final String me = getPackageName();
        loop = new Thread(new Runnable() {
            public void run() {
                while (running) {
                    try {
                        String top = RootHelper.topPackage();
                        if (!top.isEmpty() && !top.startsWith(me)) {
                            // 有人在上面：只把自己提回前台，不去杀谁。
                            // 保护页是来"掀开"的，不是来攻击的——误杀系统组件后果很严重。
                            RootHelper.startSelf(me, GuardActivity.class.getName());
                        }
                        final String show = top.isEmpty() ? "当前顶层：读取失败" : "当前顶层：" + top;
                        runOnUiThread(new Runnable() {
                            public void run() {
                                if (tvTop != null) tvTop.setText(show);
                            }
                        });
                        Thread.sleep(2000L);
                    } catch (Exception e) {
                        try { Thread.sleep(2000L); } catch (Exception ignored) {}
                    }
                }
            }
        });
        loop.setDaemon(true);
        loop.start();
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }

    private TextView tv(String text, float sp, String color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color));
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
