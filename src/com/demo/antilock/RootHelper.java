package com.demo.antilock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * ROOT 通道：只做四件事，全部是本机命令，不联网。
 *  1) 静默卸载（pm uninstall --user 0），不需要无障碍点两次
 *  2) 真强停（am force-stop），比 killBackgroundProcesses 彻底
 *  3) 一键授权（appops SYSTEM_ALERT_WINDOW + 无障碍服务写入）
 *  4) 抢前台（am start），把遮挡者压到后台
 *
 * 边界写在协议第 4.6 条：这些能力只允许用来"掀开遮挡"，不允许反过来盖住别人的屏幕。
 */
public class RootHelper {

    private static int state = -1;   // -1 未知 / 0 没有 / 1 有

    /** 只看 su 二进制在不在，不执行任何命令——所以这一步不会弹 Magisk 的授权框。 */
    public static boolean hasSu() {
        String[] paths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
                          "/data/adb/magisk", "/data/adb/ksu", "/data/adb/ap"};
        for (String p : paths) {
            try { if (new java.io.File(p).exists()) return true; } catch (Exception ignored) {}
        }
        return false;
    }

    public static boolean available() {
        if (state < 0) {
            String r = run("id -u", 4000);
            state = "0".equals(r.trim()) ? 1 : 0;
        }
        return state == 1;
    }

    /** 执行一条 su 命令，返回合并后的 stdout+stderr；超时直接杀掉，绝不卡住界面线程。 */
    public static String run(String cmd, int timeoutMs) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            final Process fp = p;
            final ByteArrayOutputStream buf = new ByteArrayOutputStream();
            Thread reader = new Thread(new Runnable() {
                public void run() {
                    try {
                        InputStream in = fp.getInputStream();
                        InputStream er = fp.getErrorStream();
                        byte[] b = new byte[1024];
                        int n;
                        while ((n = in.read(b)) > 0) buf.write(b, 0, n);
                        while ((n = er.read(b)) > 0) buf.write(b, 0, n);
                    } catch (Exception ignored) {}
                }
            });
            reader.setDaemon(true);
            reader.start();
            reader.join(timeoutMs);
            return buf.toString("UTF-8");
        } catch (Exception e) {
            return "ERR " + e.getClass().getSimpleName();
        } finally {
            if (p != null) try { p.destroy(); } catch (Exception ignored) {}
        }
    }

    public static String run(String cmd) { return run(cmd, 8000); }

    /** 静默卸载：先试当前用户，再试整机。返回是否成功。 */
    public static boolean silentUninstall(String pkg) {
        String o = run("pm uninstall --user 0 " + pkg, 25000);
        if (o.contains("Success")) return true;
        o = run("pm uninstall " + pkg, 25000);
        return o.contains("Success");
    }

    public static boolean forceStop(String pkg) {
        String o = run("am force-stop " + pkg, 8000);
        return !o.startsWith("ERR");
    }

    public static boolean grantOverlay(String pkg) {
        run("appops set " + pkg + " SYSTEM_ALERT_WINDOW allow", 8000);
        return true;
    }

    /** 直接把本应用的无障碍服务写进系统设置，免去手动去设置页点开关。 */
    public static boolean grantAccessibility(String pkg, String serviceCls) {
        String comp = pkg + "/" + serviceCls;
        String cur = run("settings get secure enabled_accessibility_services", 6000).trim();
        if (cur.equals("null") || cur.isEmpty()) cur = comp;
        else if (!cur.contains(comp)) cur = cur + ":" + comp;
        run("settings put secure enabled_accessibility_services " + cur, 6000);
        run("settings put secure accessibility_enabled 1", 6000);
        return true;
    }

    /** 读当前顶层包名（dumpsys window 的 mCurrentFocus 行），拿不到就返回空串。 */
    public static String topPackage() {
        String o = run("dumpsys window | grep -m1 mCurrentFocus", 8000);
        int i = o.indexOf("u0 ");
        if (i < 0) return "";
        String rest = o.substring(i + 3).trim();
        int sp = rest.indexOf(' ');
        if (sp > 0) rest = rest.substring(0, sp);
        int sl = rest.indexOf('/');
        return sl > 0 ? rest.substring(0, sl) : rest;
    }

    /** 把自己拉到前台：只在自己明确开启"抢置顶"时调用。 */
    public static void startSelf(String pkg, String cls) {
        run("am start -n " + pkg + "/" + cls + " --activity-single-top --activity-reorder-to-front", 6000);
    }
}
