package com.demo.antilock;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 静态扫描：找出具备"锁机能力"的应用（设备管理员 / 无障碍 / 悬浮窗 / 可装应用 / 开机自启） */
public class RiskScanner {

    /** 常见大厂/正规应用：申请了权限也不再加到高危，避免误报 */
    private static final String[] BIG_BRANDS = {
            "com.tencent", "com.ss.android", "com.eg.android", "com.alibaba", "com.taobao",
            "com.tmall", "com.jingdong", "com.xiaomi", "com.huawei", "com.hihonor",
            "com.netease", "com.fcbx", "com.baidu", "com.meituan", "com.dianping",
            "com.pinduoduo", "com.sina", "com.zhihu", "com.kugou", "com.kuwo",
            "com.smile.gifmaker", "com.oppo", "com.vivo", "com.transsion", "com.samsung",
            "com.lenovo", "com.google", "com.microsoft", "com.autonavi", "com.amap",
            "com.unionpay", "com.icbc", "com.ccb", "com.antgroup", "com.taobao.idlefish",
            "com.qzone", "com.tencent.mtt", "com.sohu", "com.ifeng", "com.douban"
    };

    private static boolean isBigBrand(String pkg) {
        for (String p : BIG_BRANDS) {
            if (pkg.equals(p) || pkg.startsWith(p + ".")) return true;
        }
        return false;
    }

    public static class Item {
        public String pkg;
        public String label;
        public int score;
        public List<String> tags = new ArrayList<String>();
        public boolean system;
    }

    public static List<Item> scan(Context ctx) {
        return scanInternal(ctx, false);
    }

    /** 全部应用（含无风险标签的），用于"解锁页面全量列表" */
    public static List<Item> scanAll(Context ctx) {
        return scanInternal(ctx, true);
    }

    private static List<Item> scanInternal(Context ctx, boolean includeAll) {
        PackageManager pm = ctx.getPackageManager();
        String self = ctx.getPackageName();

        Set<String> admins = new HashSet<String>();
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm != null && dpm.getActiveAdmins() != null) {
                for (ComponentName cn : dpm.getActiveAdmins()) admins.add(cn.getPackageName());
            }
        } catch (Exception ignored) {}

        Set<String> accOn = new HashSet<String>();
        try {
            String s = Settings.Secure.getString(ctx.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s != null) {
                String[] parts = s.split(":");
                for (String p : parts) {
                    if (p != null && p.contains("/")) accOn.add(p.substring(0, p.indexOf('/')));
                }
            }
        } catch (Exception ignored) {}

        List<Item> list = new ArrayList<Item>();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        long now = System.currentTimeMillis();

        for (ApplicationInfo ai : apps) {
            if (ai.packageName.equals(self)) continue;
            Item it = new Item();
            it.pkg = ai.packageName;
            it.label = String.valueOf(pm.getApplicationLabel(ai));
            it.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;

            PackageInfo pi = null;
            try {
                pi = pm.getPackageInfo(ai.packageName, PackageManager.GET_PERMISSIONS);
            } catch (Exception ignored) {}

            boolean hasAcc = false;
            try {
                android.content.Intent in = new android.content.Intent(
                        android.accessibilityservice.AccessibilityService.SERVICE_INTERFACE);
                in.setPackage(ai.packageName);
                List<ResolveInfo> svcs = pm.queryIntentServices(in, 0);
                hasAcc = svcs != null && !svcs.isEmpty();
            } catch (Exception ignored) {}

            // 只有"真的激活/真的开着"才算高危；只是申请了，按低权重算
            if (admins.contains(ai.packageName)) {
                it.tags.add("设备管理员（已激活）");
                it.score += 60;
            }
            if (accOn.contains(ai.packageName)) {
                it.tags.add("无障碍已开启");
                it.score += 55;
            } else if (hasAcc) {
                it.tags.add("声明了无障碍");
                it.score += 8;
            }

            String[] perms = pi == null ? null : pi.requestedPermissions;
            if (perms != null) {
                for (String p : perms) {
                    if (p == null) continue;
                    if (p.equals("android.permission.SYSTEM_ALERT_WINDOW")) {
                        it.tags.add("悬浮窗权限");
                        it.score += 10;
                    } else if (p.equals("android.permission.REQUEST_INSTALL_PACKAGES")) {
                        it.tags.add("能装应用");
                        it.score += 10;
                    } else if (p.equals("android.permission.WRITE_SECURE_SETTINGS")) {
                        it.tags.add("改系统设置");
                        it.score += 8;
                    } else if (p.equals("android.permission.RECEIVE_BOOT_COMPLETED")) {
                        it.tags.add("开机自启");
                        it.score += 6;
                    } else if (p.equals("android.permission.BIND_DEVICE_ADMIN")) {
                        it.tags.add("申请了设备管理");
                        it.score += 5;
                    } else if (p.equals("android.permission.READ_PHONE_STATE")) {
                        it.tags.add("读设备信息");
                        it.score += 3;
                    }
                }
            }

            if (pi != null && pi.firstInstallTime > 0 && now - pi.firstInstallTime < 3L * 24 * 3600 * 1000) {
                it.tags.add("近期安装");
                it.score += 10;
            }

            if (isBigBrand(ai.packageName) && !admins.contains(ai.packageName) && !accOn.contains(ai.packageName)) {
                it.tags.add(0, "常见应用");
                if (it.score > 20) it.score = 20;
            }

            if (it.tags.isEmpty()) {
                if (!includeAll) continue;
                if (it.system) continue;
            }
            if (it.system && it.score < 45) continue;
            list.add(it);
        }

        Collections.sort(list, new Comparator<Item>() {
            public int compare(Item a, Item b) {
                if (a.system != b.system) return a.system ? 1 : -1;
                if (b.score != a.score) return b.score - a.score;
                return a.label.compareTo(b.label);
            }
        });
        return list;
    }

    /** 高风险包名集合（给悬浮小窗用） */
    public static List<String> riskyPackages(Context ctx) {
        List<String> out = new ArrayList<String>();
        for (Item it : scan(ctx)) {
            if (it.score >= 45 && !it.system) out.add(it.pkg);
            if (out.size() >= 8) break;
        }
        return out;
    }
}
