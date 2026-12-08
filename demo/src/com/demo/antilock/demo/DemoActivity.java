package com.demo.antilock.demo;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 锁机防护 · 演示版
 *
 * 一个普通的防锁机工具界面：扫描按钮 + 结果列表 + 每条三个动作键。
 * 唯一区别：列表数据固定为三条示例，不读取本机已安装应用，
 * 因此不申请任何权限，适合录屏演示与截图。
 */
public class DemoActivity extends Activity {

    private LinearLayout listBox;
    private TextView tvSummary;
    private boolean scanned = false;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable bg(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView tv(String t, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private Button btn(String t, int textColor, int fill) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(13);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setBackground(bg(fill, 8, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(72), dp(34));
        lp.rightMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F4F6FA"));
        root.setPadding(dp(14), dp(18), dp(14), dp(10));

        // ---------- 顶部 ----------
        TextView title = tv("锁机防护", 22f, Color.parseColor("#12253F"), true);
        root.addView(title);

        TextView sub = tv("检查谁在你屏幕上盖了一层", 13f, Color.parseColor("#6B7684"), false);
        sub.setPadding(0, dp(4), 0, dp(12));
        root.addView(sub);

        Button scan = new Button(this);
        scan.setText("开始扫描");
        scan.setTextSize(15);
        scan.setTextColor(Color.WHITE);
        scan.setAllCaps(false);
        scan.setBackground(bg(Color.parseColor("#D93B3B"), 10, 0));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(46));
        scan.setLayoutParams(slp);
        scan.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doScan(); }
        });
        root.addView(scan);

        tvSummary = tv("未扫描 ｜ 点击上方按钮", 12f, Color.parseColor("#8A94A3"), false);
        tvSummary.setPadding(0, dp(12), 0, dp(2));
        root.addView(tvSummary);

        // ---------- 列表 ----------
        ScrollView sc = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sc.addView(listBox);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        // ---------- 底部说明 ----------
        TextView foot = tv("演示版：列表为固定示例数据，不读取本机应用，未申请任何权限。",
                11f, Color.parseColor("#9AA3AE"), false);
        foot.setPadding(0, dp(8), 0, dp(2));
        root.addView(foot);

        setContentView(root);
    }

    private void doScan() {
        scanned = true;
        listBox.removeAllViews();

        String[][] data = {
            // 名称, 包名, 标签, 风险文案, 分数
            {"某远程协助", "com.sample.remote", "无障碍服务 · 悬浮窗 · 读设备信息 · 能装应用", "高危", "72"},
            {"某自动点击器", "com.sample.clicker", "无障碍服务 · 读设备信息 · 悬浮窗", "高危", "61"},
            {"某手机清理", "com.sample.cleaner", "无障碍服务 · 悬浮窗", "中风险", "38"}
        };

        for (String[] d : data) listBox.addView(row(d));

        tvSummary.setText("共 3 个 ｜ 高危 2 · 中风险 1 · 低风险 0");
    }

    private View row(final String[] d) {
        int score = Integer.parseInt(d[4]);
        String color = score >= 55 ? "#D93B3B" : (score >= 30 ? "#E08A1E" : "#8A94A3");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        box.setBackground(bg(Color.WHITE, 12, Color.parseColor(score >= 30 ? color : "#E3E7EE")));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.setLayoutParams(lp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = tv(d[0], 15f, Color.parseColor("#12253F"), true);
        name.setSingleLine(true);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView lv = tv(d[3], 12f, Color.parseColor(color), true);
        head.addView(lv);
        box.addView(head);

        TextView tags = tv(d[2], 12f, Color.parseColor("#6B7684"), false);
        tags.setPadding(0, dp(4), 0, dp(2));
        box.addView(tags);

        TextView pkg = tv(d[1], 11f, Color.parseColor("#9AA3AE"), false);
        pkg.setPadding(0, 0, 0, dp(8));
        box.addView(pkg);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        Button bKill = btn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
        Button bUn = btn("卸载", Color.parseColor("#12253F"), Color.parseColor("#EEF1F6"));
        Button bInfo = btn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        actions.addView(bKill);
        actions.addView(bUn);
        actions.addView(bInfo);
        box.addView(actions);

        bKill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Toast.makeText(DemoActivity.this, "演示版：此处会强停 " + d[0], Toast.LENGTH_SHORT).show();
            }
        });
        bUn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Toast.makeText(DemoActivity.this, "演示版：此处会调起系统卸载 " + d[0], Toast.LENGTH_SHORT).show();
            }
        });
        bInfo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Toast.makeText(DemoActivity.this, "演示版：此处会打开 " + d[1] + " 的应用详情", Toast.LENGTH_SHORT).show();
            }
        });

        return box;
    }
}