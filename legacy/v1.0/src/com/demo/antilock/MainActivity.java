package com.demo.antilock;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.demo.antilock.RiskScanner;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    static final String MARK_URI = "antilock://check";
    private Button btnFloat;
    private LinearLayout listBox;
    private NfcAdapter nfcAdapter;
    private PendingIntent nfcPending;
    private boolean pendingWrite = false;
    private TextView tvSummary;

    private int dp(int i) {
        return (int) TypedValue.applyDimension(1, i, getResources().getDisplayMetrics());
    }

    private GradientDrawable bg(int i, int i2, int i3) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        if (i3 != 0) {
            gradientDrawable.setStroke(dp(1), i3);
        }
        return gradientDrawable;
    }

    private TextView tv(String str, float f, int i, boolean z) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(f);
        textView.setTextColor(i);
        if (z) {
            textView.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return textView;
    }

    private Button btn(String str, int i, int i2) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(13.0f);
        button.setTextColor(i);
        button.setAllCaps(false);
        button.setPadding(dp(12), dp(4), dp(12), dp(4));
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setBackground(bg(i2, 10, 0));
        return button;
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#F5F6F8"));
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(18), dp(28), dp(18), dp(28));
        scrollView.addView(linearLayout, new ViewGroup.LayoutParams(-1, -2));
        linearLayout.addView(tv("锁机防护", 26.0f, Color.parseColor("#12253F"), true));
        TextView tv = tv("扫一遍：谁有设备管理员、谁开了无障碍、谁能盖悬浮窗。看清了再动手。", 13.0f, Color.parseColor("#6B7684"), false);
        tv.setPadding(0, dp(6), 0, dp(16));
        linearLayout.addView(tv);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setPadding(dp(14), dp(14), dp(14), dp(14));
        linearLayout2.setBackground(bg(-1, 14, Color.parseColor("#E3E7EE")));
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(-1, -2));
        linearLayout2.addView(tv("右下角小窗", 15.0f, Color.parseColor("#12253F"), true));
        TextView tv2 = tv("开启后屏幕右下角会出现一个圆形小窗，点一下就看到「你是否被锁机了」面板。", 12.0f, Color.parseColor("#6B7684"), false);
        tv2.setPadding(0, dp(6), 0, dp(10));
        linearLayout2.addView(tv2);
        Button btn = btn("开启小窗", -1, Color.parseColor("#1F6FEB"));
        this.btnFloat = btn;
        linearLayout2.addView(btn, new LinearLayout.LayoutParams(dp(120), dp(38)));
        this.btnFloat.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.toggleFloat();
            }
        });
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(1);
        linearLayout3.setPadding(dp(14), dp(14), dp(14), dp(14));
        linearLayout3.setBackground(bg(-1, 14, Color.parseColor("#E3E7EE")));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(12);
        linearLayout.addView(linearLayout3, layoutParams);
        linearLayout3.addView(tv("NFC 检查卡", 15.0f, Color.parseColor("#12253F"), true));
        TextView tv3 = tv("把一张空白 NFC 标签写成「检查卡」。以后手机碰到它，就会弹出「你是否被锁机了」并自动扫描。", 12.0f, Color.parseColor("#6B7684"), false);
        tv3.setPadding(0, dp(6), 0, dp(10));
        linearLayout3.addView(tv3);
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(0);
        Button btn2 = btn("写卡", -1, Color.parseColor("#1F6FEB"));
        Button btn3 = btn("贴卡检查", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        linearLayout4.addView(btn2, new LinearLayout.LayoutParams(dp(96), dp(38)));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(dp(110), dp(38));
        layoutParams2.leftMargin = dp(10);
        linearLayout4.addView(btn3, layoutParams2);
        linearLayout3.addView(linearLayout4);
        TextView tv4 = tv("", 12.0f, Color.parseColor("#6B7684"), false);
        tv4.setId(1001);
        tv4.setPadding(0, dp(8), 0, 0);
        linearLayout3.addView(tv4);
        if (NfcAdapter.getDefaultAdapter(this) == null) {
            tv4.setText("这台手机没有 NFC。");
            btn2.setEnabled(false);
            btn3.setEnabled(false);
        } else {
            tv4.setText(NfcAdapter.getDefaultAdapter(this).isEnabled() ? "NFC 已开启" : "NFC 未开启，请到设置里打开");
        }
        btn2.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.nfcAdapter != null && MainActivity.this.nfcAdapter.isEnabled()) {
                    MainActivity.this.pendingWrite = true;
                    Toast.makeText(MainActivity.this, "请把空白 NFC 标签贴到手机背面（别锁卡）", 1).show();
                } else {
                    Toast.makeText(MainActivity.this, "请先打开手机 NFC", 0).show();
                }
            }
        });
        btn3.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.nfcAdapter != null && MainActivity.this.nfcAdapter.isEnabled()) {
                    MainActivity.this.pendingWrite = false;
                    Toast.makeText(MainActivity.this, "把标签贴到手机背面，我读一下", 0).show();
                } else {
                    Toast.makeText(MainActivity.this, "请先打开手机 NFC", 0).show();
                }
            }
        });
        Button btn4 = btn("① 扫描锁机风险", -1, Color.parseColor("#D93B3B"));
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-1, dp(48));
        layoutParams3.topMargin = dp(16);
        linearLayout.addView(btn4, layoutParams3);
        btn4.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.doScan();
            }
        });
        TextView tv5 = tv("", 13.0f, Color.parseColor("#6B7684"), false);
        this.tvSummary = tv5;
        tv5.setPadding(0, dp(10), 0, dp(4));
        linearLayout.addView(this.tvSummary);
        LinearLayout linearLayout5 = new LinearLayout(this);
        this.listBox = linearLayout5;
        linearLayout5.setOrientation(1);
        linearLayout.addView(this.listBox, new LinearLayout.LayoutParams(-1, -2));
        Button btn5 = btn("怎么自救（万一已经被锁）", Color.parseColor("#12253F"), Color.parseColor("#E8EEF9"));
        LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, dp(44));
        layoutParams4.topMargin = dp(18);
        linearLayout.addView(btn5, layoutParams4);
        btn5.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.showHelp();
            }
        });
        TextView tv6 = tv("本应用只做识别与提醒，不会锁屏、不会清数据、不会给别的应用装东西。", 11.0f, Color.parseColor("#9AA3AE"), false);
        tv6.setPadding(0, dp(14), 0, 0);
        linearLayout.addView(tv6);
        setContentView(scrollView);
        refreshFloatButton();
        String action = getIntent() == null ? null : getIntent().getAction();
        if (action != null && (action.equals("android.nfc.action.NDEF_DISCOVERED") || action.equals("android.nfc.action.TAG_DISCOVERED") || action.equals("android.nfc.action.TECH_DISCOVERED"))) {
            handleNfc(getIntent());
        }
        if (getIntent() != null && getIntent().getBooleanExtra("scan", false)) {
            doScan();
        }
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String action = intent == null ? null : intent.getAction();
        if (action != null && (action.equals("android.nfc.action.NDEF_DISCOVERED") || action.equals("android.nfc.action.TAG_DISCOVERED") || action.equals("android.nfc.action.TECH_DISCOVERED"))) {
            handleNfc(intent);
        } else {
            if (intent == null || !intent.getBooleanExtra("scan", false)) {
                return;
            }
            doScan();
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        NfcAdapter defaultAdapter = NfcAdapter.getDefaultAdapter(this);
        this.nfcAdapter = defaultAdapter;
        if (defaultAdapter != null) {
            try {
                this.nfcPending = PendingIntent.getActivity(this, 0, new Intent(this, (Class<?>) MainActivity.class).addFlags(536870912), 134217728);
                IntentFilter intentFilter = new IntentFilter("android.nfc.action.NDEF_DISCOVERED");
                intentFilter.addDataScheme("antilock");
                intentFilter.addDataAuthority("check", null);
                IntentFilter intentFilter2 = new IntentFilter("android.nfc.action.TAG_DISCOVERED");
                intentFilter2.addDataType("*/*");
                IntentFilter intentFilter3 = new IntentFilter("android.nfc.action.TECH_DISCOVERED");
                intentFilter3.addDataType("*/*");
                this.nfcAdapter.enableForegroundDispatch(this, this.nfcPending, new IntentFilter[]{intentFilter, intentFilter2, intentFilter3}, null);
            } catch (Exception e) {
            }
        }
        refreshFloatButton();
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        NfcAdapter nfcAdapter = this.nfcAdapter;
        if (nfcAdapter != null) {
            try {
                nfcAdapter.disableForegroundDispatch(this);
            } catch (Exception e) {
            }
        }
    }

    private void handleNfc(Intent intent) {
        Tag tag;
        boolean z;
        if (intent == null || (tag = (Tag) intent.getParcelableExtra("android.nfc.extra.TAG")) == null) {
            return;
        }
        if (this.pendingWrite) {
            this.pendingWrite = false;
            writeMarker(tag);
            return;
        }
        Parcelable[] parcelableArrayExtra = intent.getParcelableArrayExtra("android.nfc.extra.NDEF_MESSAGES");
        if (parcelableArrayExtra == null) {
            z = false;
        } else {
            z = false;
            for (Parcelable parcelable : parcelableArrayExtra) {
                for (NdefRecord ndefRecord : ((NdefMessage) parcelable).getRecords()) {
                    try {
                        Uri uri = ndefRecord.toUri();
                        if (uri != null && MARK_URI.equals(uri.toString())) {
                            z = true;
                        }
                    } catch (Exception e) {
                    }
                }
            }
        }
        if (z) {
            doScan();
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("你是否被锁机了？");
            builder.setMessage(this.tvSummary.getText().toString() + "\n\n下面是按风险排序的名单，逐条看标签再决定强停或卸载。");
            builder.setPositiveButton("看名单", (DialogInterface.OnClickListener) null);
            builder.show();
            return;
        }
        Toast.makeText(this, "这不是本应用的检查卡", 0).show();
    }

    private void writeMarker(Tag tag) {
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            Toast.makeText(this, "这张标签不支持 NDEF，换一张（NTAG213/215/216）", 1).show();
            return;
        }
        try {
            NdefMessage ndefMessage = new NdefMessage(new NdefRecord[]{NdefRecord.createUri(Uri.parse(MARK_URI)), NdefRecord.createApplicationRecord(getPackageName())});
            if (!ndef.isWritable()) {
                Toast.makeText(this, "这张标签是只读的，写不进去", 1).show();
                return;
            }
            if (ndef.getMaxSize() < ndefMessage.toByteArray().length) {
                Toast.makeText(this, "容量不足：" + ndef.getMaxSize() + " 字节", 1).show();
                return;
            }
            ndef.connect();
            ndef.writeNdefMessage(ndefMessage);
            ndef.close();
            Toast.makeText(this, "写卡成功，以后贴一下就会弹检查面板", 1).show();
        } catch (Exception e) {
            Toast.makeText(this, "写卡失败：" + e.getMessage(), 1).show();
            try {
                if (ndef.isConnected()) {
                    ndef.close();
                }
            } catch (Exception e2) {
            }
        }
    }

    private boolean canOverlay() {
        if (Build.VERSION.SDK_INT >= 23) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void toggleFloat() {
        if (FloatService.isRunning) {
            stopService(new Intent(this, (Class<?>) FloatService.class));
            FloatService.isRunning = false;
            Toast.makeText(this, "小窗已关闭", 0).show();
            refreshFloatButton();
            return;
        }
        if (!canOverlay()) {
            Toast.makeText(this, "请先允许「显示在其他应用上层」", 1).show();
            try {
                startActivity(new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION", Uri.parse("package:" + getPackageName())));
                return;
            } catch (Exception e) {
                try {
                    startActivity(new Intent("android.settings.action.MANAGE_OVERLAY_PERMISSION"));
                    return;
                } catch (Exception e2) {
                    return;
                }
            }
        }
        try {
            Intent intent = new Intent(this, (Class<?>) FloatService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            Toast.makeText(this, "小窗已开启，看屏幕右下角", 0).show();
        } catch (Exception e3) {
            Toast.makeText(this, "开启失败：" + e3.getMessage(), 1).show();
        }
        this.btnFloat.postDelayed(new Runnable() { // from class: com.demo.antilock.MainActivity.6
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.refreshFloatButton();
            }
        }, 500L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshFloatButton() {
        if (this.btnFloat == null) {
            return;
        }
        boolean canOverlay = canOverlay();
        if (FloatService.isRunning) {
            this.btnFloat.setText("关闭小窗");
            this.btnFloat.setBackground(bg(Color.parseColor("#EEF1F6"), 10, 0));
            this.btnFloat.setTextColor(Color.parseColor("#12253F"));
        } else if (!canOverlay) {
            this.btnFloat.setText("去授权→开小窗");
            this.btnFloat.setBackground(bg(Color.parseColor("#1F6FEB"), 10, 0));
            this.btnFloat.setTextColor(-1);
        } else {
            this.btnFloat.setText("开启小窗");
            this.btnFloat.setBackground(bg(Color.parseColor("#1F6FEB"), 10, 0));
            this.btnFloat.setTextColor(-1);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doScan() {
        this.listBox.removeAllViews();
        try {
            List<RiskScanner.Item> scan = RiskScanner.scan(this);
            int i = 0;
            Iterator<RiskScanner.Item> it = scan.iterator();
            while (it.hasNext()) {
                if (it.next().score >= 30) {
                    i++;
                }
            }
            if (scan.isEmpty()) {
                this.tvSummary.setText("没发现明显可疑的应用。");
            } else {
                this.tvSummary.setText("共 " + scan.size() + " 个有相关能力，其中 " + i + " 个高风险（按风险从高到低）。");
            }
            Iterator<RiskScanner.Item> it2 = scan.iterator();
            while (it2.hasNext()) {
                this.listBox.addView(row(it2.next()));
            }
        } catch (Exception e) {
            this.tvSummary.setText("扫描失败：" + e.getMessage());
        }
    }

    private View row(final RiskScanner.Item item) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(14), dp(12), dp(14), dp(12));
        String str = item.score >= 40 ? "#D93B3B" : item.score >= 30 ? "#E08A1E" : "#1F6FEB";
        linearLayout.setBackground(bg(-1, 12, Color.parseColor(item.score >= 30 ? str : "#E3E7EE")));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(8);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView tv = tv(item.label + (item.system ? "（系统）" : ""), 15.0f, Color.parseColor("#12253F"), true);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        linearLayout2.addView(tv, new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayout2.addView(tv(item.score >= 30 ? "高风险" : "留意", 12.0f, Color.parseColor(str), true));
        linearLayout.addView(linearLayout2);
        TextView tv2 = tv(join(item.tags), 12.0f, Color.parseColor("#6B7684"), false);
        tv2.setPadding(0, dp(4), 0, dp(2));
        linearLayout.addView(tv2);
        TextView tv3 = tv(item.pkg, 11.0f, Color.parseColor("#9AA3AE"), false);
        tv3.setPadding(0, 0, 0, dp(8));
        linearLayout.addView(tv3);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        Button btn = btn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
        Button btn2 = btn("卸载", Color.parseColor("#12253F"), Color.parseColor("#EEF1F6"));
        Button btn3 = btn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        linearLayout3.addView(btn);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(dp(72), dp(34));
        layoutParams2.rightMargin = dp(8);
        linearLayout3.addView(btn2, layoutParams2);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(dp(72), dp(34));
        layoutParams3.rightMargin = dp(8);
        linearLayout3.addView(btn3, layoutParams3);
        linearLayout.addView(linearLayout3);
        btn.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.7
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.forceStop(item.pkg, item.label);
            }
        });
        btn2.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.uninstall(item.pkg, item.label);
            }
        });
        btn3.setOnClickListener(new View.OnClickListener() { // from class: com.demo.antilock.MainActivity.9
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openDetail(item.pkg);
            }
        });
        linearLayout.setLayoutParams(layoutParams);
        return linearLayout;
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
    public void forceStop(String str, String str2) {
        try {
            ((ActivityManager) getSystemService("activity")).killBackgroundProcesses(str);
            Toast.makeText(this, "已请求强停：" + str2 + "\n（前台运行中的需去系统设置里强停）", 1).show();
        } catch (Exception e) {
            Toast.makeText(this, "强停失败：" + e.getMessage(), 0).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void uninstall(String str, String str2) {
        try {
            Intent intent = new Intent("android.intent.action.DELETE", Uri.parse("package:" + str));
            intent.addFlags(268435456);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "打开系统卸载页失败，请到设置里手动卸载", 0).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openDetail(String str) {
        try {
            Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + str));
            intent.addFlags(268435456);
            startActivity(intent);
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showHelp() {
        new AlertDialog.Builder(this).setTitle("被锁了怎么办").setMessage("1. 还能下拉通知栏：从顶部下拉 → 进设置 → 应用 → 找到可疑应用 → 强行停止 → 卸载。\n\n2. 全屏被盖住：长按电源键 → 长按「关机/重启」菜单 → 重启；重启后它不会自动锁（这类应用没有开机自启就起不来）。\n\n3. 重启还是锁：长按电源 → 长按「重启」进入安全模式，第三方应用全部不启动，此时去设置里卸载。\n\n4. 设备管理员卸不掉：设置 → 安全 → 设备管理应用 → 取消激活，再卸载。\n\n5. 有电脑：adb shell pm disable-user --user 0 包名").setPositiveButton("知道了", (DialogInterface.OnClickListener) null).show();
    }
}
