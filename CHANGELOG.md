# 变更记录

版本号规则：`versionName` 主版本.次版本，`versionCode` 每次构建递增，不复用。

---

## v3.0 · versionCode 21

**ROOT 通道改为按需授权**

之前只要检测到 `su` 就尝试执行，Magisk 会在冷启动时弹一次授权框，用户看到的是"打开软件就要权限"。
现在启动时只做一件事：`new File("/system/bin/su").exists()`——查文件，不执行命令，不弹窗。只有你第一次点扫描/卸载按钮时，才真正跑一次 `su`。

**新增系统级保护页 `GuardActivity`**

无 ROOT 时护盾靠 `TYPE_ACCESSIBILITY_OVERLAY` 抢层级，遇到同样有悬浮窗权限的应用会互相压。ROOT 下补了一条：`GuardActivity` 常驻前台，每 2 秒读一次 `dumpsys window` 的 `mCurrentFocus`，发现顶层不是自己就 `am start --activity-reorder-to-front` 复位。

这里曾经写错过一版：用 `am force-stop` 干掉上层包。它会连系统对话框、输入法一起杀掉，已经删掉，只保留"把自己拉回前台"。

**卸载流程改为详情页代点两次**

`PackageInstaller` 通道在部分国产 ROM 上静默失败，改走系统详情页。第一次点页面上的「卸载」，系统弹确认框，第二次点确认。等待 22 秒、最多 4 次、点击间隔 1.5 秒去重。

**协议新增 4.6(e)**

ROOT 通道（静默卸载、强停、抢前台、批量授权）与无障碍通道同属单向能力：只许掀开遮挡，不许反向遮挡、冻结、断网或阻止卸载。

---

## v2.9 · versionCode 20

新增 `GuardActivity`：系统级保护页，靠 Activity 层级压过应用悬浮窗。

## v2.8 · versionCode 19

新增「冻结」：`pm disable-user --user 0` 停用，`pm enable` 解冻。仅 ROOT 可用，按钮紫色标识。

## v2.7 · versionCode 18

新增 `RootHelper`：`available()` / `run()` / `silentUninstall()` / `forceStop()` / `grantOverlay()` / `grantAccessibility()` / `startSelf()`。
`doUninstall` 改为先尝试 ROOT 静默卸载，失败再退回详情页代点。
长按「① 扫描锁机风险」进入调试模式：模拟贴卡，用于没有 NFC 的模拟器/虚拟机。

## v2.6 · versionCode 17

- 贴卡结果改为系统级悬浮窗，返回键关不掉，只能点「收起」
- 扫描结果列表增加"搜索回退"：高危列表里搜不到，自动回退到全部应用，并明确提示
- 悬浮窗权限状态改为实时读取 `Settings.canDrawOverlays()`，修复"已授权仍提示未开启"
- 移除应用内的二次询问弹窗，改为直接弹出窗口

## v2.5 及更早

早期版本包含"锁机演示"功能（模拟锁屏弹窗），用于展示锁机原理。该功能已整块删除：本 App 的定位是解，不是锁。
