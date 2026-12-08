package com.demo.antilock;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class RiskScanner {

    /* loaded from: classes.dex */
    public static class Item {
        public String label;
        public String pkg;
        public int score;
        public boolean system;
        public List<String> tags = new ArrayList();
    }

    public static List<Item> scan(Context context) {
        PackageInfo packageInfo;
        PackageManager packageManager = context.getPackageManager();
        String packageName = context.getPackageName();
        HashSet hashSet = new HashSet();
        try {
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context.getSystemService("device_policy");
            if (devicePolicyManager != null && devicePolicyManager.getActiveAdmins() != null) {
                Iterator<ComponentName> it = devicePolicyManager.getActiveAdmins().iterator();
                while (it.hasNext()) {
                    hashSet.add(it.next().getPackageName());
                }
            }
        } catch (Exception e) {
        }
        HashSet hashSet2 = new HashSet();
        try {
            String string = Settings.Secure.getString(context.getContentResolver(), "enabled_accessibility_services");
            if (string != null) {
                for (String str : string.split(":")) {
                    if (str != null && str.contains("/")) {
                        hashSet2.add(str.substring(0, str.indexOf(47)));
                    }
                }
            }
        } catch (Exception e2) {
        }
        ArrayList arrayList = new ArrayList();
        List<ApplicationInfo> installedApplications = packageManager.getInstalledApplications(0);
        long currentTimeMillis = System.currentTimeMillis();
        for (ApplicationInfo applicationInfo : installedApplications) {
            if (!applicationInfo.packageName.equals(packageName)) {
                Item item = new Item();
                item.pkg = applicationInfo.packageName;
                item.label = String.valueOf(packageManager.getApplicationLabel(applicationInfo));
                boolean z = true;
                item.system = ((applicationInfo.flags & 1) == 0 && (applicationInfo.flags & 128) == 0) ? false : true;
                try {
                    packageInfo = packageManager.getPackageInfo(applicationInfo.packageName, 4096);
                } catch (Exception e3) {
                    packageInfo = null;
                }
                try {
                    Intent intent = new Intent("android.accessibilityservice.AccessibilityService");
                    intent.setPackage(applicationInfo.packageName);
                    List<ResolveInfo> queryIntentServices = packageManager.queryIntentServices(intent, 0);
                    if (queryIntentServices == null || queryIntentServices.isEmpty()) {
                        z = false;
                    }
                } catch (Exception e4) {
                    z = false;
                }
                if (hashSet.contains(applicationInfo.packageName)) {
                    item.tags.add("设备管理员");
                    item.score += 40;
                }
                if (hashSet2.contains(applicationInfo.packageName)) {
                    item.tags.add("无障碍已开启");
                    item.score += 35;
                } else if (z) {
                    item.tags.add("无障碍服务");
                    item.score += 20;
                }
                String[] strArr = packageInfo != null ? packageInfo.requestedPermissions : null;
                if (strArr != null) {
                    for (String str2 : strArr) {
                        if (str2 != null) {
                            if (str2.equals("android.permission.SYSTEM_ALERT_WINDOW")) {
                                item.tags.add("悬浮窗");
                                item.score += 18;
                            } else if (str2.equals("android.permission.REQUEST_INSTALL_PACKAGES")) {
                                item.tags.add("能装应用");
                                item.score += 18;
                            } else if (str2.equals("android.permission.WRITE_SECURE_SETTINGS")) {
                                item.tags.add("改系统设置");
                                item.score += 15;
                            } else if (str2.equals("android.permission.RECEIVE_BOOT_COMPLETED")) {
                                item.tags.add("开机自启");
                                item.score += 10;
                            } else if (str2.equals("android.permission.BIND_DEVICE_ADMIN")) {
                                item.tags.add("设备管理权限");
                                item.score += 10;
                            } else if (str2.equals("android.permission.READ_PHONE_STATE")) {
                                item.tags.add("读设备信息");
                                item.score += 5;
                            }
                        }
                    }
                }
                if (packageInfo != null && packageInfo.firstInstallTime > 0 && currentTimeMillis - packageInfo.firstInstallTime < 259200000) {
                    item.tags.add("近期安装");
                    item.score += 12;
                }
                if (!item.tags.isEmpty() && (!item.system || item.score >= 30)) {
                    arrayList.add(item);
                }
            }
        }
        Collections.sort(arrayList, new Comparator<Item>() { // from class: com.demo.antilock.RiskScanner.1
            @Override // java.util.Comparator
            public int compare(Item item2, Item item3) {
                if (item2.system != item3.system) {
                    return item2.system ? 1 : -1;
                }
                return item3.score - item2.score;
            }
        });
        return arrayList;
    }

    public static List<String> riskyPackages(Context context) {
        ArrayList arrayList = new ArrayList();
        for (Item item : scan(context)) {
            if (item.score >= 35 && !item.system) {
                arrayList.add(item.pkg);
            }
            if (arrayList.size() >= 8) {
                break;
            }
        }
        return arrayList;
    }
}
