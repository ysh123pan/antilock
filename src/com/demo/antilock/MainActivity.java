package com.demo.antilock;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import java.security.MessageDigest;
import android.nfc.tech.Ndef;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    /** 写进标签的普通文本 */
    static final String MARK_TEXT = "ANTILOCK-CHECK";
    private static final String PREF = "antilock";
    private static final String KEY_BASE = "nfc_base";

    private LinearLayout listBox;
    private TextView tvSummary;
    private Button btnFloat;
    private TextView tvListen;
    private Button btnListen;

    private NfcAdapter nfcAdapter;
    private PendingIntent nfcPending;
    private boolean pendingWrite = false;
    private boolean listening = false;
    private boolean pendingEnroll = false;
    /** Reader 模式防抖：同一张卡被连续回调时只处理一次 */
    private long lastTagMs = 0L;
    /** Reader 模式是否真的挂上了（失败时把原因显示出来，方便排查） */
    private boolean readerOn = false;
    private String readerErr = "";
    private android.os.Handler uiHandler = new android.os.Handler();
    private static final String KEY_CARDS = "enrolled_cards";
    private TextView tvEnrolled;

    private EditText etSearch;
    private List<RiskScanner.Item> current = new ArrayList<RiskScanner.Item>();
    /** 全部应用（含无风险标签），危险列表里搜不到时来这里面找 */
    private List<RiskScanner.Item> allApps = new ArrayList<RiskScanner.Item>();
    private boolean fightTop = true;
    private boolean rootOk = false;
    private Button rootTag;
    private boolean suPresent = false;
    private TextView tvRoot;
    private Button bRootGrant;
    private boolean showLow = false;
    private Button btnShowLow;
    /** 危险列表里找不到时，切到「全部应用」全量列表 */
    private boolean showAllApps = false;
    private Button btnAllApps;
    private TextView tvAcc;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable bg(int color, int radius, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView tv(String text, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button btn(String text, int textColor, int bgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13f);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setPadding(dp(12), dp(4), dp(12), dp(4));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setBackground(bg(bgColor, 10, 0));
        return b;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.parseColor("#F5F6F8"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(28), dp(18), dp(28));
        sv.addView(root, new ViewGroup.LayoutParams(-1, -2));

        root.addView(tv("锁机防护", 26f, Color.parseColor("#12253F"), true));
        TextView sub = tv("扫一遍：谁有设备管理员、谁开了无障碍、谁能盖悬浮窗。看清了再动手。", 13f,
                Color.parseColor("#6B7684"), false);
        sub.setPadding(0, dp(6), 0, dp(16));
        root.addView(sub);

        // ============ 小窗 ============
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(bg(Color.WHITE, 14, Color.parseColor("#E3E7EE")));
        root.addView(card, new LinearLayout.LayoutParams(-1, -2));

        card.addView(tv("右下角小窗", 15f, Color.parseColor("#12253F"), true));
        TextView t2 = tv("开启后屏幕右下角出现一个圆形小窗，点一下就是「你是否被锁机了」面板。",
                12f, Color.parseColor("#6B7684"), false);
        t2.setPadding(0, dp(6), 0, dp(10));
        card.addView(t2);

        btnFloat = btn("开启小窗", Color.WHITE, Color.parseColor("#1F6FEB"));
        card.addView(btnFloat, new LinearLayout.LayoutParams(dp(120), dp(38)));
        btnFloat.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleFloat();
            }
        });

        // ============ NFC 文本卡 + 监听模式 ============
        LinearLayout nfcCard = new LinearLayout(this);
        nfcCard.setOrientation(LinearLayout.VERTICAL);
        nfcCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        nfcCard.setBackground(bg(Color.WHITE, 14, Color.parseColor("#E3E7EE")));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = dp(12);
        root.addView(nfcCard, nlp);

        nfcCard.addView(tv("NFC 文本卡 · 监听模式", 15f, Color.parseColor("#12253F"), true));
        TextView nt = tv("写进标签的是一条普通文本「" + MARK_TEXT + "」。打开监听模式后，贴一次卡 = 记一次应用清单；"
                + "以后装了陌生软件再贴一次，就能立刻看出多出来的是谁。",
                12f, Color.parseColor("#6B7684"), false);
        nt.setPadding(0, dp(6), 0, dp(10));
        nfcCard.addView(nt);

        LinearLayout nfcBtns = new LinearLayout(this);
        nfcBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button bWrite = btn("写文本卡", Color.WHITE, Color.parseColor("#1F6FEB"));
        btnListen = btn("开监听", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        Button bReset = btn("重记基线", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        nfcBtns.addView(bWrite, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams nm = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nm.leftMargin = dp(8);
        nfcBtns.addView(btnListen, nm);
        LinearLayout.LayoutParams nm2 = new LinearLayout.LayoutParams(0, dp(38), 1f);
        nm2.leftMargin = dp(8);
        nfcBtns.addView(bReset, nm2);
        nfcCard.addView(nfcBtns);

        tvListen = tv("", 12f, Color.parseColor("#6B7684"), false);
        tvListen.setPadding(0, dp(8), 0, 0);
        nfcCard.addView(tvListen);

        if (NfcAdapter.getDefaultAdapter(this) == null) {
            tvListen.setText("这台设备没有 NFC（虚拟机/模拟器常见）。扫描照常可用：长按「① 扫描锁机风险」= 模拟贴一次已录入的卡。");
            bWrite.setEnabled(false);
            btnListen.setEnabled(false);
            bReset.setEnabled(false);
        }

        bWrite.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (nfcAdapter == null || !nfcAdapter.isEnabled()) {
                    Toast.makeText(MainActivity.this, "请先打开手机 NFC", Toast.LENGTH_SHORT).show();
                    return;
                }
                pendingWrite = true;
                Toast.makeText(MainActivity.this, "请把空白标签贴到手机背面（不要锁卡）", Toast.LENGTH_LONG).show();
            }
        });
        btnListen.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                listening = !listening;
                refreshListenState();
                Toast.makeText(MainActivity.this, listening ? "监听已开：贴一次卡记基线，再贴一次做对比" : "监听已关",
                        Toast.LENGTH_SHORT).show();
            }
        });
        bReset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                getSharedPreferences(PREF, MODE_PRIVATE).edit().remove(KEY_BASE).apply();
                refreshListenState();
                Toast.makeText(MainActivity.this, "基线已清除，下次贴卡重新记录", Toast.LENGTH_SHORT).show();
            }
        });



        // ============ 录入卡（只读也能用） ============
        LinearLayout enrollCard = new LinearLayout(this);
        enrollCard.setOrientation(LinearLayout.VERTICAL);
        enrollCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        enrollCard.setBackground(bg(Color.WHITE, 14, Color.parseColor("#E3E7EE")));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = dp(12);
        root.addView(enrollCard, elp);

        enrollCard.addView(tv("录入卡（只读卡也能用）", 15f, Color.parseColor("#12253F"), true));
        TextView et = tv("反向做法：不往卡里写，而是把卡的 UID + 卡里现有数据记到手机里。以后贴同一张卡（UID 和数据都对得上）就触发检查。"
                + "支付宝\"碰一下\"那种锁死的卡也能录。",
                12f, Color.parseColor("#6B7684"), false);
        et.setPadding(0, dp(6), 0, dp(10));
        enrollCard.addView(et);

        LinearLayout enrollBtns = new LinearLayout(this);
        Button bEnroll = btn("录入这张卡", Color.WHITE, Color.parseColor("#1F6FEB"));
        Button bClear = btn("清空录入", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        enrollBtns.addView(bEnroll, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams cbm = new LinearLayout.LayoutParams(0, dp(38), 1f);
        cbm.leftMargin = dp(8);
        enrollBtns.addView(bClear, cbm);
        enrollCard.addView(enrollBtns);

        tvEnrolled = tv("", 12f, Color.parseColor("#6B7684"), false);
        tvEnrolled.setPadding(0, dp(8), 0, 0);
        enrollCard.addView(tvEnrolled);

        bEnroll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (nfcAdapter == null || !nfcAdapter.isEnabled()) {
                    Toast.makeText(MainActivity.this, "请先打开 NFC", Toast.LENGTH_SHORT).show();
                    return;
                }
                pendingEnroll = true;
                Toast.makeText(MainActivity.this, "把要录入的卡贴到手机背面（只读卡、门禁卡、碰一下牌都行）", Toast.LENGTH_LONG).show();
                // 4.5 秒还没收到回调，说明这张卡被别的 App / 系统 NFC 服务截走了
                uiHandler.postDelayed(new Runnable() {
                    public void run() {
                        if (!pendingEnroll) return;
                        pendingEnroll = false;
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("没收到这张卡")
                                .setMessage("本应用在前台时应该能直接读到任何卡。如果贴上去毫无反应、或者跳到了别的 App（比如支付类），说明这张卡被系统或它抢走了。\n\n依次试这三步：\n"
                                        + "1. 设置 → 应用 → 找到那个跳出来的 App → 默认打开 → 清除默认设置\n"
                                        + "2. 设置 → 连接与共享 → NFC → 默认支付应用 → 改成「无」\n"
                                        + "3. 该 App 里关掉「碰一下 / NFC 快捷」开关\n\n"
                                        + "做完再点一次「录入这张卡」。")
                                .setPositiveButton("知道了", null)
                                .show();
                    }
                }, 4500L);
            }
        });
        bClear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                getSharedPreferences(PREF, MODE_PRIVATE).edit().remove(KEY_CARDS).apply();
                refreshEnrolled();
                Toast.makeText(MainActivity.this, "已清空录入的卡", Toast.LENGTH_SHORT).show();
            }
        });

        // ============ 护盾 ============
        LinearLayout demoCard = new LinearLayout(this);
        demoCard.setOrientation(LinearLayout.VERTICAL);
        demoCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        demoCard.setBackground(bg(Color.WHITE, 14, Color.parseColor("#E3E7EE")));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(12);
        root.addView(demoCard, dlp);

        demoCard.addView(tv("护盾（防被盖屏）", 15f, Color.parseColor("#12253F"), true));
        TextView dt = tv("开一个常驻小窗贴在最前层。别人用悬浮窗把你整块屏幕盖住时，它还能露出来，你能直接强停或卸载。",
                12f, Color.parseColor("#6B7684"), false);
        dt.setPadding(0, dp(6), 0, dp(10));
        demoCard.addView(dt);

        tvAcc = tv("", 12f, Color.parseColor("#6B7684"), false);
        tvAcc.setPadding(0, 0, 0, dp(10));
        demoCard.addView(tvAcc);

        LinearLayout shieldRow = new LinearLayout(this);
        shieldRow.setOrientation(LinearLayout.HORIZONTAL);
        Button bShield = btn("开护盾", Color.WHITE, Color.parseColor("#0E7C4A"));
        Button bShieldOff = btn("关护盾", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        LinearLayout.LayoutParams d5 = new LinearLayout.LayoutParams(0, dp(40), 2f);
        shieldRow.addView(bShield, d5);
        LinearLayout.LayoutParams d6 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        d6.leftMargin = dp(8);
        shieldRow.addView(bShieldOff, d6);
        LinearLayout.LayoutParams d7 = new LinearLayout.LayoutParams(-1, dp(40));
        d7.topMargin = dp(8);
        demoCard.addView(shieldRow, d7);

        final Button bFight = btn(fightTop ? "抢置顶：开" : "抢置顶：关",
                Color.parseColor("#12253F"), Color.parseColor(fightTop ? "#FFEBD6" : "#EEF1F6"));
        LinearLayout.LayoutParams d8 = new LinearLayout.LayoutParams(-1, dp(38));
        d8.topMargin = dp(8);
        demoCard.addView(bFight, d8);

        bShield.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!LockDemoService.isConnected()) {
                    Toast.makeText(MainActivity.this, "先开启无障碍服务：设置 → 无障碍 → 锁机防护", Toast.LENGTH_LONG).show();
                    try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); } catch (Exception ignored) {}
                    return;
                }
                LockDemoService.get().showShield(fightTop);
                Toast.makeText(MainActivity.this, "护盾已开：一直在最前层，盖屏挡不住它", Toast.LENGTH_LONG).show();
            }
        });
        bShieldOff.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (LockDemoService.isConnected()) LockDemoService.get().hideShield();
                Toast.makeText(MainActivity.this, "护盾已关", Toast.LENGTH_SHORT).show();
            }
        });
        // ROOT 专属：系统级保护页（Activity 在前台，压得住一切应用悬浮窗）
        final Button bGuard = btn("系统级保护（ROOT）", Color.parseColor("#00F5A0"), Color.parseColor("#062018"));
        LinearLayout.LayoutParams gpl = new LinearLayout.LayoutParams(-1, dp(42));
        gpl.topMargin = dp(8);
        demoCard.addView(bGuard, gpl);
        bGuard.setVisibility(View.GONE);
        rootTag = bGuard;
        bGuard.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!suPresent) {
                    Toast.makeText(MainActivity.this, "这台设备没有 su，系统级保护用不了。", Toast.LENGTH_LONG).show();
                    return;
                }
                if (rootOk) {
                    startActivity(new Intent(MainActivity.this, GuardActivity.class));
                    return;
                }
                Toast.makeText(MainActivity.this, "正在请求 root 授权，请在弹窗里选「永久允许」", Toast.LENGTH_LONG).show();
                new Thread(new Runnable() {
                    public void run() {
                        final boolean ok = RootHelper.available();   // 这一下才会弹 Magisk 授权
                        runOnUiThread(new Runnable() {
                            public void run() {
                                rootOk = ok;
                                if (ok) {
                                    tvRoot.setText("ROOT：已授权 · 卸载/强停/冻结都走系统底层");
                                    tvRoot.setTextColor(Color.parseColor("#0F8F5B"));
                                    startActivity(new Intent(MainActivity.this, GuardActivity.class));
                                } else {
                                    Toast.makeText(MainActivity.this, "授权被拒绝或超时，系统级保护用不了。", Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                }).start();
            }
        });

        bFight.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                fightTop = !fightTop;
                bFight.setText(fightTop ? "抢置顶：开" : "抢置顶：关");
                bFight.setBackground(bg(fightTop ? Color.parseColor("#FFEBD6") : Color.parseColor("#EEF1F6"), 10, 0));
            }
        });

        // ============ 扫描 ============
        Button btnScan = btn("① 扫描锁机风险", Color.WHITE, Color.parseColor("#D93B3B"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(16);
        root.addView(btnScan, lp);
        btnScan.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                doScan();
            }
        });
        // 没有 NFC 硬件的设备（虚拟机/模拟器）用长按走完"贴卡 → 扫描 → 全屏结果"整条链路
        btnScan.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                Toast.makeText(MainActivity.this, "调试入口：模拟贴一次已录入的卡", Toast.LENGTH_SHORT).show();
                doCheck();
                return true;
            }
        });


        EditText search = new EditText(this);
        search.setHint("搜索应用名 / 包名");
        search.setSingleLine(true);
        search.setTextSize(13f);
        search.setTextColor(Color.parseColor("#12253F"));
        search.setHintTextColor(Color.parseColor("#9AA3AE"));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setBackground(bg(Color.WHITE, 12, Color.parseColor("#E3E7EE")));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(44));
        slp.topMargin = dp(12);
        root.addView(search, slp);
        etSearch = search;
        etSearch.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean focused) {
                onSearchFocusChanged(focused);
            }
        });
        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable e) {
                renderList(String.valueOf(e));
            }
        });

        tvSummary = tv("", 13f, Color.parseColor("#6B7684"), false);
        tvSummary.setPadding(0, dp(10), 0, dp(4));
        root.addView(tvSummary);

        btnShowLow = btn("", Color.parseColor("#6B7684"), Color.parseColor("#EEF1F6"));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(34));
        blp.topMargin = dp(4);
        root.addView(btnShowLow, blp);
        btnShowLow.setVisibility(View.GONE);
        btnShowLow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showLow = !showLow;
                renderList(etSearch == null ? "" : String.valueOf(etSearch.getText()));
            }
        });

        btnAllApps = btn("", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, dp(38));
        alp.topMargin = dp(6);
        root.addView(btnAllApps, alp);
        btnAllApps.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showAllApps = !showAllApps;
                renderList(etSearch == null ? "" : String.valueOf(etSearch.getText()));
            }
        });

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox, new LinearLayout.LayoutParams(-1, -2));

        Button btnHelp = btn("怎么自救（万一已经被锁）", Color.parseColor("#12253F"),
                Color.parseColor("#E8EEF9"));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, dp(44));
        lp2.topMargin = dp(18);
        root.addView(btnHelp, lp2);
        btnHelp.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showHelp();
            }
        });

        // ============ ROOT 通道 ============
        tvRoot = tv("ROOT：检测中…", 12f, Color.parseColor("#6B7684"), false);
        tvRoot.setPadding(0, dp(14), 0, 0);
        root.addView(tvRoot);
        bRootGrant = btn("ROOT 一键授权：悬浮窗 + 无障碍", Color.parseColor("#12253F"), Color.parseColor("#E8EEF9"));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, dp(38));
        rlp.topMargin = dp(6);
        root.addView(bRootGrant, rlp);
        bRootGrant.setVisibility(View.GONE);
        bRootGrant.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                final String pk = getPackageName();
                new Thread(new Runnable() {
                    public void run() {
                        if (!RootHelper.available()) return;   // 首次点击才会弹授权
                        RootHelper.grantOverlay(pk);
                        RootHelper.grantAccessibility(pk, LockDemoService.class.getName());
                        runOnUiThread(new Runnable() {
                            public void run() {
                                Toast.makeText(MainActivity.this, "授权已写入：悬浮窗 + 无障碍。无障碍开关如果没立刻变绿，重开一次本应用。", Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                }).start();
            }
        });

        new Thread(new Runnable() {
            public void run() {
                final boolean su = RootHelper.hasSu();   // 只查文件，不弹授权框
                runOnUiThread(new Runnable() {
                    public void run() {
                        suPresent = su;
                        if (su) {
                            tvRoot.setText("ROOT：检测到 su · 首次点下面按钮才会请求授权（选 永久允许 只弹这一次）");
                            tvRoot.setTextColor(Color.parseColor("#0F8F5B"));
                        } else {
                            tvRoot.setText("ROOT：没有检测到 su · 卸载走无障碍代点（需在系统里手动开无障碍）");
                            tvRoot.setTextColor(Color.parseColor("#6B7684"));
                        }
                        bRootGrant.setVisibility(su ? View.VISIBLE : View.GONE);
                        if (rootTag != null) rootTag.setVisibility(su ? View.VISIBLE : View.GONE);
                    }
                });
            }
        }).start();

        TextView foot = tv("本应用只做识别与提醒，不会锁屏、不会清数据、不会给别的应用装东西。所有数据留在本机。",
                11f, Color.parseColor("#9AA3AE"), false);
        foot.setPadding(0, dp(14), 0, 0);
        root.addView(foot);

        setContentView(sv);
        refreshFloatButton();
        refreshListenState();
        refreshAccState();
        refreshEnrolled();

        String act = getIntent() == null ? null : getIntent().getAction();
        if (isNfcAction(act)) handleNfc(getIntent());
    }

    private boolean isNfcAction(String act) {
        return act != null && (act.equals(NfcAdapter.ACTION_NDEF_DISCOVERED)
                || act.equals(NfcAdapter.ACTION_TAG_DISCOVERED)
                || act.equals(NfcAdapter.ACTION_TECH_DISCOVERED));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null) return;
        if (isNfcAction(intent.getAction())) {
            handleNfc(intent);
            return;
        }
        if (intent.getBooleanExtra("scan", false)) doScan();
    }

    @Override
    protected void onResume() {
        super.onResume();
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (nfcAdapter != null) {
            // 不再用 enableForegroundDispatch：它和 Reader Mode 互斥，
            // 而且走的是系统 NDEF 分发通道——牌子上带支付宝 AAR 时会被系统直接丢给支付宝。

            // Reader Mode：在前台直接拿原始 Tag，绕开系统按 NDEF 内容比价 intent-filter 的分发。
            // 这一步很关键：像"碰一下"这类带支付 URI 的码牌，系统会优先丢给支付宝，连选择框都不弹，
            // foreground dispatch 根本收不到。Reader Mode 不参与那个竞争，任何卡都能读到。
            try {
                Bundle readerOpts = new Bundle();
                readerOpts.putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250);
                int flags = NfcAdapter.FLAG_READER_NFC_A
                        | NfcAdapter.FLAG_READER_NFC_B
                        | NfcAdapter.FLAG_READER_NFC_F
                        | NfcAdapter.FLAG_READER_NFC_V
                        | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
                        | NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS;
                nfcAdapter.enableReaderMode(this, new NfcAdapter.ReaderCallback() {
                    @Override
                    public void onTagDiscovered(final Tag tag) {
                        runOnUiThread(new Runnable() {
                            public void run() { onRawTag(tag); }
                        });
                    }
                }, flags, readerOpts);
            } catch (Exception e) {
                readerOn = false;
                readerErr = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
        }
        refreshFloatButton();
        refreshListenState();
        refreshAccState();
        refreshEnrolled();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null) {
            try { nfcAdapter.disableForegroundDispatch(this); } catch (Exception ignored) {}
            try { nfcAdapter.disableReaderMode(this); } catch (Exception ignored) {}
        }
    }

    private void refreshListenState() {
        if (tvListen == null) return;
        SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
        String base = sp.getString(KEY_BASE, null);
        int baseCount = base == null ? 0 : base.split("\n").length;
        String state = listening ? "监听中" : "监听关";
        String tail = base == null ? "还没有基线（贴一次卡就记录）" : ("基线：" + baseCount + " 个应用");
        tvListen.setText(state + " ｜ " + tail);
        tvListen.setTextColor(listening ? Color.parseColor("#D93B3B") : Color.parseColor("#6B7684"));
        if (btnListen != null) {
            btnListen.setText(listening ? "关监听" : "开监听");
            btnListen.setBackground(bg(listening ? Color.parseColor("#FDECEC") : Color.parseColor("#E8EEF9"), 10, 0));
            btnListen.setTextColor(listening ? Color.parseColor("#D93B3B") : Color.parseColor("#1F6FEB"));
        }
    }

    // ================= NFC 处理 =================

    /** Reader Mode 回调：把原始 Tag 包装成内部 Intent，复用同一套处理逻辑 */
    private void onRawTag(Tag tag) {
        if (tag == null) return;
        long now = System.currentTimeMillis();
        if (now - lastTagMs < 800L) return;
        lastTagMs = now;

        Intent fake = new Intent(NfcAdapter.ACTION_TECH_DISCOVERED);
        fake.putExtra(NfcAdapter.EXTRA_TAG, tag);

        NdefMessage m = null;
        try {
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                ndef.connect();
                m = ndef.getNdefMessage();
                ndef.close();
            }
        } catch (Exception ignored) {}
        if (m != null) {
            fake.putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, new Parcelable[]{m});
        }
        handleNfc(fake);
    }

    private void handleNfc(Intent intent) {
        if (intent == null) return;
        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) return;

        if (pendingWrite) {
            pendingWrite = false;
            writeTextCard(tag);
            return;
        }

        if (pendingEnroll) {
            pendingEnroll = false;
            enrollCard(intent, tag);
            return;
        }

        if (isEnrolled(intent, tag)) {
            doCheck();
            return;
        }

        NdefMessage msg = readMessage(intent, tag);
        if (msg == null || !containsMarker(msg)) {
            Toast.makeText(this, "这不是已录入的卡，也不是本应用的文本卡", Toast.LENGTH_SHORT).show();
            return;
        }

        doCheck();
    }

    private void doCheck() {
        if (listening) handleBaselineTap();
        doScan();          // 贴卡即扫
        showBigResult();   // 不问、不弹小窗，直接铺全屏
    }

    /** 贴卡触发的全屏结果墙：直接盖满整个界面，不需要任何确认 */
    private void showBigResult() {
        // 无障碍连着：直接盖一层系统级悬浮窗，返回键也关不掉，只能点「收起」
        if (LockDemoService.isConnected()) {
            try {
                LockDemoService.get().showResultOverlay(current);
                return;
            } catch (Exception ignored) {}
        }
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        View old = content.findViewWithTag("bigresult");
        if (old != null) content.removeView(old);

        List<RiskScanner.Item> list = current;
        if (list == null) list = new java.util.ArrayList<RiskScanner.Item>();
        int hi = 0, mid = 0, low = 0;
        for (RiskScanner.Item it : list) {
            if (it.score >= 55) hi++;
            else if (it.score >= 30) mid++;
            else low++;
        }

        LinearLayout root = new LinearLayout(this);
        root.setTag("bigresult");
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B0F14"));
        root.setPadding(dp(16), dp(26), dp(16), dp(14));

        TextView kicker = tv("NFC TRIGGERED · 贴卡完成", 11f, Color.parseColor("#00F5A0"), true);
        kicker.setLetterSpacing(0.12f);
        root.addView(kicker);

        TextView title = tv("屏幕上被谁盖了一层", 24f, Color.WHITE, true);
        title.setPadding(0, dp(10), 0, dp(2));
        root.addView(title);

        TextView sum = tv("共 " + list.size() + " 个 ｜ 高危 " + hi + " · 中风险 " + mid + " · 低风险 " + low,
                13f, Color.parseColor("#8A94A3"), false);
        sum.setPadding(0, dp(6), 0, dp(10));
        root.addView(sum);

        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (list.isEmpty()) {
            box.addView(tv("没有发现具备锁机能力的应用。", 15f, Color.parseColor("#8A94A3"), false));
        }
        for (RiskScanner.Item it : list) box.addView(row(it));
        sc.addView(box);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        Button close = btn("收起", Color.parseColor("#E8F0F8"), Color.parseColor("#16202B"));
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ViewGroup c = (ViewGroup) findViewById(android.R.id.content);
                View o = c.findViewWithTag("bigresult");
                if (o != null) c.removeView(o);
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, dp(50));
        clp.topMargin = dp(10);
        root.addView(close, clp);

        content.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));
    }

    // ================= 录入卡（读 UID + 数据） =================

    private String uidOf(Tag tag) {
        byte[] id = tag.getId();
        if (id == null) return "";
        StringBuilder sb = new StringBuilder();
        for (byte b : id) {
            if (sb.length() > 0) sb.append(':');
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    private String sigOf(Intent intent, Tag tag) {
        NdefMessage msg = readMessage(intent, tag);
        if (msg == null) return "none";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(msg.toByteArray());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(String.format("%02X", h[i] & 0xFF));
            return sb.toString();
        } catch (Exception e) {
            return "none";
        }
    }

    private String techOf(Tag tag) {
        try {
            String[] t = tag.getTechList();
            if (t == null) return "";
            StringBuilder sb = new StringBuilder();
            for (String x : t) {
                String shortName = x.substring(x.lastIndexOf('.') + 1);
                if (sb.length() > 0) sb.append('/');
                sb.append(shortName);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** NDEF 里是不是指向支付宝（碰一下码牌） */
    private boolean isAlipayCard(Intent intent, Tag tag) {
        NdefMessage msg = readMessage(intent, tag);
        if (msg == null) return false;
        for (NdefRecord r : msg.getRecords()) {
            try {
                Uri u = r.toUri();
                if (u != null && String.valueOf(u).toLowerCase().contains("alipay")) return true;
            } catch (Exception ignored) {}
            String t = textOf(r);
            if (t != null && t.toLowerCase().contains("alipay")) return true;
        }
        return false;
    }

    private void enrollCard(Intent intent, Tag tag) {
        String uid = uidOf(tag);
        String sig = sigOf(intent, tag);
        String tech = techOf(tag);
        boolean alipay = isAlipayCard(intent, tag);
        if (alipay) {
            // 同批码牌的 NDEF 内容常常一样，指纹没有区分度，只按 UID 匹配
            sig = "none";
            tech = tech + "/支付宝码牌";
        }
        SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
        String old = sp.getString(KEY_CARDS, "");
        StringBuilder sb = new StringBuilder(old == null ? "" : old);
        if (sb.length() > 0) sb.append("\n");
        sb.append(uid).append("|").append(sig).append("|").append(tech);
        sp.edit().putString(KEY_CARDS, sb.toString()).apply();
        refreshEnrolled();
        showBigResult();
    }

    private boolean isEnrolled(Intent intent, Tag tag) {
        String uid = uidOf(tag);
        String sig = sigOf(intent, tag);
        String all = getSharedPreferences(PREF, MODE_PRIVATE).getString(KEY_CARDS, "");
        if (all == null || all.isEmpty()) return false;
        for (String line : all.split("\n")) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\\|");
            if (p.length < 2) continue;
            if (!uid.equals(p[0])) continue;
            if ("none".equals(p[1]) || sig.equals(p[1])) return true;
        }
        return false;
    }

    private void refreshEnrolled() {
        if (tvEnrolled == null) return;
        String all = getSharedPreferences(PREF, MODE_PRIVATE).getString(KEY_CARDS, "");
        int n = 0;
        if (all != null && !all.isEmpty()) {
            for (String line : all.split("\n")) if (!line.isEmpty()) n++;
        }
        String rs = readerOn ? "直读模式：已启用" : ("直读模式：未启用" + (readerErr.isEmpty() ? "" : "（" + readerErr + "）"));
        tvEnrolled.setText((n == 0 ? "已录入：0 张（点\"录入这张卡\"开始）" : ("已录入：" + n + " 张，贴卡即触发检查"))
                + "\n" + rs);
        tvEnrolled.setTextColor(n == 0 ? Color.parseColor("#6B7684") : Color.parseColor("#2E7D32"));
    }

    private NdefMessage readMessage(Intent intent, Tag tag) {
        Parcelable[] raw = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
        if (raw != null && raw.length > 0) return (NdefMessage) raw[0];
        try {
            Ndef ndef = Ndef.get(tag);
            if (ndef != null) {
                ndef.connect();
                NdefMessage m = ndef.getNdefMessage();
                ndef.close();
                return m;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private boolean containsMarker(NdefMessage msg) {
        if (msg == null) return false;
        for (NdefRecord r : msg.getRecords()) {
            String t = textOf(r);
            if (t != null && t.trim().equals(MARK_TEXT)) return true;
        }
        return false;
    }

    /** 把 TEXT 记录解码成字符串；其它记录返回 null */
    private String textOf(NdefRecord r) {
        try {
            if (r.getTnf() != NdefRecord.TNF_WELL_KNOWN) return null;
            byte[] type = r.getType();
            if (type == null || type.length != 1 || type[0] != NdefRecord.RTD_TEXT[0]) return null;
            byte[] payload = r.getPayload();
            if (payload == null || payload.length < 1) return null;
            int status = payload[0] & 0xFF;
            int langLen = status & 0x3F;
            int enc = (status & 0x80) == 0 ? 0 : 1; // 0=UTF-8
            int start = 1 + langLen;
            if (start >= payload.length) return null;
            Charset cs = Charset.forName(enc == 0 ? "UTF-8" : "UTF-16");
            return new String(payload, start, payload.length - start, cs);
        } catch (Exception e) {
            return null;
        }
    }

    private void writeTextCard(Tag tag) {
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            Toast.makeText(this, "这张标签不支持 NDEF，换一张（NTAG213/215/216）", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            NdefMessage msg = new NdefMessage(new NdefRecord[]{
                    NdefRecord.createTextRecord("zh", MARK_TEXT),
                    NdefRecord.createApplicationRecord(getPackageName())
            });
            if (!ndef.isWritable()) {
                Toast.makeText(this, "这张标签是只读的，写不进去", Toast.LENGTH_LONG).show();
                return;
            }
            if (ndef.getMaxSize() < msg.toByteArray().length) {
                Toast.makeText(this, "容量不足：" + ndef.getMaxSize() + " 字节", Toast.LENGTH_LONG).show();
                return;
            }
            ndef.connect();
            ndef.writeNdefMessage(msg);
            ndef.close();
            Toast.makeText(this, "写卡成功：文本「" + MARK_TEXT + "」已写入，以后贴一下就能用", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "写卡失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
            try { if (ndef.isConnected()) ndef.close(); } catch (Exception ignored) {}
        }
    }

    // ================= 基线 / 比对 =================

    private void handleBaselineTap() {
        SharedPreferences sp = getSharedPreferences(PREF, MODE_PRIVATE);
        String base = sp.getString(KEY_BASE, null);
        if (base == null || base.trim().isEmpty()) {
            sp.edit().putString(KEY_BASE, snapshot()).apply();
            doScan();
            refreshListenState();
            new AlertDialog.Builder(this)
                    .setTitle("基线已记录")
                    .setMessage("现在手机里装了 " + snapshotCount() + " 个应用。\n\n"
                            + "接下来去装/打开那个陌生软件，装好后再贴一次这张卡，我会把「新增的应用」单独列出来。")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        Map<String, Long> oldMap = parseBase(base);
        Map<String, Long> nowMap = parseSnapshot();
        List<String> added = new ArrayList<String>();
        for (Map.Entry<String, Long> e : nowMap.entrySet()) {
            if (!oldMap.containsKey(e.getKey())) added.add(e.getKey());
        }
        if (added.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("没有新增应用")
                    .setMessage("跟 " + oldMap.size() + " 个应用的基线比，没多出来东西。\n\n"
                            + "（如果刚装完就贴、系统还没更新列表，稍等几秒再贴一次）")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        showAdded(added, oldMap.size());
    }

    private void showAdded(List<String> added, int baseCount) {
        listBox.removeAllViews();
        tvSummary.setText("贴卡比对：比基线（" + baseCount + " 个）多了 " + added.size() + " 个应用，按可疑度排好了。");

        PackageManager pm = getPackageManager();
        List<RiskScanner.Item> all = RiskScanner.scan(this);
        Map<String, RiskScanner.Item> byPkg = new HashMap<String, RiskScanner.Item>();
        for (RiskScanner.Item it : all) byPkg.put(it.pkg, it);

        for (String pkg : added) {
            RiskScanner.Item it = byPkg.get(pkg);
            if (it == null) {
                it = new RiskScanner.Item();
                it.pkg = pkg;
                it.label = labelOf(pkg);
                it.score = 15;
                it.tags.add("贴卡后新增");
            } else {
                it.tags.add(0, "贴卡后新增");
            }
            listBox.addView(row(it));
        }
        new AlertDialog.Builder(this)
                .setTitle("多出来 " + added.size() + " 个应用")
                .setMessage("这就是刚装进来/刚变化的应用，先看标签，可疑的直接强停或卸载。")
                .setPositiveButton("看名单", null)
                .show();
        refreshListenState();
    }

    private String labelOf(String pkg) {
        try {
            return String.valueOf(getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return pkg;
        }
    }

    private String snapshot() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Long> e : parseSnapshot().entrySet()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(e.getKey()).append("|").append(e.getValue());
        }
        return sb.toString();
    }

    private int snapshotCount() {
        return parseSnapshot().size();
    }

    private Map<String, Long> parseSnapshot() {
        Map<String, Long> map = new HashMap<String, Long>();
        PackageManager pm = getPackageManager();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            long t = 0;
            try {
                t = pm.getPackageInfo(ai.packageName, 0).firstInstallTime;
            } catch (Exception ignored) {}
            map.put(ai.packageName, t);
        }
        return map;
    }

    private Map<String, Long> parseBase(String base) {
        Map<String, Long> map = new HashMap<String, Long>();
        for (String line : base.split("\n")) {
            if (line == null || line.trim().isEmpty()) continue;
            int i = line.lastIndexOf('|');
            if (i <= 0) {
                map.put(line.trim(), 0L);
            } else {
                try {
                    map.put(line.substring(0, i), Long.parseLong(line.substring(i + 1)));
                } catch (Exception e) {
                    map.put(line.substring(0, i), 0L);
                }
            }
        }
        return map;
    }

    // ================= 小窗 =================

    private boolean canOverlay() {
        // 无障碍连着就不用这个权限：护盾走的是 TYPE_ACCESSIBILITY_OVERLAY
        if (LockDemoService.isConnected()) return true;
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            if (Settings.canDrawOverlays(this)) return true;
        } catch (Exception ignored) {}

        // canDrawOverlays 在部分 ROM 上会误判，再查 AppOps。
        // 注意不能只认 MODE_ALLOWED(0)：国产 ROM 常返回 3 默认 / 4 仅前台，都算给了。
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
            java.lang.reflect.Method m = ops.getClass().getMethod("checkOpNoThrow",
                    int.class, int.class, String.class);
            int mode = (Integer) m.invoke(ops, 24 /* OP_SYSTEM_ALERT_WINDOW */,
                    getApplicationInfo().uid, getPackageName());
            if (mode == 0 || mode == 3 || mode == 4) return true;
        } catch (Exception ignored) {}

        // 最后兜底：真的挂一个 1px 的窗口试试，能挂上就是有权限
        try {
            android.view.View probe = new android.view.View(this);
            android.view.WindowManager.LayoutParams lp = new android.view.WindowManager.LayoutParams(
                    1, 1,
                    Build.VERSION.SDK_INT >= 26
                            ? android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : android.view.WindowManager.LayoutParams.TYPE_PHONE,
                    android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                    android.graphics.PixelFormat.TRANSLUCENT);
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            getWindowManager().addView(probe, lp);
            getWindowManager().removeView(probe);
            return true;
        } catch (Exception ignored) {}
        return false;
    }

    private void toggleFloat() {
        boolean running = FloatService.isRunning;
        if (running) {
            stopService(new Intent(this, FloatService.class));
            FloatService.isRunning = false;
            Toast.makeText(this, "小窗已关闭", Toast.LENGTH_SHORT).show();
            refreshFloatButton();
            return;
        }
        if (!canOverlay()) {
            Toast.makeText(this, "请先允许「显示在其他应用上层」", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); } catch (Exception ignored) {}
            }
            return;
        }
        try {
            Intent s = new Intent(this, FloatService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s);
            else startService(s);
            Toast.makeText(this, "小窗已开启，看屏幕右下角", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "开启失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        btnFloat.postDelayed(new Runnable() {
            public void run() { refreshFloatButton(); }
        }, 500);
    }

    private void refreshFloatButton() {
        if (btnFloat == null) return;
        boolean has = canOverlay();
        boolean running = FloatService.isRunning;
        if (running) {
            btnFloat.setText("关闭小窗");
            btnFloat.setBackground(bg(Color.parseColor("#EEF1F6"), 10, 0));
            btnFloat.setTextColor(Color.parseColor("#12253F"));
        } else if (!has) {
            btnFloat.setText("去授权→开小窗");
            btnFloat.setBackground(bg(Color.parseColor("#1F6FEB"), 10, 0));
            btnFloat.setTextColor(Color.WHITE);
        } else {
            btnFloat.setText("开启小窗");
            btnFloat.setBackground(bg(Color.parseColor("#1F6FEB"), 10, 0));
            btnFloat.setTextColor(Color.WHITE);
        }
    }

    // ================= 扫描与列表 =================

    private void doScan() {
        listBox.removeAllViews();
        List<RiskScanner.Item> list;
        try {
            list = RiskScanner.scan(this);
        } catch (Exception e) {
            tvSummary.setText("扫描失败：" + e.getMessage());
            return;
        }

        current = list;
        try {
            allApps = RiskScanner.scanAll(this);
        } catch (Exception e) {
            allApps = list;
        }
        renderList(etSearch == null ? "" : String.valueOf(etSearch.getText()));
    }

    private View row(final RiskScanner.Item it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        String color = it.score >= 55 ? "#D93B3B" : (it.score >= 30 ? "#E08A1E" : "#8A94A3");
        box.setBackground(bg(Color.WHITE, 12, Color.parseColor(it.score >= 30 ? color : "#E3E7EE")));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = tv(it.label + (it.system ? "（系统）" : ""), 15f, Color.parseColor("#12253F"), true);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView score = tv(it.score >= 55 ? "高危" : (it.score >= 30 ? "中风险" : "低风险"), 12f, Color.parseColor(color), true);
        head.addView(score);
        box.addView(head);

        TextView tags = tv(join(it.tags), 12f, Color.parseColor("#6B7684"), false);
        tags.setPadding(0, dp(4), 0, dp(2));
        box.addView(tags);

        TextView pkg = tv(it.pkg, 11f, Color.parseColor("#9AA3AE"), false);
        pkg.setPadding(0, 0, 0, dp(8));
        box.addView(pkg);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button bKill = btn("强停", Color.parseColor("#D93B3B"), Color.parseColor("#FDECEC"));
        Button bUn = btn("卸载", Color.parseColor("#12253F"), Color.parseColor("#EEF1F6"));
        Button bInfo = btn("详情", Color.parseColor("#1F6FEB"), Color.parseColor("#E8EEF9"));
        Button bFrz = btn("冻结", Color.parseColor("#7A3FA8"), Color.parseColor("#F3EBFA"));
        actions.addView(bKill);
        if (rootOk) {
            LinearLayout.LayoutParams fm = new LinearLayout.LayoutParams(dp(64), dp(34));
            fm.rightMargin = dp(8);
            actions.addView(bFrz, fm);
        }
        LinearLayout.LayoutParams am = new LinearLayout.LayoutParams(dp(72), dp(34));
        am.rightMargin = dp(8);
        actions.addView(bUn, am);
        LinearLayout.LayoutParams am2 = new LinearLayout.LayoutParams(dp(72), dp(34));
        am2.rightMargin = dp(8);
        actions.addView(bInfo, am2);
        box.addView(actions);

        final RiskScanner.Item ri = it;
        bKill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { forceStop(it.pkg, it.label); }
        });
        // ROOT 专属：停用比强停更狠——强停之后应用可能被系统重新拉起，停用之后它连启动入口都没了
        bFrz.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                final String pk = ri.pkg, lb = ri.label;
                final boolean frozen = bFrz.getText().toString().equals("解冻");
                new Thread(new Runnable() {
                    public void run() {
                        final String out = frozen
                                ? RootHelper.run("pm enable " + pk, 10000)
                                : RootHelper.run("pm disable-user --user 0 " + pk, 10000);
                        runOnUiThread(new Runnable() {
                            public void run() {
                                boolean ok = !out.startsWith("ERR") && !out.contains("Exception");
                                bFrz.setText(frozen ? "冻结" : "解冻");
                                Toast.makeText(MainActivity.this,
                                        (frozen ? "已解冻：" : "已停用（冻结）：") + lb + (ok ? "" : "\n" + out.trim()),
                                        Toast.LENGTH_LONG).show();
                                doScan();
                            }
                        });
                    }
                }).start();
            }
        });
        bUn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { uninstall(it.pkg, it.label); }
        });
        bInfo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openDetail(it.pkg); }
        });

        box.setLayoutParams(lp);
        return box;
    }

    private String join(List<String> tags) {
        StringBuilder sb = new StringBuilder();
        for (String t : tags) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(t);
        }
        return sb.toString();
    }

    private void forceStop(final String pkg, final String label) {
        if (rootOk) {
            new Thread(new Runnable() {
                public void run() {
                    final boolean ok = RootHelper.forceStop(pkg);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(MainActivity.this, ok ? "ROOT 已强停：" + label : "ROOT 强停失败：" + label,
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }).start();
            return;
        }
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            am.killBackgroundProcesses(pkg);
            Toast.makeText(this, "已请求强停：" + label + "\n（前台运行中的需去系统设置里强停）", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "强停失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstall(String pkg, String label) {
        doUninstall(pkg, label);
    }

    private void doUninstall(final String pkg, final String label) {
        // ROOT 通道：手机已经 root 时直接静默卸载，不弹系统确认框，也不需要点第二次
        if (rootOk) {
            Toast.makeText(this, "ROOT 静默卸载：" + label, Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                public void run() {
                    final boolean ok = RootHelper.silentUninstall(pkg);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(MainActivity.this, ok ? "已卸载：" + label : "ROOT 卸载被系统拒绝：" + label,
                                    ok ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                            if (ok) doScan();
                        }
                    });
                }
            }).start();
            return;
        }
        // 无障碍已连上：全程代点，用户只需要点这一下「卸载」
        if (LockDemoService.isConnected()) {
            try {
                LockDemoService.get().autoUninstall(pkg, label);
                return;
            } catch (Exception ignored) {}
        }
        // 无障碍没开：退回系统卸载框，需要用户自己按确认
        Toast.makeText(this, "无障碍没开，需要你自己点确认。开了之后卸载是一键到底。", Toast.LENGTH_LONG).show();
        try {
            android.content.pm.PackageInstaller installer =
                    getPackageManager().getPackageInstaller();
            PendingIntent cb = PendingIntent.getActivity(this, pkg.hashCode(),
                    new Intent(this, MainActivity.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            installer.uninstall(pkg, cb.getIntentSender());
            Toast.makeText(this, "已发起卸载：" + label, Toast.LENGTH_SHORT).show();
            return;
        } catch (Exception e1) {
            // 回落：老式 ACTION_DELETE
            try {
                Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception e2) {
                new AlertDialog.Builder(this)
                        .setTitle("卸载没发出去")
                        .setMessage("包名：" + pkg + "\n\n"
                                + "PackageInstaller：" + e1.getClass().getSimpleName() + " " + e1.getMessage() + "\n"
                                + "ACTION_DELETE：" + e2.getClass().getSimpleName() + " " + e2.getMessage() + "\n\n"
                                + "如果这台机器把卸载交给系统管家管，只能在「设置 → 应用 → " + label + " → 卸载」里手动删。")
                        .setPositiveButton("去设置", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) { openDetail(pkg); }
                        })
                        .setNegativeButton("知道了", null)
                        .show();
            }
        }
    }

    private void onSearchFocusChanged(boolean focused) {
        if (!LockDemoService.isConnected()) return;
        try {
            if (focused) LockDemoService.get().hideShieldTemporarily();
            else LockDemoService.get().restoreShieldIfPaused();
        } catch (Exception ignored) {}
    }

    private void openDetail(String pkg) {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {}
    }


    /** 按搜索词过滤后渲染；始终按风险从高到低 */
    private boolean matchQuery(RiskScanner.Item it, String q) {
        if (q.length() == 0) return true;
        String label = it.label == null ? "" : it.label.toLowerCase();
        return label.contains(q) || (it.pkg != null && it.pkg.toLowerCase().contains(q));
    }

    private TextView sectionTitle(String text) {
        TextView t = tv(text, 13f, Color.parseColor("#1F6FEB"), true);
        t.setPadding(dp(2), dp(14), 0, dp(2));
        return t;
    }

    private void renderList(String query) {
        if (listBox == null) return;
        listBox.removeAllViews();
        String q = query == null ? "" : query.trim().toLowerCase();

        if (btnAllApps != null) {
            btnAllApps.setText(showAllApps
                    ? "← 返回危险软件列表"
                    : ("没找到？查看全部应用（" + allApps.size() + " 个）"));
        }

        // 全量模式：直接看所有装了的应用，自己找
        if (showAllApps) {
            List<RiskScanner.Item> all = new ArrayList<RiskScanner.Item>();
            for (RiskScanner.Item it : allApps) if (matchQuery(it, q)) all.add(it);
            tvSummary.setText("全部应用：" + all.size() + " 个"
                    + (q.length() > 0 ? ("（匹配 \"" + query + "\"）") : "，按风险从高到低"));
            if (btnShowLow != null) btnShowLow.setVisibility(View.GONE);
            if (all.isEmpty()) {
                tvSummary.setText("全部应用里也没有匹配 \"" + query + "\" 的应用。");
                return;
            }
            listBox.addView(sectionTitle("全部应用（" + all.size() + "）"));
            int shown = 0;
            for (RiskScanner.Item it : all) {
                if (shown >= 100) break;
                listBox.addView(row(it));
                shown++;
            }
            return;
        }

        List<RiskScanner.Item> risk = new ArrayList<RiskScanner.Item>();
        for (RiskScanner.Item it : current) if (matchQuery(it, q)) risk.add(it);

        // 危险列表里没找到，就去普通应用列表里找
        List<RiskScanner.Item> others = new ArrayList<RiskScanner.Item>();
        java.util.Set<String> riskPkgs = new java.util.HashSet<String>();
        for (RiskScanner.Item it : current) riskPkgs.add(it.pkg);
        for (RiskScanner.Item it : allApps) {
            if (riskPkgs.contains(it.pkg)) continue;
            if (matchQuery(it, q)) others.add(it);
        }
        boolean fallback = q.length() > 0 && risk.isEmpty() && !others.isEmpty();

        int high = 0, mid = 0, low = 0, lowHidden = 0;
        for (RiskScanner.Item it : risk) {
            if (it.score >= 55) high++;
            else if (it.score >= 30) mid++;
            else { low++; if (!showLow) lowHidden++; }
        }

        if (q.length() > 0) {
            tvSummary.setText("匹配 \"" + query + "\"：" + (risk.size() + others.size()) + " 个"
                    + (fallback ? "（危险列表里没有，下面是全部应用里的）" : ""));
        } else {
            tvSummary.setText("共 " + current.size() + " 个 ｜ 高危 " + high + " · 中风险 " + mid + " · 低风险 " + low);
        }
        if (btnShowLow != null) {
            btnShowLow.setVisibility(low > 0 ? View.VISIBLE : View.GONE);
            btnShowLow.setText(showLow ? ("收起低风险（" + low + "）") : ("显示低风险（" + low + "）"));
        }

        if (!risk.isEmpty() && q.length() == 0) listBox.addView(sectionTitle("危险软件（" + risk.size() + "）"));
        for (RiskScanner.Item it : risk) {
            if (it.score < 30 && !showLow) continue;
            listBox.addView(row(it));
        }

        if (!others.isEmpty()) {
            listBox.addView(sectionTitle((fallback ? "全部应用里的匹配" : "普通软件") + "（" + others.size() + "）"));
            int shown = 0;
            for (RiskScanner.Item it : others) {
                if (shown >= (q.length() > 0 ? 30 : 15)) break;
                listBox.addView(row(it));
                shown++;
            }
        }

        if (risk.isEmpty() && others.isEmpty()) {
            tvSummary.setText(q.length() == 0 ? "没发现明显可疑的应用。" : ("没有匹配 \"" + query + "\" 的应用。"));
        }
    }

    private void refreshAccState() {
        if (tvAcc == null) return;
        boolean on = LockDemoService.isConnected();
        tvAcc.setText(on ? "无障碍服务：已开启（可以弹无障碍窗口了）" : "无障碍服务：未开启（点下面的\"无障碍弹窗\"会带你去开）");
        tvAcc.setTextColor(on ? Color.parseColor("#2E7D32") : Color.parseColor("#9AA3AE"));
    }

    private void showHelp() {
        String msg = "1. 还能下拉通知栏：从顶部下拉 → 进设置 → 应用 → 找到可疑应用 → 强行停止 → 卸载。\n\n"
                + "2. 全屏被盖住：长按电源键 → 长按「关机/重启」菜单 → 重启；重启后它不会自动锁（这类应用没有开机自启就起不来）。\n\n"
                + "3. 重启还是锁：长按电源 → 长按「重启」进入安全模式，第三方应用全部不启动，此时去设置里卸载。\n\n"
                + "4. 设备管理员卸不掉：设置 → 安全 → 设备管理应用 → 取消激活，再卸载。\n\n"
                + "5. 有电脑：adb shell pm disable-user --user 0 包名";
        new AlertDialog.Builder(this)
                .setTitle("被锁了怎么办")
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }
}
